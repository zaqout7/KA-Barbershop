package com.kabarbershop.desktop;

import com.kabarbershop.database.BarberServiceDao.Offering;
import com.kabarbershop.database.ReportingDao.ScheduleEntry;
import com.kabarbershop.database.SchedulingService;
import com.kabarbershop.model.Availability;
import com.kabarbershop.model.Barber;
import com.kabarbershop.model.BookingChannel;
import com.kabarbershop.model.Customer;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextField;

final class BookingDialog {
    private enum CustomerMode {
        EXISTING("Existing customer"), NEW("New customer");

        final String label;
        CustomerMode(String label) { this.label = label; }
    }
    private record Directory(List<Customer> customers, List<Barber> barbers) {}

    private final DesktopWindow window;
    private final Availability requestedSlot;
    private final EditDialog form;
    private final JComboBox<EditDialog.Option<CustomerMode>> mode;
    private final JComboBox<EditDialog.Option<Customer>> customers;
    private final JTextField first;
    private final JTextField last;
    private final JTextField phone;
    private final JComboBox<EditDialog.Option<Barber>> barbers;
    private final JComboBox<EditDialog.Option<Offering>> services;
    private final JComboBox<EditDialog.Option<Availability>> slots;
    private final JComboBox<EditDialog.Option<BookingChannel>> channels;
    private final javax.swing.JCheckBox historical = new javax.swing.JCheckBox("Include historical slots");
    private final JLabel charges = Theme.text("Choose a service to see charges.");
    private long serviceRequest;
    private long slotRequest;
    private boolean slotsReady;

    BookingDialog(DesktopWindow window) {
        this(window, null);
    }

    BookingDialog(DesktopWindow window, Availability requestedSlot) {
        this.window = window;
        this.requestedSlot = requestedSlot;
        form = new EditDialog(window, "New appointment", "Confirm booking");
        mode = form.choice("Customer type", List.of(CustomerMode.values()), value -> value.label, null);
        customers = form.choice("Customer", List.<Customer>of(), BookingDialog::customerName, "Choose an existing customer");
        first = form.text("First name", "");
        last = form.text("Last name", "");
        phone = form.text("Phone number", "");
        barbers = form.choice("Barber", List.<Barber>of(), ShopData::barberName, "Choose a barber");
        services = form.choice("Service offering", List.<Offering>of(), Offering::serviceName, "Choose a service");
        slots = form.choice("Time slot", List.<Availability>of(), BookingDialog::slot, "Choose a time slot");
        channels = form.choice("Booking channel", List.of(BookingChannel.values()), Format::channel, null);
        charges.setName("Booking charges");
        form.field("Booking charges", charges);
        historical.setOpaque(false);
        historical.setName("Include historical slots");
        historical.setToolTipText("Include compatible slots that started before the current shop time");
        historical.addActionListener(event -> loadSlots());
        form.field("Slot options", historical);
        form.extra(Theme.button("Refresh choices", Glyph.REFRESH, false, this::refreshChoices));
        mode.addActionListener(event -> customerMode());
        customers.addActionListener(event -> loadSlots());
        barbers.addActionListener(event -> loadServices());
        services.addActionListener(event -> loadSlots());
        slots.addActionListener(event -> validate());
        customerMode();
        form.hint(requestedSlot != null && requestedSlot.start().isBefore(window.shopNow())
                ? "Include historical slots to book the selected past interval."
                : "Review the selected slot and charges before confirming.");
    }

    void open() {
        form.fetch(() -> new Directory(window.data.customers.list(), window.data.barbers.list()), directory -> {
            EditDialog.choices(customers, directory.customers, BookingDialog::customerName, "Choose an existing customer");
            EditDialog.choices(barbers, directory.barbers, ShopData::barberName, "Choose a barber");
            if (requestedSlot != null) {
                for (int index = 1; index < barbers.getItemCount(); index++) {
                    if (barbers.getItemAt(index).item().id() == requestedSlot.barberId()) {
                        barbers.setSelectedIndex(index);
                        break;
                    }
                }
            }
        });
        form.open(this::booking);
    }

    private void customerMode() {
        boolean newCustomer = EditDialog.selected(mode) == CustomerMode.NEW;
        customers.setEnabled(!newCustomer);
        first.setEnabled(newCustomer);
        last.setEnabled(newCustomer);
        phone.setEnabled(newCustomer);
        form.fieldVisible(customers, !newCustomer);
        form.fieldVisible(first, newCustomer);
        form.fieldVisible(last, newCustomer);
        form.fieldVisible(phone, newCustomer);
        if (form.isShowing()) {
            form.pack();
        }
        loadSlots();
    }

    private void refreshChoices() {
        form.hint("Refreshing services and available slots…");
        loadServices();
    }

    private void loadServices() {
        long current = ++serviceRequest;
        Barber barber = EditDialog.selected(barbers);
        Offering previous = EditDialog.selected(services);
        EditDialog.choices(services, List.of(), Offering::serviceName, "Choose a service");
        loadSlots();
        if (barber == null) {
            return;
        }
        form.fetch(() -> window.data.offerings.byBarber(barber.id()), rows -> {
            if (current == serviceRequest) {
                EditDialog.choices(services, rows, Offering::serviceName,
                        rows.isEmpty() ? "No services assigned" : "Choose a service");
                if (previous == null && requestedSlot != null && rows.size() == 1) {
                    services.setSelectedIndex(1);
                } else if (previous != null) {
                    for (int i = 1; i < services.getItemCount(); i++) {
                        if (services.getItemAt(i).item().pricing().id() == previous.pricing().id()) {
                            services.setSelectedIndex(i);
                            break;
                        }
                    }
                }
                form.hint("Review the selected slot and charges before confirming.");
            }
        });
    }

