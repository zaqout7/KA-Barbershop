package com.kabarbershop.desktop;

import com.kabarbershop.database.BarberServiceDao.AssignedBarber;
import com.kabarbershop.database.BarberServiceDao.Offering;
import com.kabarbershop.database.ReportingDao.ScheduleEntry;
import com.kabarbershop.database.SchedulingService;
import com.kabarbershop.database.SchedulingService.BookingTime;
import com.kabarbershop.model.Availability;
import com.kabarbershop.model.Barber;
import com.kabarbershop.model.BookingChannel;
import com.kabarbershop.model.Customer;
import com.kabarbershop.model.Service;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextField;

final class BookingDialog {
    private record Directory(List<Customer> customers, List<Service> catalog, Barber barber, Map<Integer, Offering> offers) {}
    private record TimeOptions(List<BookingTime> slots, String remedy) {}

    private final DesktopWindow window;
    private Availability requestedSlot;
    private final EditDialog form;
    private final SearchableChoice<Customer> customers;
    private final JTextField first;
    private final JTextField last;
    private final JTextField phone;
    private final SearchableChoice<Service> services;
    private final SearchableChoice<AssignedBarber> barbers;
    private final SearchableChoice<BookingTime> slots;
    private final ShopInput.Field<LocalDate> date;
    private final JComboBox<EditDialog.Option<BookingChannel>> channels;
    private final JCheckBox historical = new JCheckBox("Include historical slots");
    private final JLabel charges = Theme.text("Choose a service to see charges.");
    private final JLabel barberSummary = Theme.text("");
    private final JLabel timeSummary = Theme.text("");
    private final JLabel duplicate = Theme.text("");
    private final JButton customerMode;
    private final JButton useMatch;
    private final JButton refresh;
    private final JButton browse;
    private final Customer initialCustomer;
    private long directoryRequest;
    private long barberRequest;
    private long slotRequest;
    private boolean updating;
    private boolean slotsReady;
    private boolean fresh;
    private boolean advanced;
    private Directory directory;
    private BookingTime pinnedTime;
    private Customer phoneMatch;

    BookingDialog(DesktopWindow window) { this(window, null, null); }

    BookingDialog(DesktopWindow window, Availability requestedSlot) { this(window, requestedSlot, null); }

    BookingDialog(DesktopWindow window, Customer customer) { this(window, null, customer); }

    private BookingDialog(DesktopWindow window, Availability requestedSlot, Customer customer) {
        this.window = window;
        this.requestedSlot = requestedSlot;
        form = new EditDialog(window, "New appointment", "Confirm booking");
        barberSummary.setName("Selected barber");
        timeSummary.setName("Selected time");
        form.field("Barber", barberSummary);
        form.field("When", timeSummary);
        customers = new SearchableChoice<>(form, "Customer", BookingDialog::customerName, "Search by name or phone", true);
        customers.matching(BookingDialog::matchesCustomer);
        first = form.text("First name", "");
        last = form.text("Last name", "");
        phone = form.text("Phone number", "");
        duplicate.setName("Existing customer match");
        form.field("Existing customer", duplicate);
        services = new SearchableChoice<>(form, "Service", this::serviceName, "Choose a service", true);
        barbers = new SearchableChoice<>(form, "Barber", entry -> ShopData.barberName(entry.barber()), "Choose a service first", true);
        slots = timeChoices(form, "Time slot");
        date = ShopInput.date("Booking date", null, () -> window.shopNow().toLocalDate(), 10);
        form.field("Filter by date", date);
        channels = form.choice("Booking channel", List.of(BookingChannel.ONSITE, BookingChannel.PHONE), Format::channel, null);
        charges.setName("Booking charges");
        form.field("Booking charges", charges);
        historical.setOpaque(false);
        historical.setName("Include historical slots");
        form.field("Slot options", historical);

        customerMode = Theme.button("New customer", null, false, () -> {
            if (!fresh && phone.getText().isBlank()) {
                String known = customers.query();
                if (known.matches("[+0-9() -]{3,15}")) phone.setText(known);
            }
            fresh = !fresh;
            updateFields();
            customerChanged();
            if (fresh) first.requestFocusInWindow();
        });
        useMatch = Theme.button("Use existing customer", null, false, () -> {
            var match = phoneMatch;
            fresh = false;
            updateFields();
            customers.choose(match);
            customerChanged();
        });
        form.extra(customerMode);
        form.extra(useMatch);

        refresh = Theme.button("Refresh choices", Glyph.REFRESH, false, () -> loadDirectory(customers.selected()));
        browse = Theme.button("Browse all services", null, false, () -> {
            this.requestedSlot = null;
            pinnedTime = null;
            loadDirectory(customers.selected());
            updateFields();
        });
        var advancedButton = Theme.button("Advanced options", null, false, () -> {});
        advancedButton.addActionListener(event -> {
            advanced = !advanced;
            advancedButton.setText(advanced ? "Hide advanced options" : "Advanced options");
            updateFields();
        });
        form.extra(advancedButton);
        form.extra(refresh);
        form.extra(browse);

        historical.addActionListener(event -> loadSlots());
        date.onEdit(this::loadSlots);
        customers.onChange(this::customerChanged);
        services.onChange(this::loadBarbers);
        barbers.onChange(this::loadSlots);
        slots.onChange(this::validate);
        Controls.onText(phone, this::checkPhone);
        updateFields();
        initialCustomer = customer;
    }

