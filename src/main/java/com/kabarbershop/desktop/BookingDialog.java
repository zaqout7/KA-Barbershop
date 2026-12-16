package com.kabarbershop.desktop;

import com.kabarbershop.database.BarberServiceDao.AssignedBarber;
import com.kabarbershop.database.ReportingDao.ScheduleEntry;
import com.kabarbershop.database.SchedulingService;
import com.kabarbershop.model.Availability;
import com.kabarbershop.model.Barber;
import com.kabarbershop.model.BookingChannel;
import com.kabarbershop.model.Customer;
import com.kabarbershop.model.Service;
import java.time.Duration;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JTextField;

final class BookingDialog {
    private enum CustomerMode {
        EXISTING("Existing customer"), NEW("New customer");

        final String label;
        CustomerMode(String label) { this.label = label; }
    }
    private record Directory(List<Customer> customers, List<Service> services, Barber calendarBarber) {}

    private final DesktopWindow window;
    private Availability requestedSlot;
    private final EditDialog form;
    private final JComboBox<EditDialog.Option<CustomerMode>> mode;
    private final SearchableChoice<Customer> customers;
    private final JTextField first;
    private final JTextField last;
    private final JTextField phone;
    private final SearchableChoice<Service> services;
    private final SearchableChoice<AssignedBarber> barbers;
    private final JComboBox<EditDialog.Option<Availability>> slots;
    private final JComboBox<EditDialog.Option<BookingChannel>> channels;
    private final JCheckBox historical = new JCheckBox("Include historical slots");
    private final JLabel charges = Theme.text("Choose a barber to see charges.");
    private long directoryRequest;
    private long barberRequest;
    private long slotRequest;
    private boolean updating;
    private boolean slotsReady;
    private boolean directoryReady;
    private Barber calendarBarber;

    BookingDialog(DesktopWindow window) {
        this(window, null);
    }

    BookingDialog(DesktopWindow window, Availability requestedSlot) {
        this.window = window;
        this.requestedSlot = requestedSlot;
        form = new EditDialog(window, "New appointment", "Confirm booking");
        mode = form.choice("Customer type", List.of(CustomerMode.values()), value -> value.label, null);
        customers = new SearchableChoice<>(form, "Customer", BookingDialog::customerName, "Choose a customer", true);
        first = form.text("First name", "");
        last = form.text("Last name", "");
        phone = form.text("Phone number", "");
        services = new SearchableChoice<>(form, "Service", Service::name, "Choose a service", true);
        barbers = new SearchableChoice<>(form, "Barber", entry -> ShopData.barberName(entry.barber()), "Choose a service first", true);
        slots = form.choice("Time slot", List.<Availability>of(), BookingDialog::slot, "Choose a barber first");
        channels = form.choice("Booking channel", List.of(BookingChannel.ONSITE, BookingChannel.PHONE), Format::channel, null);
        charges.setName("Booking charges");
        form.field("Booking charges", charges);
        historical.setOpaque(false);
        historical.setName("Include historical slots");
        form.field("Slot options", historical);
        historical.addActionListener(event -> loadSlots());
        var refresh = Theme.button("Refresh choices", Glyph.REFRESH, false, this::loadDirectory);
        boolean pastInterval = requestedSlot != null && requestedSlot.start().isBefore(window.shopNow());
        var advanced = Theme.button(pastInterval ? "Hide advanced options" : "Advanced options", null, false, () -> {});
        form.fieldVisible(historical, pastInterval);
        refresh.setVisible(pastInterval);
        advanced.addActionListener(event -> {
            boolean expand = !historical.isVisible();
            form.fieldVisible(historical, expand);
            refresh.setVisible(expand);
            advanced.setText(expand ? "Hide advanced options" : "Advanced options");
            form.pack();
        });
        form.extra(advanced);
        form.extra(refresh);
        if (requestedSlot != null) {
            var normal = Theme.button("Browse all services", null, false, () -> {
                this.requestedSlot = null;
                calendarBarber = null;
                loadDirectory();
            });
            form.extra(normal);
            normal.addActionListener(event -> normal.setVisible(false));
        }
        mode.addActionListener(event -> customerMode());
        customers.onChange(this::customerChanged);
        services.onChange(this::loadBarbers);
        barbers.onChange(this::loadSlots);
        slots.addActionListener(event -> validate());
        customerMode();
    }