    private void loadSlots() {
        long current = ++slotRequest;
        slotsReady = false;
        Offering offering = EditDialog.selected(services);
        Customer customer = EditDialog.selected(customers);
        boolean existing = EditDialog.selected(mode) == CustomerMode.EXISTING;
        boolean requestedBarber = requestedSlot != null && EditDialog.selected(barbers) != null
                && EditDialog.selected(barbers).id() == requestedSlot.barberId();
        EditDialog.choices(slots, requestedBarber ? List.of(requestedSlot) : List.of(),
                BookingDialog::slot, requestedBarber ? null : "Choose a time slot");
        form.valid(false);
        if (offering == null) {
            charges.setText("Choose a service to see charges.");
            return;
        }
        SchedulingService.Quote quote = SchedulingService.quote(offering.pricing());
        charges.setText(Format.money(quote.price()) + " · commission " + Format.money(quote.commission()));
        if (existing && customer == null) {
            return;
        }
        Integer customerId = existing ? customer.id() : null;
        var notBefore = historical.isSelected() ? null : window.shopNow();
        form.fetch(() -> window.data.scheduler.compatibleSlots(offering.pricing().id(), customerId, null, notBefore), rows -> {
            if (current == slotRequest) {
                EditDialog.choices(slots, rows, BookingDialog::slot,
                        rows.isEmpty() ? (notBefore == null ? "No compatible slots" : "No current or future slots") : "Choose a time slot");
                slotsReady = true;
                if (requestedSlot != null) {
                    int index = rows.indexOf(requestedSlot);
                    if (index >= 0) slots.setSelectedIndex(index + 1);
                }
                validate();
            }
        });
    }

    private void validate() {
        form.valid(slotsReady && EditDialog.selected(slots) != null);
    }

    private Runnable booking() {
        var offering = EditDialog.require(EditDialog.selected(services), "Choose a service.");
        var slot = EditDialog.require(EditDialog.selected(slots), "Choose a compatible time slot.");
        if (!historical.isSelected() && slot.start().isBefore(window.shopNow())) {
            throw new IllegalArgumentException("This slot has already started. Refresh the choices or include historical slots.");
        }
        var channel = EditDialog.require(EditDialog.selected(channels), "Choose a booking channel.");
        var accepted = SchedulingService.quote(offering.pricing());
        int offeringId = offering.pricing().id();
        if (EditDialog.selected(mode) == CustomerMode.NEW) {
            String given = FormActions.required(first.getText(), "First name");
            String family = FormActions.required(last.getText(), "Last name");
            String number = FormActions.required(phone.getText(), "Phone number");
            return () -> window.data.scheduler.bookNewCustomer(given, family, number, offeringId, slot, channel, accepted);
        }
        Customer customer = EditDialog.require(EditDialog.selected(customers), "Choose an existing customer.");
        return () -> window.data.scheduler.book(customer.id(), offeringId, slot, channel, accepted);
    }

    static void reschedule(DesktopWindow window, ScheduleEntry entry) {
        var appointment = entry.appointment();
        var dialog = new EditDialog(window, "Reschedule appointment", "Confirm reschedule");
        dialog.field("Customer", Theme.text(entry.customer()));
        dialog.field("Barber and service", Theme.text(entry.barber() + " · " + entry.service()));
        dialog.field("Current slot", Theme.text(Format.DATE_TIME.format(entry.start())));
        dialog.field("Original charges", Theme.text(Format.money(appointment.price())
                + " · commission " + Format.money(appointment.commissionAmount())));
        var slots = dialog.choice("New time slot", List.<Availability>of(), BookingDialog::slot, "Loading time slots…");
        dialog.valid(false);
        Runnable refresh = () -> {
            dialog.valid(false);
            dialog.fetch(() -> window.data.scheduler.compatibleSlots(appointment.barberServiceId(),
                    appointment.customerId(), appointment.id()).stream()
                    .filter(slot -> slot.id() != appointment.availabilityId()).toList(), rows -> {
                EditDialog.choices(slots, rows, BookingDialog::slot,
                        rows.isEmpty() ? "No compatible slots" : "Choose a new time slot");
            });
        };
        slots.addActionListener(event -> dialog.valid(EditDialog.selected(slots) != null));
        dialog.extra(Theme.button("Refresh choices", Glyph.REFRESH, false, refresh));
        refresh.run();
        dialog.open(() -> {
            var slot = EditDialog.require(EditDialog.selected(slots), "Choose a new time slot.");
            return () -> window.data.scheduler.reschedule(appointment, slot);
        });
    }

    private static String customerName(Customer customer) {
        return customer.firstName() + " " + customer.lastName() + " · " + customer.phoneNumber();
    }

    private static String slot(Availability slot) {
        return Format.DATE.format(slot.start()) + " · " + Format.timeWindow(slot.start(), slot.end());
    }
}