    void open() {
        loadDirectory(initialCustomer);
        form.open(this::booking);
    }

    private void updateFields() {
        boolean quick = requestedSlot != null;
        form.fieldVisible(barberSummary, quick);
        form.fieldVisible(timeSummary, quick);
        customers.visible(form, !fresh);
        form.fieldVisible(first, fresh);
        form.fieldVisible(last, fresh);
        form.fieldVisible(phone, fresh);
        barbers.visible(form, !quick);
        slots.visible(form, !quick);
        form.fieldVisible(date, advanced && !quick);
        form.fieldVisible(channels, advanced);
        form.fieldVisible(historical, advanced);
        refresh.setVisible(advanced);
        browse.setVisible(advanced && quick);
        customerMode.setText(fresh ? "Use existing customer list" : "New customer");
        if (quick) {
            timeSummary.setText(slot(new BookingTime(List.of(requestedSlot), requestedSlot.end())));
            barberSummary.setText(directory == null || directory.barber() == null ? "Reading barber…" : ShopData.barberName(directory.barber()));
        }
        checkPhone();
        if (form.isShowing()) form.pack();
    }

    private void checkPhone() {
        String number = phoneDigits(phone.getText());
        phoneMatch = directory == null || number.isEmpty() ? null : directory.customers().stream()
                .filter(customer -> phoneDigits(customer.phoneNumber()).equals(number)).findFirst().orElse(null);
        boolean show = fresh && phoneMatch != null;
        if (show) duplicate.setText(customerName(phoneMatch));
        boolean visibilityChanged = duplicate.isVisible() != show;
        form.fieldVisible(duplicate, show);
        useMatch.setVisible(show);
        if (visibilityChanged && form.isShowing()) form.pack();
        validate();
    }

