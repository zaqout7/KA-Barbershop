package com.kabarbershop.desktop;

import com.kabarbershop.BarbershopApp;
import com.kabarbershop.database.Database;
import com.kabarbershop.model.AppointmentStatus;
import com.kabarbershop.model.Availability;
import com.kabarbershop.model.BookingChannel;
import com.kabarbershop.model.DateRange;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Map;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.text.JTextComponent;

import static com.kabarbershop.desktop.DesktopIntegration.*;

final class BusinessWorkflows {
    private static final String CUSTOMER = "Workflow Client";
    private static final String BARBER = "Workflow Stylist";
    private static final String SERVICE = "Workflow Cut";
    private static final String PHONE = "0103000001";
    private static final String NEW_PHONE = "0103000004";
    private static final String DAY = "2027-01-10";
    private final DesktopIntegration ui;
    private final ShopData data = new ShopData(new Database());

    BusinessWorkflows(DesktopIntegration ui) {
        this.ui = ui;
    }

    void run() throws Exception {
        customers();
        catalogs();
        availability();
        booking();
        reviewsAndRestart();
        System.out.println("PASS Phase 4 Swing write workflows and persistence.");
    }

    private void customers() throws Exception {
        ui.navigate(DesktopWindow.Route.CUSTOMERS);
        ui.rows("Customer records", 5);
        select("Customer records", "Ahmad Hassan");
        ui.showDialog("Delete customer", "Delete customer");
        capture("Delete customer", "dialog-delete.png");
        ui.dialogButton("Delete customer", "Delete customer");
        feedback("Delete customer", "related record");
        ui.dialogButton("Delete customer", "Cancel");

        ui.showDialog("Add customer", "Add customer");
        capture("Add customer", "dialog-customer.png");
        saveContact("Add customer", "Workflow", "Draft", PHONE);
        ui.rows("Customer records", 6);
        select("Customer records", "Workflow Draft");
        ui.showDialog("Edit customer", "Edit customer");
        saveContact("Edit customer", "Workflow", "Client", PHONE);

        ui.showDialog("Add customer", "Add customer");
        fill("Add customer", Map.of("First name", "Temporary", "Last name", "Customer", "Phone number", PHONE.substring(0, 4) + "-" + PHONE.substring(4)));
        ui.dialogButton("Add customer", "Save");
        feedback("Add customer", "already belongs");
        fill("Add customer", Map.of("Phone number", "0103000002"));
        save("Add customer", "Save");
        ui.rows("Customer records", 7);
        select("Customer records", "Temporary Customer");
        confirm("Delete customer");
        ui.rows("Customer records", 6);
        check(data.customers.search("Temporary").isEmpty(), "Customer deletion persisted");
        System.out.println("PASS customer CRUD, duplicate phone, and referenced delete via Swing.");
    }