    void open() {
        loadDirectory();
        form.open(this::booking);
    }

    private void loadDirectory() {
        long request = ++directoryRequest;
        Availability previousSlot = EditDialog.selected(slots);
        ++barberRequest;
        ++slotRequest;
        directoryReady = false;
        slotsReady = false;
        form.valid(false);
        customers.enabled(false);
        services.enabled(false);
        barbers.enabled(false);
        slots.setEnabled(false);
        form.hint("Reading booking choices…");
        Availability pinned = requestedSlot;
        Customer previousCustomer = customers.selected();
        Service previousService = services.selected();
        form.fetchWhenCurrent(() -> {
            List<Service> catalog = window.data.services.list();
            if (pinned == null) return new Directory(window.data.customers.list(), catalog, null);
            Barber barber = window.data.barbers.find(pinned.barberId()).orElse(null);
            var fits = window.data.offerings.byBarber(pinned.barberId()).stream()
                    .filter(offering -> Duration.between(pinned.start(), pinned.end())
                            .compareTo(Duration.ofMinutes(offering.durationMinutes())) >= 0)
                    .map(offering -> offering.pricing().serviceId()).collect(java.util.stream.Collectors.toSet());
            return new Directory(window.data.customers.list(), catalog.stream().filter(item -> fits.contains(item.id())).toList(), barber);
        }, () -> request == directoryRequest, directory -> {
            updating = true;
            try {
                calendarBarber = directory.calendarBarber();
                customers.rows(directory.customers(), directory.customers().isEmpty() ? "No customers" : "Choose a customer",
                        directory.customers().stream().filter(item -> previousCustomer != null && item.id() == previousCustomer.id())
                                .findFirst().orElse(null));
                services.rows(directory.services(), pinned != null && directory.services().isEmpty()
                                ? "No services fit this calendar slot" : "Choose a service",
                        directory.services().stream().filter(item -> previousService != null && item.id() == previousService.id())
                                .findFirst().orElse(null));
            } finally {
                updating = false;
            }
            directoryReady = true;
            updateCustomer(previousSlot);
        });
    }

    private boolean newCustomer() { return EditDialog.selected(mode) == CustomerMode.NEW; }

    private void customerMode() {
        boolean fresh = newCustomer();
        customers.visible(form, !fresh);
        first.setEnabled(fresh);
        last.setEnabled(fresh);
        phone.setEnabled(fresh);
        form.fieldVisible(first, fresh);
        form.fieldVisible(last, fresh);
        form.fieldVisible(phone, fresh);
        if (form.isShowing()) form.pack();
        customerChanged();
    }

    private void customerChanged() {
        updateCustomer(EditDialog.selected(slots));
    }

    private void updateCustomer(Availability previousSlot) {
        if (updating || !directoryReady) return;
        customers.enabled(!newCustomer());
        boolean ready = newCustomer() || customers.selected() != null;
        services.enabled(ready);
        form.hint(!ready ? "Choose a customer, or switch to New customer."
                : requestedSlot != null && requestedSlot.start().isBefore(window.shopNow())
                        ? "Enable historical slots to use the selected past interval."
                        : "Choose a service, then a barber and time slot.");
        loadBarbers(previousSlot);
    }

    private void loadBarbers() {
        loadBarbers(EditDialog.selected(slots));
    }