    private void loadDirectory(Customer preferredCustomer) {
        long request = ++directoryRequest;
        ++barberRequest;
        ++slotRequest;
        BookingTime previous = slots.selected();
        Service previousService = services.selected();
        directory = null;
        slotsReady = false;
        form.valid(false);
        customers.enabled(false);
        services.enabled(false);
        barbers.enabled(false);
        slots.enabled(false);
        form.hint("Reading booking choices…");
        Availability pinned = requestedSlot;
        form.fetchWhenCurrent(() -> {
            var people = window.data.customers.search("");
            var catalog = window.data.services.list();
            if (pinned == null) return new Directory(people, catalog, null, Map.of());
            var barber = window.data.barbers.find(pinned.barberId()).orElse(null);
            var offers = new java.util.LinkedHashMap<Integer, Offering>();
            if (barber != null) for (var offer : window.data.offerings.byBarber(pinned.barberId())) {
                if (window.data.scheduler.bookingTimes(offer.pricing().id(), null, null, pinned.start()).stream()
                        .anyMatch(time -> time.pieces().getFirst().equals(pinned))) {
                    offers.put(offer.pricing().serviceId(), offer);
                }
            }
            return new Directory(people, catalog.stream().filter(item -> offers.containsKey(item.id())).toList(), barber, offers);
        }, () -> request == directoryRequest, data -> {
            directory = data;
            updating = true;
            try {
                customers.rows(data.customers(), data.customers().isEmpty() ? "No customers yet" : "Search by name or phone",
                        data.customers().stream().filter(item -> preferredCustomer != null && item.id() == preferredCustomer.id())
                                .findFirst().orElse(null));
                services.rows(data.catalog(), pinned != null && data.catalog().isEmpty() ? "No services fit this time" : "Choose a service",
                        data.catalog().stream().filter(item -> previousService != null && item.id() == previousService.id())
                                .findFirst().orElse(null));
                if (data.customers().isEmpty()) fresh = true;
                updateFields();
            } finally {
                updating = false;
            }
            updateCustomer(previous);
        });
    }

    private void customerChanged() {
        updateCustomer(slots.selected());
    }

    private void updateCustomer(BookingTime previous) {
        if (updating || directory == null) return;
        customers.enabled(!fresh);
        boolean ready = fresh || customers.selected() != null;
        services.enabled(ready);
        if (!ready) form.hint("Choose a customer, or select New customer.");
        else if (requestedSlot != null && directory.catalog().isEmpty()) {
            form.hint("No assigned service fits this time. Open Advanced options to browse all services and times.");
        } else {
            form.hint("Choose a service to see its price and available time.");
        }
        loadBarbers(previous);
    }

    private void loadBarbers() { loadBarbers(slots.selected()); }

    private void loadBarbers(BookingTime previousTime) {
        if (updating || directory == null) return;
        long request = ++barberRequest;
        Service service = services.selected();
        AssignedBarber previous = barbers.selected();
        if (requestedSlot != null) {
            var offer = service == null ? null : directory.offers().get(service.id());
            var pinned = offer == null ? null : new AssignedBarber(directory.barber(), offer.pricing());
            updateBarbers(pinned == null ? List.of() : List.of(pinned), pinned);
            loadSlots(null);
            return;
        }

        updateBarbers(List.of(), null);
        loadSlots(null);
        if (service == null || (!fresh && customers.selected() == null)) return;
        form.fetchWhenCurrent(() -> window.data.offerings.eligibleBarbers(service.id()), () -> request == barberRequest, eligible -> {
            AssignedBarber selection = eligible.stream().filter(entry -> previous != null && entry.barber().id() == previous.barber().id())
                    .findFirst().orElse(null);
            updateBarbers(eligible, selection);
            loadSlots(previousTime);
            if (eligible.isEmpty()) form.hint("No barber offers this service. Choose another service or assign a barber in Services.");
        });
    }

    private void updateBarbers(List<AssignedBarber> rows, AssignedBarber selected) {
        updating = true;
        try {
            barbers.rows(rows, rows.isEmpty() ? "Choose a service with an assigned barber" : "Choose an eligible barber", selected);
            barbers.enabled(requestedSlot == null && !rows.isEmpty());
        } finally {
            updating = false;
        }
    }

    private void loadSlots() { loadSlots(slots.selected()); }