    private void catalogs() throws Exception {
        ui.navigate(DesktopWindow.Route.BARBERS);
        ui.rows("Barber records", 5);
        ui.showDialog("Add barber", "Add barber");
        ui.dialogButton("Add barber", "Generate 30 days of working hours");
        saveContact("Add barber", "Workflow", "Barber", "0103000003");
        ui.rows("Barber records", 6);
        select("Barber records", "Workflow Barber");
        ui.showDialog("Edit barber", "Edit barber");
        saveContact("Edit barber", "Workflow", "Stylist", "0103000003");
        ui.showDialog("Add barber", "Add barber");
        saveContact("Add barber", "Temporary", "Barber", "0103000006");
        ui.rows("Barber records", 7);
        var scheduled = data.barbers.search("Temporary Barber").getFirst();
        check(!data.availability.byBarber(scheduled.id(), DateRange.allTime(), false).isEmpty(), "New barber got working hours");
        select("Barber records", "Temporary Barber");
        confirm("Delete barber");
        ui.rows("Barber records", 6);
        ui.set("Search barbers", "Workflow");
        ui.rows("Barber records", 1);
        ui.set("Search barbers", "");
        ui.rows("Barber records", 6);

        ui.navigate(DesktopWindow.Route.SERVICES);
        ui.rows("Service catalog", 5);
        addService("Workflow Draft", "25");
        ui.rows("Service catalog", 6);
        select("Service catalog", "Workflow Draft");
        ui.showDialog("Edit service", "Edit service");
        fill("Edit service", Map.of("Service name", SERVICE, "Duration (minutes)", "30"));
        save("Edit service", "Save");
        ui.set("Search services", SERVICE);
        ui.rows("Service catalog", 1);
        select("Service catalog", SERVICE);
        ui.showDialog("Assign to barber", "Assign service");
        choose("Assign service", "Barber", BARBER);
        fill("Assign service", Map.of("Price (ILS)", "45.00", "Commission rate (%)", "140"));
        ui.dialogButton("Assign service", "Assign");
        feedback("Assign service", "between 0 and 100");
        fill("Assign service", Map.of("Commission rate (%)", "40"));
        capture("Assign service", "dialog-assignment.png");
        save("Assign service", "Assign");
        ui.rows("Barber-specific pricing", 1);
        ui.showDialog("Assign to barber", "Assign service");
        choose("Assign service", "Barber", BARBER);
        fill("Assign service", Map.of("Price (ILS)", "45.00", "Commission rate (%)", "40"));
        ui.dialogButton("Assign service", "Assign");
        feedback("Assign service", "already exists");
        ui.dialogButton("Assign service", "Cancel");

        ui.set("Search services", "");
        addService("Temporary service", "10");
        ui.rows("Service catalog", 7);
        select("Service catalog", "Temporary service");
        ui.showDialog("Assign to barber", "Assign service");
        choose("Assign service", "Barber", BARBER);
        fill("Assign service", Map.of("Price (ILS)", "12", "Commission rate (%)", "25"));
        save("Assign service", "Assign");
        ui.rows("Barber-specific pricing", 1);
        ui.selectFirst("Barber-specific pricing");
        confirm("Remove assignment");
        ui.rows("Barber-specific pricing", 0);
        confirm("Delete service");
        ui.rows("Service catalog", 6);
        System.out.println("PASS barber and service CRUD, search, assignments, duplicate assignments, and commission validation via Swing.");
    }

    private void addService(String name, String minutes) throws Exception {
        ui.showDialog("Add service", "Add service");
        fill("Add service", Map.of("Service name", name, "Duration (minutes)", minutes));
        save("Add service", "Save");
    }

    private void availability() throws Exception {
        ui.navigate(DesktopWindow.Route.AVAILABILITY);
        ui.rows("Availability windows", 7);
        ui.choose("Availability barber", BARBER);
        ui.rows("Availability windows", 0);
        addSlot("09:00", "09:45", true);
        addSlot("10:00", "10:45", false);
        addSlot("11:00", "11:45", false);
        addSlot("12:00", "12:15", false);
        ui.rows("Availability windows", 4);
        ui.showDialog("Add availability", "Add availability");
        choose("Add availability", "Barber", BARBER);
        fill("Add availability", Map.of("Starts", DAY + " 09:15", "Ends", DAY + " 09:30"));
        ui.dialogButton("Add availability", "Save");
        feedback("Add availability", "overlaps");
        ui.dialogButton("Add availability", "Cancel");
        select("Availability windows", java.time.LocalDateTime.parse(DAY + "T12:00"));
        ui.showDialog("Edit availability", "Edit availability");
        fill("Edit availability", Map.of("Starts", DAY + " 13:00", "Ends", DAY + " 13:15"));
        save("Edit availability", "Save");
        select("Availability windows", java.time.LocalDateTime.parse(DAY + "T13:00"));
        confirm("Delete availability");
        ui.rows("Availability windows", 3);
        System.out.println("PASS availability create, edit, delete, and overlap rejection via Swing.");
    }