    private void loadBarbers(Availability previousSlot) {
        if (updating || !directoryReady) return;
        long request = ++barberRequest;
        Service service = services.selected();
        AssignedBarber previous = barbers.selected();
        var pinned = calendarBarber == null ? null : new AssignedBarber(calendarBarber, null);
        updating = true;
        try {
            barbers.rows(pinned == null ? List.of() : List.of(pinned),
                    service == null ? "Choose a service first" : "Checking eligible barbers…", pinned);
            barbers.enabled(false);
        } finally {
            updating = false;
        }
        loadSlots();
        if (service == null || (!newCustomer() && customers.selected() == null)) return;
        Integer pinnedId = requestedSlot == null ? null : requestedSlot.barberId();
        form.fetchWhenCurrent(() -> window.data.offerings.eligibleBarbers(service.id()).stream()
                .filter(entry -> pinnedId == null || entry.barber().id() == pinnedId).toList(),
                () -> request == barberRequest, eligible -> {
                    AssignedBarber selection = eligible.stream().filter(entry -> pinnedId != null
                            || (previous != null && entry.barber().id() == previous.barber().id()))
                            .findFirst().orElse(null);
                    updating = true;
                    try {
                        barbers.rows(eligible, eligible.isEmpty()
                                ? "No barber offers this service" : "Choose an eligible barber", selection);
                        barbers.enabled(pinnedId == null && !eligible.isEmpty());
                    } finally {
                        updating = false;
                    }
                    loadSlots(previousSlot);
                    if (eligible.isEmpty()) form.hint("No eligible barber offers this service. Choose another service.");
                });
    }

    private void loadSlots() {
        loadSlots(EditDialog.selected(slots));
    }

    private void loadSlots(Availability previousSlot) {
        if (updating || !directoryReady) return;
        long request = ++slotRequest;
        slotsReady = false;
        slots.setEnabled(false);
        form.valid(false);
        AssignedBarber barber = barbers.selected();
        Availability pinned = requestedSlot;
        EditDialog.choices(slots, pinned == null ? List.of() : List.of(pinned), BookingDialog::slot,
                pinned != null ? null : barber == null ? "Choose a barber first" : "Checking available slots…");
        if (barber == null || barber.pricing() == null) {
            charges.setText("Choose a barber to see charges.");
            return;
        }
        var offering = barber.pricing();
        var quote = SchedulingService.quote(offering);
        charges.setText(Format.money(quote.price()) + " · commission " + Format.money(quote.commission()));
        Customer customer = customers.selected();
        if (!newCustomer() && customer == null) return;
        Integer customerId = newCustomer() ? null : customer.id();
        var notBefore = historical.isSelected() ? null : window.shopNow();
        form.fetchWhenCurrent(() -> window.data.scheduler.compatibleSlots(offering.id(), customerId, null, notBefore).stream()
                        .filter(slot -> pinned == null || slot.equals(pinned)).toList(),
                () -> request == slotRequest, rows -> {
                    EditDialog.choices(slots, rows, BookingDialog::slot,
                            rows.isEmpty() ? "No compatible slots" : "Choose a time slot");
                    slotsReady = true;
                    slots.setEnabled(!rows.isEmpty());
                    int previous = previousSlot == null ? -1 : rows.indexOf(previousSlot);
                    if (previous >= 0) slots.setSelectedIndex(previous + 1);
                    else if (rows.size() == 1) slots.setSelectedIndex(1);
                    form.hint(rows.isEmpty()
                            ? (notBefore == null ? "No compatible slots for this service and customer."
                                    : "No current or future slots fit this service and customer. Enable historical slots under Advanced options to include past times.")
                            : "Review the time, booking channel and charges before confirming.");
                    validate();
                });
    }

    private void validate() {
        form.valid(slotsReady && EditDialog.selected(slots) != null);
    }

    private Runnable booking() {
        var offering = EditDialog.require(barbers.selected(), "Choose an eligible barber.").pricing();
        var slot = EditDialog.require(EditDialog.selected(slots), "Choose a compatible time slot.");
        if (!historical.isSelected() && slot.start().isBefore(window.shopNow())) {
            throw new IllegalArgumentException("This slot has already started. Refresh the choices or include historical slots.");
        }
        var channel = EditDialog.require(EditDialog.selected(channels), "Choose a booking channel.");
        if (newCustomer()) {
            String given = FormActions.required(first.getText(), "First name");
            String family = FormActions.required(last.getText(), "Last name");
            String number = FormActions.required(phone.getText(), "Phone number");
            return () -> window.data.scheduler.bookNewCustomer(given, family, number, offering, slot, channel);
        }
        Customer customer = EditDialog.require(customers.selected(), "Choose an existing customer.");
        return () -> window.data.scheduler.book(customer.id(), offering, slot, channel);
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