    private void loadSlots(BookingTime previous) {
        if (updating || directory == null) return;
        long request = ++slotRequest;
        slotsReady = false;
        pinnedTime = null;
        slots.enabled(false);
        slots.rows(List.of(), "Choose a service and barber", null);
        form.valid(false);
        AssignedBarber barber = barbers.selected();
        var offering = barber == null ? null : barber.pricing();
        if (offering == null) {
            charges.setText("Choose a service to see charges.");
            return;
        }
        var quote = SchedulingService.quote(offering);
        charges.setText(Format.money(quote.price()) + " · commission " + Format.money(quote.commission()));
        Customer customer = customers.selected();
        if (!fresh && customer == null) return;
        Integer customerId = fresh ? null : customer.id();
        LocalDate day;
        try {
            day = date.text.getText().isBlank() ? null : date.read();
        } catch (IllegalArgumentException invalid) {
            form.hint(invalid.getMessage());
            return;
        }
        var notBefore = historical.isSelected() ? null : window.shopNow();
        if (day != null && (notBefore == null || day.atStartOfDay().isAfter(notBefore))) notBefore = day.atStartOfDay();
        LocalDateTime cutoff = notBefore;
        Availability pinned = requestedSlot;
        form.fetchWhenCurrent(() -> {
            var rows = window.data.scheduler.bookingTimes(offering.id(), customerId, null, cutoff).stream()
                    .filter(time -> pinned == null ? day == null || time.start().toLocalDate().equals(day)
                            : time.pieces().getFirst().equals(pinned)).toList();
            if (!rows.isEmpty()) return new TimeOptions(rows, "");
            if (pinned != null) {
                return new TimeOptions(rows, "This interval is unavailable for this customer. Choose another slot or open Advanced options.");
            }
            var candidates = window.data.offerings.eligibleBarbers(offering.serviceId()).stream()
                    .filter(entry -> entry.barber().id() != offering.barberId()).toList();
            for (var candidate : candidates) {
                var other = window.data.scheduler.bookingTimes(candidate.pricing().id(), customerId, null, cutoff).stream()
                        .filter(time -> day == null || time.start().toLocalDate().equals(day)).findFirst();
                if (other.isPresent()) return new TimeOptions(rows,
                        "Try " + ShopData.barberName(candidate.barber()) + " on " + slot(other.get()) + ".");
            }
            return new TimeOptions(rows, "No matching times. Try another date, barber or service, or add Working hours in Availability.");
        }, () -> request == slotRequest, options -> {
            slotsReady = true;
            if (pinned == null) {
                slots.rows(options.slots(), options.slots().isEmpty() ? "No compatible times" : "Choose a time · earliest first", previous);
                slots.enabled(!options.slots().isEmpty());
            } else {
                pinnedTime = options.slots().isEmpty() ? null : options.slots().getFirst();
                timeSummary.setText(slot(pinnedTime == null ? new BookingTime(List.of(pinned), pinned.end()) : pinnedTime));
            }
            form.hint(options.slots().isEmpty()
                    ? pinned != null && cutoff != null && pinned.start().isBefore(cutoff)
                        ? "This is a past interval. Open Advanced options to include historical slots."
                        : options.remedy()
                    : "Review the time and charges, then confirm.");
            validate();
        });
    }

    private void validate() {
        form.valid(slotsReady && (requestedSlot == null ? slots.selected() != null : pinnedTime != null)
                && (!fresh || phoneMatch == null));
    }

    private Runnable booking() {
        var offering = EditDialog.require(barbers.selected(), "Choose an eligible barber.").pricing();
        var time = EditDialog.require(requestedSlot == null ? slots.selected() : pinnedTime, "Choose a compatible time.");
        if (!historical.isSelected() && time.start().isBefore(window.shopNow())) {
            throw new IllegalArgumentException("This slot has already started. Refresh the choices or include historical slots.");
        }
        var channel = EditDialog.require(EditDialog.selected(channels), "Choose a booking channel.");
        if (fresh) {
            String given = FormActions.required(first.getText(), "First name");
            String family = FormActions.required(last.getText(), "Last name");
            String number = FormActions.required(phone.getText(), "Phone number");
            return () -> window.data.scheduler.bookNewCustomer(given, family, number, offering, time, channel);
        }
        Customer customer = EditDialog.require(customers.selected(), "Choose an existing customer.");
        return () -> window.data.scheduler.book(customer.id(), offering, time, channel);
    }