    private void addSlot(String from, String to, boolean picture) throws Exception {
        ui.showDialog("Add availability", "Add availability");
        choose("Add availability", "Barber", BARBER);
        if (picture) {
            capture("Add availability", "dialog-availability.png");
        }
        fill("Add availability", Map.of("Starts", DAY + " " + from, "Ends", DAY + " " + to));
        save("Add availability", "Save");
        await("New slot is visible", () -> hasValue("Availability windows", java.time.LocalDateTime.parse(DAY + "T" + from)));
    }

    private void booking() throws Exception {
        ui.appointmentList();
        ui.rows("Appointments table", 8);
        newBooking(false, "09:00", "");
        capture("New appointment", "dialog-booking.png");
        try (var connection = DriverManager.getConnection(System.getenv("KA_DB_URL"),
                System.getenv("KA_DB_USER"), System.getenv("KA_DB_PASSWORD"))) {
            connection.setAutoCommit(false);
            try (var lock = connection.prepareStatement("LOCK TABLE appointment IN ACCESS EXCLUSIVE MODE")) {
                lock.execute();
            }
            ui.dialogButton("New appointment", "Confirm booking");
            await("Submit disabled while the write is blocked",
                    () -> !button(dialog("New appointment"), "Confirm booking").isEnabled());
            edt(() -> { button(dialog("New appointment"), "Confirm booking").doClick(0); return null; });
            connection.rollback();
        }
        closed("New appointment");
        ui.rows("Appointments table", 9);

        ui.navigate(DesktopWindow.Route.BARBERS);
        ui.rows("Barber records", 6);
        select("Barber records", BARBER);
        ui.rows("Assigned services", 1);
        ui.selectFirst("Assigned services");
        ui.showDialog("Edit pricing", "Edit pricing");
        fill("Edit pricing", Map.of("Price (ILS)", "50.00", "Commission rate (%)", "50"));
        capture("Edit pricing", "dialog-pricing.png");
        save("Edit pricing", "Save");

        ui.appointmentList();
        ui.rows("Appointments table", 9);
        select("Appointments table", CUSTOMER);
        ui.showDialog("Reschedule", "Reschedule appointment");
        choose("Reschedule appointment", "New time slot", "10:00");
        capture("Reschedule appointment", "dialog-reschedule.png");
        save("Reschedule appointment", "Confirm reschedule");
        select("Appointments table", CUSTOMER);
        check(edt(() -> ui.table("Appointments table").getValueAt(ui.table("Appointments table").getSelectedRow(), 6)
                .equals(new BigDecimal("45.00"))), "Rescheduling kept the booked price after repricing");
        check(edt(() -> ui.table("Appointments table").getValueAt(ui.table("Appointments table").getSelectedRow(), 7)
                .equals(new BigDecimal("18.00"))), "Rescheduling kept the booked commission");
        confirm("Complete");

        newBooking(true, "11:00", "0103000009");
        capture("New appointment", "dialog-new-customer-booking.png");
        int barberId = data.barbers.search(BARBER).getFirst().id();
        int offeringId = data.offerings.byBarber(barberId).getFirst().pricing().id();
        Availability conflicting = data.scheduler.compatibleSlots(offeringId, null, null).stream()
                .filter(slot -> slot.start().getHour() == 11).findFirst().orElseThrow();
        int seedCustomer = data.customers.list().getFirst().id();
        data.scheduler.book(seedCustomer, offeringId, conflicting.id(), BookingChannel.PHONE);
        ui.dialogButton("New appointment", "Confirm booking");
        feedback("New appointment", "already has a booking");
        check(data.customers.search("0103000009").isEmpty(), "Failed booking rolled back new customer");
        ui.dialogButton("New appointment", "Advanced options");
        ui.dialogButton("New appointment", "Refresh choices");
        await("Stale slot removed from the choices", () -> option("New appointment", "Time slot", "11:00") < 0
                && option("New appointment", "Time slot", "09:00") > 0);
        fill("New appointment", Map.of("Phone number", NEW_PHONE));
        choose("New appointment", "Time slot", "09:00");
        save("New appointment", "Confirm booking");
        ui.rows("Appointments table", 11);
        select("Appointments table", "Integrated Guest");
        confirm("Cancel appointment");
        select("Appointments table", java.time.LocalDateTime.parse(DAY + "T11:00"));
        confirm("Mark not attended");
        check(data.customers.search(NEW_PHONE).size() == 1, "New customer saved with booking");
        var appointments = data.reports.schedule(DateRange.allTime());
        check(appointments.stream().anyMatch(row -> row.customer().equals("Integrated Guest")
                && row.appointment().status() == AppointmentStatus.CANCELED), "Cancellation persisted");
        check(appointments.stream().anyMatch(row -> row.appointment().availabilityId() == conflicting.id()
                && row.appointment().status() == AppointmentStatus.NOT_ATTENDED), "Not-attended status persisted");
        var committed = appointments.stream()
                .filter(row -> row.customer().equals(CUSTOMER)).findFirst().orElseThrow();
        check(committed.appointment().status() == AppointmentStatus.COMPLETED, "Completed appointment persisted");
        check(committed.start().equals(java.time.LocalDateTime.parse(DAY + "T10:00"))
                && committed.appointment().barberServiceId() == offeringId, "Rescheduling retained original service and changed time");
        System.out.println("PASS existing and new customer booking, duplicate click guard, concurrent conflict, atomic rollback, rescheduling, and all terminal states.");
    }

