package com.kabarbershop.desktop;

import com.kabarbershop.BarbershopApp;
import com.kabarbershop.database.Database;
import com.kabarbershop.database.SchedulingService;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.LocalDateTime;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.text.JTextComponent;

import static com.kabarbershop.desktop.DesktopIntegration.*;

final class QualityDesktop {
    private final DesktopIntegration ui;

    QualityDesktop(DesktopIntegration ui) {
        this.ui = ui;
    }

    void regressions() throws Exception {
        sortedSelectionAndDates();
        bookingScope();
        timestampPrecision();
    }

    private void sortedSelectionAndDates() throws Exception {
        ui.appointmentList();
        ui.rows("Appointments table", 8);
        edt(() -> {
            ui.table("Appointments table").getRowSorter().toggleSortOrder(6);
            return null;
        });
        ui.selectFirst("Appointments table");
        ui.showDialog("View details", "Appointment #6");
        ui.dialogButton("Appointment #6", "Close");
        edt(() -> { ui.table("Appointments table").getRowSorter().setSortKeys(java.util.List.of()); return null; });
        ui.set("From date", "2026-02-30");
        ui.set("Through date", "2026-12-01");
        ui.click("Apply dates");
        await("Invalid date error names the field", () -> hasLabel(ui.frame,
                "From date must be a valid date in YYYY-MM-DD format."));
        ui.set("From date", "2026-12-02");
        ui.click("Apply dates");
        await("Reverse range error", () -> hasLabel(ui.frame, "Through date must be on or after From date."));
        ui.set("From date", "");
        ui.set("Through date", "");
        ui.click("Apply dates");
        ui.rows("Appointments table", 8);
        System.out.println("PASS sorted selection opens the correct appointment; invalid, reverse, and blank date range inputs.");
    }

    private void bookingScope() throws Exception {
        SchedulingService scheduler = new SchedulingService(new Database());
        LocalDateTime cutoff = edt(ui.frame::shopNow);
        var atBoundary = scheduler.createAvailability(1, cutoff, cutoff.plusMinutes(30));
        var tomorrow = scheduler.createAvailability(1, cutoff.plusDays(1), cutoff.plusDays(1).plusMinutes(30));
        ui.showDialog("New appointment", "New appointment");
        choose("Customer", "Ahmad");
        choose("Service", "Classic Haircut");
        choose("Barber", "Rami");
        await("Current and future slots displayed", () -> option("Time slot", "10 Dec 2026") > 0
                && option("Time slot", "11 Dec 2026") > 0);
        check(edt(() -> option("Time slot", "02 Dec 2026") == -1), "Past slot excluded by default");
        choose("Time slot", "11 Dec 2026");
        ui.dialogButton("New appointment", "Cancel");
        ui.rows("Appointments table", 8);
        ui.showDialog("New appointment", "New appointment");
        choose("Customer", "Ahmad");
        choose("Service", "Classic Haircut");
        choose("Barber", "Rami");
        ui.dialogButton("New appointment", "Advanced options");
        edt(() -> {
            ((JCheckBox) named(dialog("New appointment"), "Include historical slots")).doClick(0);
            return null;
        });
        await("Explicit historical option includes original December slot",
                () -> option("Time slot", "02 Dec 2026") > 0);
        choose("Time slot", "02 Dec 2026");
        ui.captureDialog(edt(() -> dialog("New appointment")), "dialog-historical-slot.png");
        ui.dialogButton("New appointment", "Confirm booking");
        ui.rows("Appointments table", 9);
        var appointments = new ShopData(new Database()).reports.schedule(com.kabarbershop.model.DateRange.day(
                java.time.LocalDate.of(2026, 12, 2)));
        var booked = appointments.stream().filter(row -> row.appointment().status()
                == com.kabarbershop.model.AppointmentStatus.UPCOMING).findFirst().orElseThrow();
        check(booked.start().equals(LocalDateTime.parse("2026-12-02T09:00")), "Historical slot was persisted");
        scheduler.deleteAppointment(booked.appointment().id());
        scheduler.deleteAvailability(atBoundary.id());
        scheduler.deleteAvailability(tomorrow.id());
        System.out.println("PASS controlled-clock booking cutoff, historical opt-in, and canceled booking form.");
    }