    static void reschedule(DesktopWindow window, ScheduleEntry entry) {
        var appointment = entry.appointment();
        var dialog = new EditDialog(window, "Reschedule appointment", "Confirm reschedule");
        dialog.field("Customer", Theme.text(entry.customer()));
        dialog.field("Barber and service", Theme.text(entry.barber() + " · " + entry.service()));
        dialog.field("Current slot", Theme.text(Format.DATE_TIME.format(entry.start())));
        dialog.field("Original charges", Theme.text(Format.money(appointment.price())
                + " · commission " + Format.money(appointment.commissionAmount())));
        var date = ShopInput.date("Reschedule date", null, () -> window.shopNow().toLocalDate(), 10);
        dialog.field("Filter by date", date);
        var slots = timeChoices(dialog, "New time slot");
        long[] revision = {0};
        Runnable refresh = () -> {
            long pending = ++revision[0];
            dialog.valid(false);
            slots.enabled(false);
            LocalDate filter;
            try {
                filter = date.text.getText().isBlank() ? null : date.read();
            } catch (IllegalArgumentException invalid) {
                dialog.hint(invalid.getMessage());
                return;
            }
            dialog.fetchWhenCurrent(() -> window.data.scheduler.bookingTimes(appointment.barberServiceId(),
                    appointment.customerId(), appointment.id(), filter == null ? null : filter.atStartOfDay()).stream()
                    .filter(time -> time.pieces().stream().noneMatch(piece -> piece.id() == appointment.availabilityId()))
                    .filter(time -> filter == null || time.start().toLocalDate().equals(filter)).toList(), () -> pending == revision[0], rows -> {
                slots.rows(rows, rows.isEmpty() ? "No compatible slots" : "Choose a new time", slots.selected());
                slots.enabled(!rows.isEmpty());
                dialog.hint(rows.isEmpty() ? "Try a different date or clear the date to show all compatible times."
                        : "Choose a time and confirm. The original price and commission are kept.");
                dialog.valid(slots.selected() != null);
            });
        };
        slots.onChange(() -> dialog.valid(slots.selected() != null));
        date.onEdit(refresh);
        dialog.extra(Theme.button("Refresh choices", Glyph.REFRESH, false, refresh));
        refresh.run();
        dialog.open(() -> {
            var time = EditDialog.require(slots.selected(), "Choose a new time slot.");
            return () -> window.data.scheduler.reschedule(appointment, time);
        });
    }

    private static SearchableChoice<BookingTime> timeChoices(EditDialog dialog, String name) {
        var choices = new SearchableChoice<>(dialog, name, BookingDialog::slot, "Loading available times…", true);
        choices.matching((time, query) -> {
            try { return time.start().toLocalTime().equals(ShopInput.parseTime(query)); }
            catch (RuntimeException invalid) {
                return slot(time).toLowerCase(java.util.Locale.ROOT).contains(query.toLowerCase(java.util.Locale.ROOT));
            }
        });
        return choices;
    }

    private String serviceName(Service service) {
        var offering = directory == null ? null : directory.offers().get(service.id());
        return service.name() + " · " + service.durationMinutes() + " min"
                + (offering == null ? "" : " · " + Format.money(offering.pricing().price()));
    }

    static boolean matchesCustomer(Customer customer, String query) {
        String text = query.strip().toLowerCase(java.util.Locale.ROOT);
        if (customerName(customer).toLowerCase(java.util.Locale.ROOT).contains(text)
                || Integer.toString(customer.id()).equals(text.replaceFirst("^#", ""))) return true;
        String phone = phoneDigits(text);
        return text.matches("[+0-9() .-]+") && !phone.isEmpty() && phoneDigits(customer.phoneNumber()).contains(phone);
    }

    private static String phoneDigits(String phone) { return phone.replaceAll("[^0-9]", ""); }

    private static String customerName(Customer customer) {
        return customer.firstName() + " " + customer.lastName() + " · " + customer.phoneNumber();
    }

    private static String slot(BookingTime time) {
        return Format.DATE.format(time.start()) + " · " + Format.timeWindow(time.start(), time.end());
    }
}