    private void newBooking(boolean newCustomer, String time, String phone) throws Exception {
        ui.showDialog("New appointment", "New appointment");
        if (newCustomer) {
            ui.dialogButton("New appointment", "New customer");
            fill("New appointment", Map.of("First name", "Integrated", "Last name", "Guest", "Phone number", phone));
        } else {
            choose("New appointment", "Customer", CUSTOMER);
        }
        choose("New appointment", "Service", SERVICE);
        choose("New appointment", "Barber", BARBER);
        check(edt(() -> ((JComboBox<?>) named(dialog("New appointment"), "Barber")).getItemCount() == 2),
                "Only assigned barbers are available for the selected service");
        choose("New appointment", "Time slot", time);

    }

    private void reviewsAndRestart() throws Exception {
        ui.navigate(DesktopWindow.Route.REVIEWS);
        ui.rows("Reviews table", 5);
        ui.showDialog("Add review", "Add review");
        choose("Add review", "Completed appointment", CUSTOMER);
        check(edt(() -> option("Add review", "Completed appointment", "Integrated Guest") == -1),
                "Canceled appointment excluded from review choices");
        fill("Add review", Map.of("Rating (0–10)", "11", "Comments", "Workflow review"));
        ui.dialogButton("Add review", "Save review");
        feedback("Add review", "between 0 and 10");
        fill("Add review", Map.of("Rating (0–10)", "9"));
        capture("Add review", "dialog-review.png");
        save("Add review", "Save review");
        ui.rows("Reviews table", 6);
        ui.set("Search reviews", "Workflow review");
        ui.rows("Reviews table", 1);
        ui.selectFirst("Reviews table");
        ui.showDialog("Edit review", "Edit review");
        fill("Edit review", Map.of("Rating (0–10)", "10", "Comments", "Edited review"));
        save("Edit review", "Save review");
        ui.set("Search reviews", "Edited review");
        ui.rows("Reviews table", 1);
        ui.selectFirst("Reviews table");
        confirm("Delete review");
        ui.rows("Reviews table", 0);
        ui.navigate(DesktopWindow.Route.REPORTS);
        await("Completed write reflected in financial reports", () ->
                hasLabel(ui.frame, "ILS 158.00") && hasLabel(ui.frame, "ILS 67.20") && hasLabel(ui.frame, "ILS 90.80"));

        edt(() -> { ui.frame.dispose(); return null; });
        var java = Path.of(System.getProperty("java.home"), "bin", "java");
        var process = new ProcessBuilder(java.toString(), "-cp", System.getProperty("java.class.path"),
                BusinessWorkflows.class.getName(), ui.screenshots.toString()).inheritIO().start();
        if (!process.waitFor(35, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new AssertionError("Application restart verification timed out");
        }
        check(process.exitValue() == 0, "A new application process read the saved data");
        System.out.println("PASS review CRUD and eligibility, refreshed financial reports, and persistence in a new application process.");
    }

    public static void main(String[] args) throws Exception {
        BarbershopApp.main(new String[0]);
        await("Fresh desktop window after restart", () -> frame() != null);
        DesktopWindow window = edt(DesktopIntegration::frame);
        try {
            DesktopIntegration restarted = new DesktopIntegration(window, Path.of(args[0]));
            restarted.appointmentList();
            restarted.rows("Appointments table", 11);
            restarted.navigate(DesktopWindow.Route.REPORTS);
            await("Reports persisted across application restart", () -> hasLabel(window, "ILS 90.80"));
        } finally {
            edt(() -> { window.dispose(); return null; });
        }
    }

    private void saveContact(String title, String first, String last, String phone) throws Exception {
        fill(title, Map.of("First name", first, "Last name", last, "Phone number", phone));
        save(title, "Save");
    }

    private void fill(String title, Map<String, String> values) throws Exception {
        for (String field : List.of("Starts", "Ends")) {
            if (values.containsKey(field)) {
                edt(() -> {
                    CalendarIntegration.setDateTime(dialog(title), field, FormActions.time(values.get(field), field));
                    return null;
                });
            }
        }
        edt(() -> {
            values.forEach((field, value) -> {
                if (!field.equals("Starts") && !field.equals("Ends"))
                    ((JTextComponent) named(dialog(title), field)).setText(value);
            });
            return null;
        });
    }

    private void choose(String title, String field, String label) throws Exception {
        await("Choice available: " + label, () -> option(title, field, label) >= 0);
        edt(() -> {
            ((JComboBox<?>) named(dialog(title), field)).setSelectedIndex(option(title, field, label));
            return null;
        });
    }

    private static int option(String title, String field, String label) {
        JComboBox<?> options = (JComboBox<?>) named(dialog(title), field);
        for (int i = 0; i < options.getItemCount(); i++) {
            if (options.getItemAt(i).toString().contains(label)) {
                return i;
            }
        }
        return -1;
    }

    private void select(String table, Object value) throws Exception {
        await("Records show " + value, () -> hasValue(table, value));
        edt(() -> {
            int index = row(table, value);
            ui.table(table).setRowSelectionInterval(index, index);
            return null;
        });
    }

    private boolean hasValue(String table, Object value) {
        return row(table, value) >= 0;
    }

    private int row(String table, Object value) {
        var rows = ui.table(table);
        if (rows != null) {
            for (int i = 0; i < rows.getRowCount(); i++) {
                for (int j = 0; j < rows.getColumnCount(); j++) {
                    if (value.equals(rows.getValueAt(i, j))) {
                        return i;
                    }
                }
            }
        }
        return -1;
    }

    private void confirm(String title) throws Exception {
        ui.showDialog(title, title);
        save(title, title);
        await("Refreshed records", () -> !hasLabel(ui.frame, "Loading"));
    }

    private void save(String title, String action) throws Exception {
        await(action + " enabled", () -> button(dialog(title), action).isEnabled());
        ui.dialogButton(title, action);
        closed(title);
        await("Screen refreshed after " + title, () -> !hasLabel(ui.frame, "Loading"));
    }

    private static void closed(String title) throws Exception {
        await(title + " saved and closed", () -> dialog(title) == null);
    }

    private static void feedback(String title, String message) throws Exception {
        await(title + " shows " + message, () -> ((JTextArea) named(dialog(title), "Form feedback"))
                .getText().contains(message));
    }

    private void capture(String title, String file) throws Exception {
        ui.captureDialog(edt(() -> dialog(title)), file);
    }
}