    private void timestampPrecision() throws Exception {
        SchedulingService scheduler = new SchedulingService(new Database());
        var precise = LocalDateTime.parse("2027-03-15T09:01:13.123456");
        var slot = scheduler.createAvailability(1, precise, precise.plusHours(1));
        ui.navigate(DesktopWindow.Route.AVAILABILITY);
        ui.rows("Availability windows", 8);
        edt(() -> {
            var table = ui.table("Availability windows");
            for (int row = 0; row < table.getRowCount(); row++) {
                if (precise.equals(table.getValueAt(row, 1))) {
                    table.setRowSelectionInterval(row, row);
                    return null;
                }
            }
            throw new AssertionError("Timestamp fixture unavailable");
        });
        ui.showDialog("Edit availability", "Edit availability");
        check(edt(() -> ((JTextComponent) named(dialog("Edit availability"), "Starts date")).getText().equals("2027-03-15")
                && ((JTextComponent) named(dialog("Edit availability"), "Starts time")).getText().equals("09:01:13.123456")), "Editor preserves seconds and microseconds");
        ui.dialogButton("Edit availability", "Save");
        await("Availability editor saved", () -> dialog("Edit availability") == null);
        check(new ShopData(new Database()).availability.find(slot.id()).orElseThrow().start().equals(precise),
                "Saving an unchanged timestamp is lossless");
        scheduler.deleteAvailability(slot.id());
        System.out.println("PASS timestamp precision survives opening and saving the Swing editor.");
    }

    private void choose(String field, String label) throws Exception {
        await(label + " becomes selectable", () -> option(field, label) >= 0);
        edt(() -> {
            ((JComboBox<?>) named(dialog("New appointment"), field)).setSelectedIndex(option(field, label));
            return null;
        });
    }

    private static int option(String field, String label) {
        JComboBox<?> combo = (JComboBox<?>) named(dialog("New appointment"), field);
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (combo.getItemAt(i).toString().contains(label)) {
                return i;
            }
        }
        return -1;
    }

    static void connectionRace(Path screenshots) throws Exception {
        var previous = edt(DesktopIntegration::frame);
        edt(() -> { previous.dispose(); return null; });
        try (var listener = new java.net.ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))) {
            listener.setSoTimeout(5000);
            String delayed = "jdbc:postgresql://127.0.0.1:" + listener.getLocalPort()
                    + "/delayed?sslmode=disable&connectTimeout=5&socketTimeout=10";
            var settings = new com.kabarbershop.database.DatabaseSettings(delayed, System.getenv("KA_DB_USER"),
                    System.getenv("KA_DB_PASSWORD"));
            javax.swing.SwingUtilities.invokeLater(() -> DesktopWindow.open(
                    java.time.Clock.system(Format.SHOP_ZONE), new Database(settings)));
            await("Window with in-flight startup connection", () -> frame() != null);
            var ui = new DesktopIntegration(edt(DesktopIntegration::frame), screenshots);
            try (var startup = listener.accept()) {
                ui.showDialog("Database settings", "Database settings");
                edt(() -> {
                    var form = dialog("Database settings");
                    ((JTextComponent) named(form, "Database URL")).setText(System.getenv("KA_DB_URL"));
                    ((JTextComponent) named(form, "Database username")).setText(System.getenv("KA_DB_USER"));
                    ((JTextComponent) named(form, "Database password")).setText(System.getenv("KA_DB_PASSWORD"));
                    return null;
                });
                ui.dialogButton("Database settings", "Connect");
                ui.rows("Daily schedule", 0);
            }
            // Allow the late startup failure to be delivered to the EDT.
            Thread.sleep(800);
            check(edt(() -> hasLabel(ui.frame, "Connected to PostgreSQL")), "Late failure cannot replace the successful choice");
        }
        System.out.println("PASS a late startup connection failure cannot overwrite successful session settings.");
    }

    static void emptyDatabase(Path screenshots) throws Exception {
        try (var connection = DriverManager.getConnection(System.getenv("KA_DB_URL"),
                System.getenv("KA_DB_USER"), System.getenv("KA_DB_PASSWORD"));
             var command = connection.prepareStatement("""
                     TRUNCATE review, appointment, availability, barber_service, service, barber, customer
                     """)) {
            command.executeUpdate();
        }
        BarbershopApp.main(new String[0]);
        await("Empty database window", () -> frame() != null);
        var ui = new DesktopIntegration(edt(DesktopIntegration::frame), screenshots);
        for (var route : DesktopWindow.Route.values()) {
            ui.navigate(route);
            if (route == DesktopWindow.Route.APPOINTMENTS) ui.selectAppointmentList();
            String table = switch (route) {
                case OVERVIEW -> "Daily schedule";
                case APPOINTMENTS -> "Appointments table";
                case CUSTOMERS -> "Customer records";
                case BARBERS -> "Barber records";
                case SERVICES -> "Service catalog";
                case AVAILABILITY -> "Availability windows";
                case REPORTS -> "Revenue breakdown";
                case REVIEWS -> "Reviews table";
            };
            ui.rows(table, 0);
        }
        ui.showDialog("Add review", "Add review");
        check(edt(() -> !button(dialog("Add review"), "Save review").isEnabled()), "No review can be submitted without a booking");
        ui.dialogButton("Add review", "Cancel");
        System.out.println("PASS every screen renders an accessible empty state on an empty PostgreSQL schema.");
    }
}
