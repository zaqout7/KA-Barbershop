package com.kabarbershop.desktop;

import static com.kabarbershop.desktop.DesktopIntegration.*;

import com.kabarbershop.database.BusinessException;
import com.kabarbershop.database.Database;
import com.kabarbershop.database.SchedulingService.Window;
import com.kabarbershop.model.Availability;
import com.kabarbershop.model.DateRange;
import java.awt.Component;
import java.awt.Container;
import java.awt.Robot;
import java.awt.event.KeyEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

public final class CalendarIntegration {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);
    private static final String ADD = "Add availability";

    public static void main(String[] args) throws Exception {
        var directory = Files.createDirectories(Path.of(args[0]));
        SwingUtilities.invokeLater(() -> DesktopWindow.open(
                Clock.fixed(Instant.parse("2026-12-01T06:30:00Z"), Format.SHOP_ZONE)));
        await("Calendar fixture connected", () -> frame() != null && hasLabel(frame(), "Connected to PostgreSQL"));
        var ui = new DesktopIntegration(edt(DesktopIntegration::frame), directory);
        try {
            databaseChecks();
            uiChecks(ui);
        } finally {
            edt(() -> { for (var window : java.awt.Window.getWindows()) window.dispose(); return null; });
        }
        System.out.println("PASS day bounds, slot lengths, batch rollback, history protection, calendar interactions and lifecycle.");
    }

    private static void databaseChecks() {
        var data = new ShopData(new Database());
        var one = data.barbers.find(1).orElseThrow();
        var date = DAY.plusDays(3);
        var midnight = date.atTime(23, 50, 13, 123456000);
        var existing = data.scheduler.createAvailability(one.id(), midnight, midnight.plusMinutes(25));
        for (LocalDate day : List.of(date, date.plusDays(1))) {
            check(data.reports.calendar(day).stream().anyMatch(row -> existing.equals(row.availability())),
                    "Overnight interval appears in both days");
        }
        check(data.reports.calendar(date.plusDays(2)).stream().noneMatch(row -> existing.equals(row.availability())),
                "Schedule is bounded to the chosen day");
        check(data.reports.calendar(DAY).stream().anyMatch(row -> row.booking() != null
                && row.booking().appointment().id() == 7 && row.booking().start().equals(DAY.atTime(10, 0))),
                "Current booking occupies its full linked slot");
        check(data.reports.calendar(DAY.plusDays(1)).stream().filter(row -> row.availability() != null)
                .allMatch(row -> row.booking() == null), "Not attended appointments release the slot");

        var free = new Window(midnight.minusMinutes(30), midnight.minusMinutes(5));
        var conflict = new Window(midnight.minusMinutes(5), midnight.plusMinutes(10));
        reject("overlaps", () -> data.scheduler.createAvailabilityBatch(one, List.of(free, conflict)));
        check(data.availability.byBarber(one.id(), com.kabarbershop.model.DateRange.day(date), false).equals(List.of(existing)),
                "The first insert rolled back when a later slot overlapped");
        reject("appointment history", () -> data.catalog.deleteBarber(one.id()));
        reject("appointment history", () -> data.scheduler.deleteAvailability(1));
        reject("appointment history", () -> data.scheduler.updateAvailability(1, DAY.atTime(8, 0), DAY.atTime(8, 15)));
        var afterEdit = data.scheduler.updateAvailability(existing, midnight, midnight.plusMinutes(30));
        reject("time slot changed", () -> data.scheduler.updateAvailability(existing, midnight, midnight.plusMinutes(45)));
        reject("time slot changed", () -> data.scheduler.deleteAvailability(existing));
        check(data.availability.find(afterEdit.id()).orElseThrow().equals(afterEdit), "Stale update preserved the newer window");

        LocalDateTime starts = DAY.atTime(16, 0);
        for (int minutes : List.of(15, 20, 25, 30, 45, 60, 90, 120, 37)) {
            List<Window> planned = AvailabilityDialog.buildBatch(starts, starts.plusMinutes(2L * minutes + 2), minutes);
            check(planned.size() == 2 && planned.getLast().end().equals(starts.plusMinutes(2L * minutes)),
                    "Only full windows are generated for " + minutes + " minutes");
        }

        data.scheduler.createAvailability(1, DAY.atTime(9, 30), DAY.atTime(9, 55));
        data.scheduler.createAvailability(1, DAY.atTime(10, 30), DAY.atTime(11, 15));
        data.scheduler.createAvailability(2, DAY.atTime(10, 30), DAY.atTime(10, 50));
        data.scheduler.createAvailability(3, DAY.atTime(9, 30), DAY.atTime(10, 0));
        data.scheduler.createAvailability(4, DAY.atTime(10, 0), DAY.atTime(10, 45));
        data.scheduler.createAvailability(5, DAY.atTime(11, 0), DAY.atTime(11, 25));
    }

    private static void uiChecks(DesktopIntegration ui) throws Exception {
        ui.navigate(DesktopWindow.Route.APPOINTMENTS);
        ui.rows("Appointments table", 8);
        ui.click("Calendar");
        await("Booked interval is rendered", () -> interval(ui.frame, "Rami Haddad · Booked · Ahmad Hassan") != null);
        edt(() -> { ui.frame.setBounds(0, 0, 1440, 900); ui.frame.validate(); return null; });
        ui.capture(ui.frame, "calendar-1440x900.png", 1440, 900);
        edt(() -> { ui.frame.setBounds(0, 0, 980, 620); ui.frame.validate(); return null; });
        ui.capture(ui.frame, "calendar-980x620.png", 980, 620);

        edt(() -> { interval(ui.frame, "Rami Haddad · Booked · Ahmad Hassan").requestFocusInWindow(); return null; });
        var robot = new Robot();
        robot.keyPress(KeyEvent.VK_SPACE);
        robot.keyRelease(KeyEvent.VK_SPACE);
        await("Keyboard opens the booked details", () -> dialog("Appointment #1") != null);
        edt(() -> { dialog("Appointment #1").dispose(); return null; });

        activate(ui.frame, "Rami Haddad · Available · 09:30");
        await("Available interval opens a booking with a preselected barber", () -> dialog("New appointment") != null
                && ((JComboBox<?>) named(dialog("New appointment"), "Barber")).getSelectedItem().toString().contains("Rami Haddad"));
        check(edt(() -> ((JComboBox<?>) named(dialog("New appointment"), "Time slot"))
                .getSelectedItem().toString().contains("09:30")), "The requested slot is preselected");
        choose("New appointment", "Customer", "Ahmad Hassan");
        choose("New appointment", "Service offering", "Beard Trim");
        await("Compatibility checks keep the requested slot selected", () ->
                button(dialog("New appointment"), "Confirm booking").isEnabled()
                && ((JComboBox<?>) named(dialog("New appointment"), "Time slot")).getSelectedItem().toString().contains("09:30"));
        edt(() -> { dialog("New appointment").dispose(); return null; });

        activate(ui.frame, "Rami Haddad · Unavailable · 08:30 – 09:00");
        await("Unavailable interval opens availability editor", () -> dialog(ADD) != null);
        check(edt(() -> ((JFormattedTextField) named(dialog(ADD), "Starts time")).getText().equals("08:30")),
                "Calendar prefills start");
        check(edt(() -> ((JFormattedTextField) named(dialog(ADD), "Ends time")).getText().equals("09:00")),
                "Calendar prefills end");
        edt(() -> {
            button(dialog(ADD), "Create a batch from working hours").doClick(0);
            JComboBox<?> duration = (JComboBox<?>) named(dialog(ADD), "Slot duration");
            duration.setSelectedIndex(1); // 20 minutes
            return null;
        });
        ui.dialogButton(ADD, "Preview slots");
        check(edt(() -> ((JTextArea) named(dialog(ADD), "Batch preview")).getText().contains("08:50")),
                "Preview shows the full 20-minute window");
        ui.captureDialog(edt(() -> dialog(ADD)), "availability-batch.png");
        ui.dialogButton(ADD, "Save");
        await("Committed batch appears in calendar", () -> interval(ui.frame, "Rami Haddad · Available · 08:30") != null);

        ui.click("Next week");
        await("Next week shown", () -> hasLabel(ui.frame, "7 Dec 2026 – 13 Dec 2026"));
        ui.click("Previous week");
        ui.click("Wed 2 Dec");
        ui.click("Today");
        await("Latest day wins after rapid navigation", () -> interval(ui.frame, "Rami Haddad · Booked · Ahmad Hassan") != null);

        var data = new ShopData(new Database());
        Availability stale = data.availability.byBarber(1, DateRange.day(DAY), false).stream()
                .filter(slot -> slot.start().equals(DAY.atTime(10, 30))).findFirst().orElseThrow();
        data.scheduler.deleteAvailability(stale.id());
        activate(ui.frame, "Rami Haddad · Available · 10:30");
        await("Stale button is removed by the refreshed calendar", () -> interval(ui.frame, "Rami Haddad · Available · 10:30") == null);
        check(edt(() -> dialog("New appointment") == null), "Stale slot did not open a booking");

        ui.navigate(DesktopWindow.Route.AVAILABILITY);
        var precision = DAY.plusDays(3).atTime(23, 50, 13, 123456000);
        await("Precise window in Availability list", () -> ui.table("Availability windows") != null
                && selectAvailability(ui, precision));
        ui.showDialog("Edit availability", "Edit availability");
        check(edt(() -> ((JFormattedTextField) named(dialog("Edit availability"), "Starts time")).getText().equals("23:50:13.123456")),
                "Editor displays exact microseconds");
        ui.dialogButton("Edit availability", "Save");
        await("Unmodified exact time saved", () -> dialog("Edit availability") == null);
        check(data.availability.byBarber(1, DateRange.day(precision.toLocalDate()), false).stream()
                .anyMatch(row -> row.start().equals(precision) && row.end().equals(precision.plusMinutes(30))),
                "Cross-midnight microseconds survive save");

        ui.navigate(DesktopWindow.Route.APPOINTMENTS);
        await("Calendar restored on return", () -> interval(ui.frame, "Rami Haddad · Booked · Ahmad Hassan") != null);
        var barber = data.catalog.createBarber("Calendar", "New", "555041001");
        ui.click("Refresh");
        await("New barber gets a column", () -> hasLabel(ui.frame, "Calendar New"));
        var renamed = data.catalog.updateBarber(barber.id(), "Calendar", "Renamed", barber.phoneNumber());
        reject("barber changed", () -> data.catalog.deleteBarber(barber));
        ui.click("Refresh");
        await("Renamed barber updates the column", () -> hasLabel(ui.frame, "Calendar Renamed"));
        edt(() -> { ((JTextField) named(ui.frame, "Search barbers")).setText("renamed"); return null; });
        check(edt(() -> !hasLabel(ui.frame, "Rami Haddad")), "Barber search filters columns");
        data.catalog.deleteBarber(renamed);
        ui.click("Refresh");
        await("Deleted barber leaves the filtered empty state", () -> hasLabel(ui.frame, "No barbers match your search."));
        edt(() -> { ((JTextField) named(ui.frame, "Search barbers")).setText(""); return null; });
        for (int i = 0; i < 15; i++) data.catalog.createBarber("Calendar", "Extra " + i, "555042" + (100 + i));
        ui.click("Refresh");
        await("Large barber list has horizontal and vertical scrolling", () -> {
            var grid = components(ui.frame).filter(c -> c instanceof JScrollPane sp
                    && "Appointment calendar".equals(sp.getName())).map(JScrollPane.class::cast).findFirst().orElse(null);
            return grid != null && grid.getHorizontalScrollBar().isVisible()
                    && grid.getVerticalScrollBar().isVisible() && hasLabel(ui.frame, "Calendar Extra 14");
        });
        ui.click("List");
        ui.rows("Appointments table", 8);

        try (var connection = DriverManager.getConnection(System.getenv("KA_DB_URL"), System.getenv("KA_DB_USER"),
                System.getenv("KA_DB_PASSWORD")); var statement = connection.createStatement()) {
            statement.execute("TRUNCATE review, appointment, availability, barber_service, service, barber, customer");
        }
        ui.click("Calendar");
        await("Zero barbers message", () -> hasLabel(ui.frame, "No barbers yet. Add a barber on the Barbers screen."));
    }

    private static boolean selectAvailability(DesktopIntegration ui, LocalDateTime time) {
        var table = ui.table("Availability windows");
        for (int row = 0; row < table.getRowCount(); row++) {
            if (time.equals(table.getValueAt(row, 1))) {
                table.setRowSelectionInterval(row, row);
                return true;
            }
        }
        return false;
    }

    private static void choose(String title, String field, String prefix) throws Exception {
        await("Choice " + prefix, () -> {
            var combo = (JComboBox<?>) named(dialog(title), field);
            for (int i = 0; i < combo.getItemCount(); i++) {
                if (combo.getItemAt(i).toString().startsWith(prefix)) {
                    combo.setSelectedIndex(i);
                    return true;
                }
            }
            return false;
        });
    }

    static void setDateTime(Container form, String field, LocalDateTime value) throws java.text.ParseException {
        var date = (JFormattedTextField) named(form, field + " date");
        var time = (JFormattedTextField) named(form, field + " time");
        date.setText(value.toLocalDate().toString());
        date.commitEdit();
        time.setText(value.toLocalTime().toString());
        time.commitEdit();
    }

    private static Stream<Component> components(Container parent) {
        return Arrays.stream(parent.getComponents()).filter(Component::isShowing)
                .flatMap(child -> child instanceof Container group
                        ? Stream.concat(Stream.of(child), components(group)) : Stream.of(child));
    }

    private static AbstractButton interval(Container parent, String prefix) {
        return components(parent).filter(c -> c instanceof AbstractButton && c.getName() != null && c.getName().startsWith(prefix))
                .map(AbstractButton.class::cast).findFirst().orElse(null);
    }

    private static void activate(Container parent, String prefix) throws Exception {
        await("Calendar interval " + prefix, () -> interval(parent, prefix) != null);
        edt(() -> { interval(parent, prefix).doClick(0); return null; });
    }

    private static void reject(String text, Runnable operation) {
        try {
            operation.run();
            throw new AssertionError("Expected " + text);
        } catch (BusinessException expected) {
            check(expected.getMessage().contains(text), expected.getMessage());
        }
    }
}
