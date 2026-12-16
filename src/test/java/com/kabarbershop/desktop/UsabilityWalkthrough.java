package com.kabarbershop.desktop;

import static com.kabarbershop.desktop.DesktopIntegration.*;

import com.kabarbershop.database.Database;
import com.kabarbershop.model.DateRange;
import java.awt.Component;
import java.awt.Container;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.ComboPopup;

/** Measures actual mouse clicks and characters entered during the same workflows on each release. */
public final class UsabilityWalkthrough {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);
    private static final String BOOK = "New appointment";
    private final DesktopIntegration ui;
    private final Robot robot = new Robot();
    private final ShopData data = new ShopData(new Database());
    private final boolean before;
    private int clicks;
    private int fields;
    private int characters;

    private UsabilityWalkthrough(DesktopIntegration ui, boolean before) throws Exception {
        this.ui = ui;
        this.before = before;
        robot.setAutoDelay(24);
    }

    public static void main(String[] args) throws Exception {
        var screenshots = Files.createDirectories(Path.of(args[0]));
        SwingUtilities.invokeLater(() -> DesktopWindow.open(Clock.fixed(Instant.parse("2026-12-01T06:30:00Z"), Format.SHOP_ZONE)));
        await("Usability app connected", () -> frame() != null && hasLabel(frame(), "Connected to PostgreSQL"));
        var test = new UsabilityWalkthrough(new DesktopIntegration(edt(DesktopIntegration::frame), screenshots),
                "1".equals(System.getenv("KA_USABILITY_BASELINE")));
        try {
            test.run();
        } finally {
            edt(() -> { for (Window window : Window.getWindows()) window.dispose(); return null; });
        }
    }

    private void run() throws Exception {
        addCustomer();
        date();
        time();
        search();
        quickBooking();
        workingHours(false);
        workingHours(true);
        reschedule();
        if (!before) edgeCases();
        System.out.println("PASS real mouse and keyboard receptionist walkthrough");
    }

    private void addCustomer() throws Exception {
        ui.navigate(DesktopWindow.Route.CUSTOMERS);
        ui.rows("Customer records", 5);
        reset();
        open("Add customer", "Add customer");
        type(dialog("Add customer"), "First name", "Audit");
        type(dialog("Add customer"), "Last name", "Visitor");
        type(dialog("Add customer"), "Phone number", "555061011");
        hit(dialog("Add customer"), "Save");
        await("New customer saved", () -> dialog("Add customer") == null);
        check(data.customers.search("555061011").size() == 1, "Actual customer persisted");
        metric("Add customer");
    }

    private void date() throws Exception {
        ui.navigate(DesktopWindow.Route.OVERVIEW);
        ui.rows("Recent appointments", 8);
        reset();
        if (before) {
            type(ui.frame, "Schedule date", "2026-12-02");
            hit(ui.frame, "Show date");
        } else {
            hitNamed(ui.frame, "Open schedule date calendar");
            fields++;
            capture("date-picker");
            hitAnywhere("Tomorrow");
        }
        ui.rows("Daily schedule", 1);
        check(edt(() -> ((JTextField) named(ui.frame, "Schedule date")).getText().equals("2026-12-02")),
                "Picked date was applied");
        metric("Change Overview date");
        ui.click("Today");
    }

    private void time() throws Exception {
        ui.navigate(DesktopWindow.Route.AVAILABILITY);
        open("Add availability", "Add availability");
        reset();
        if (before) bumpTime("Starts time", 6);
        else {
            type(dialog("Add availability"), "Starts time", "9");
            key(KeyEvent.VK_TAB);
        }
        String startText = edt(() -> ((JTextField) named(dialog("Add availability"), "Starts time")).getText());
        String endText = edt(() -> ((JTextField) named(dialog("Add availability"), "Ends time")).getText());
        check(startText.equals("09:00"), "Time input reads 09:00, observed " + startText + " ending " + endText);
        if (!before) check(endText.equals("09:30"), "End follows start plus duration");
        metric("Change availability time");
        if (!before) {
            hitNamed(dialog("Add availability"), "Choose starts time");
            capture("time-picker");
            key(KeyEvent.VK_ESCAPE);
            for (String sample : List.of("900", "0900", "9:00", "09:00", "9 AM", "9:00 PM", "18:30")) {
                paste(dialog("Add availability"), "Starts time", sample);
                key(KeyEvent.VK_TAB);
                String expected = sample.equals("9:00 PM") ? "21:00" : sample.equals("18:30") ? "18:30" : "09:00";
                await("Time input normalized " + sample, () ->
                        ((JTextField) named(dialog("Add availability"), "Starts time")).getText().equals(expected));
            }
            hitNamed(dialog("Add availability"), "Starts time");
            chord(KeyEvent.VK_CONTROL, KeyEvent.VK_A);
            chord(KeyEvent.VK_CONTROL, KeyEvent.VK_C);
            check(Toolkit.getDefaultToolkit().getSystemClipboard().getData(java.awt.datatransfer.DataFlavor.stringFlavor)
                    .equals("18:30"), "The normalized time can be copied");
            key(KeyEvent.VK_BACK_SPACE);
            await("Backspace clears the whole selected time", () -> ((JTextField) named(dialog("Add availability"), "Starts time")).getText().isEmpty());
            paste(dialog("Add availability"), "Starts time", "18:30");
            chord(KeyEvent.VK_CONTROL, KeyEvent.VK_A);
            key(KeyEvent.VK_DELETE);
            await("Delete clears the whole selected time", () -> ((JTextField) named(dialog("Add availability"), "Starts time")).getText().isEmpty());
            paste(dialog("Add availability"), "Starts time", "26:00");
            await("Invalid time kept visible with feedback", () -> feedback("Add availability").contains("valid time"));
        }
        ui.dialogButton("Add availability", "Cancel");
    }

    private void search() throws Exception {
        ui.navigate(DesktopWindow.Route.OVERVIEW);
        open(BOOK, BOOK);
        await("Customer selector ready", () -> combo(BOOK, "Customer").isEnabled());
        reset();
        type(dialog(BOOK), "Search customer", "Ahmad");
        await("Filtered directory", () -> combo(BOOK, "Customer").getItemCount() == 2);
        if (!before) capture("customer-search");
        key(KeyEvent.VK_ENTER);
        await("Customer picked with Enter", () -> value(BOOK, "Customer").startsWith("Ahmad"));
        metric("Find existing customer");
        if (!before) {
            type(dialog(BOOK), "Search customer", "unmatched");
            await("No unrelated match", () -> combo(BOOK, "Customer").getItemCount() == 1);
            key(KeyEvent.VK_ENTER);
            check(edt(() -> dialog(BOOK) != null && !button(dialog(BOOK), "Confirm booking").isEnabled()),
                    "Unmatched Enter neither selects nor submits");
            key(KeyEvent.VK_ESCAPE);
            await("Escape closes only the dropdown", () -> dialog(BOOK) != null && !combo(BOOK, "Customer").isPopupVisible());
            type(dialog(BOOK), "Search customer", "#1");
            await("Customer ID lookup", () -> combo(BOOK, "Customer").getItemCount() == 2);
            key(KeyEvent.VK_DOWN);
            key(KeyEvent.VK_ENTER);
            await("Arrow and Enter select a matched ID", () -> value(BOOK, "Customer").startsWith("Ahmad"));
            choose(BOOK, "Service", "Classic Haircut");
            await("Two actual assigned barbers", () -> combo(BOOK, "Barber").getItemCount() == 3);
            choose(BOOK, "Barber", "Rami Haddad");
            await("Earliest compatible standard booking time", () -> combo(BOOK, "Time slot").getItemCount() > 1);
            capture("standard-booking");
            ui.dialogButton(BOOK, "New customer");
            paste(dialog(BOOK), "Phone number", "0599-111-222");
            await("Formatted duplicate phone matched", () -> hasLabel(dialog(BOOK), "Ahmad Hassan · 0599111222"));
            check(edt(() -> !button(dialog(BOOK), "Confirm booking").isEnabled()), "Known customer is offered instead of duplicate registration");
            ui.dialogButton(BOOK, "Use existing customer");
            await("Duplicate contact reused", () -> value(BOOK, "Customer").startsWith("Ahmad"));
        }
        ui.dialogButton(BOOK, "Cancel");
    }

    private void quickBooking() throws Exception {
        data.scheduler.createAvailability(1, DAY.atTime(14, 30), DAY.atTime(15, 0));
        ui.navigate(DesktopWindow.Route.APPOINTMENTS);
        String interval = "Rami Haddad · Available · 14:30";
        await("Live calendar interval", () -> namedPrefix(ui.frame, interval) != null);
        // Scroll the existing grid to the test interval. Scrolling is outside the booking interaction count.
        edt(() -> {
            Component cell = namedPrefix(ui.frame, interval);
            ((javax.swing.JComponent) cell).scrollRectToVisible(new java.awt.Rectangle(0, 0, cell.getWidth(), cell.getHeight()));
            return null;
        });
        reset();
        mouse(edt(() -> namedPrefix(ui.frame, interval)));
        await("Quick booking opens", () -> dialog(BOOK) != null && combo(BOOK, "Customer").isEnabled());
        type(dialog(BOOK), "Search customer", "Ahmad");
        await("Filtered directory", () -> combo(BOOK, "Customer").getItemCount() == 2);
        key(KeyEvent.VK_ENTER);
        choose(BOOK, "Service", "Beard Trim");
        await("Ready to confirm", () -> button(dialog(BOOK), "Confirm booking").isEnabled());
        capture("quick-booking");
        hit(dialog(BOOK), "Confirm booking");
        await("Quick booking saved", () -> dialog(BOOK) == null);
        var booked = data.reports.schedule(DateRange.day(DAY)).stream().filter(row -> row.start().equals(DAY.atTime(14, 30)))
                .findFirst().orElseThrow();
        check(booked.end().equals(DAY.atTime(15, 0)) && booked.customer().equals("Ahmad Hassan"),
                "Booking saved on the actual requested window");
        metric("Calendar booking");
    }

    private void workingHours(boolean all) throws Exception {
        ui.navigate(DesktopWindow.Route.AVAILABILITY);
        await("Availability loaded", () -> ui.table("Availability windows") != null);
        LocalDate start = DAY.plusDays(6);
        LocalDate end = start.plusDays(6);
        List<String> names = all ? List.of("Rami Haddad", "Fadi Abed", "Zaid Qasem", "Nabil Odeh", "Karim Darwish")
                : List.of("Rami Haddad");
        reset();
        if (before) {
            for (String name : names) {
                open("Add availability", "Add availability");
                choose("Add availability", "Barber", name);
                toggle("Add availability", "Create a batch from working hours");
                choose("Add availability", "Working days", "Next week");
                bumpTime("Ends time", 12);
                toggle("Add availability", "Fri");
                await("Legacy batch ready", () -> button(dialog("Add availability"), "Save").isEnabled());
                hit(dialog("Add availability"), "Save");
                await("Legacy batch saved", () -> dialog("Add availability") == null);
            }
        } else {
            open("Working hours", "Working hours");
            if (!all) {
                choose("Working hours", "Apply to", "Selected barbers");
                toggle("Working hours", "Rami Haddad");
            }
            choose("Working hours", "Period", "Custom date range");
            pickDate("First working date", start);
            pickDate("Last working date", end);
            type(dialog("Working hours"), "Opening time", "830");
            type(dialog("Working hours"), "Closing time", "10");
            key(KeyEvent.VK_TAB);
            await("Working hours live summary", () -> feedback("Working hours").contains("6 days")
                    && button(dialog("Working hours"), "Save working hours").isEnabled());
            capture(all ? "working-hours-all" : "working-hours-one");
            hit(dialog("Working hours"), "Save working hours");
            await("Working hours saved", () -> dialog("Working hours") == null);
        }
        for (var barber : data.barbers.list().stream().filter(barber -> names.contains(ShopData.barberName(barber))).toList()) {
            var saved = data.availability.byBarber(barber.id(), new DateRange(start, end.plusDays(1)), false);
            check(saved.size() == 18 && saved.stream().noneMatch(slot -> slot.start().getDayOfWeek() == java.time.DayOfWeek.FRIDAY),
                    "Six days and 18 real slots saved for " + ShopData.barberName(barber));
        }
        metric(all ? "Working hours for five barbers" : "Working hours for one barber");
        if (!all) {
            for (var slot : data.availability.byBarber(1, new DateRange(start, end.plusDays(1)), false)) {
                data.scheduler.deleteAvailability(slot);
            }
        }
    }

    private void pickDate(String field, LocalDate day) throws Exception {
        hitNamed(dialog("Working hours"), "Open " + field.toLowerCase(java.util.Locale.ROOT) + " calendar");
        mouse(edt(() -> Arrays.stream(Window.getWindows()).filter(Window::isShowing)
                .flatMap(window -> children(window)).filter(component -> ("Pick " + day).equals(component.getName()))
                .findFirst().orElseThrow()));
        fields++;
    }

    private void bumpTime(String field, int increments) throws Exception {
        var spinner = edt(() -> (javax.swing.JSpinner) SwingUtilities.getAncestorOfClass(javax.swing.JSpinner.class,
                named(dialog("Add availability"), field)));
        Component next = edt(() -> named(spinner, "Spinner.nextButton"));
        for (int i = 0; i < increments; i++) mouse(next);
        fields++;
    }

    private void reschedule() throws Exception {
        ui.appointmentList();
        ui.rows("Appointments table", 9);
        edt(() -> {
            var table = ui.table("Appointments table");
            for (int row = 0; row < table.getRowCount(); row++) {
                if (DAY.atTime(10, 0).equals(table.getValueAt(row, 0)) && "Omar Khaled".equals(table.getValueAt(row, 1))) {
                    table.setRowSelectionInterval(row, row);
                    break;
                }
            }
            return null;
        });
        reset();
        open("Reschedule", "Reschedule appointment");
        choose("Reschedule appointment", "New time slot", "02 Dec 2026");
        capture("reschedule");
        hit(dialog("Reschedule appointment"), "Confirm reschedule");
        await("Reschedule saved", () -> dialog("Reschedule appointment") == null);
        var moved = data.reports.schedule(DateRange.day(DAY.plusDays(1))).stream()
                .filter(row -> row.appointment().id() == 7).findFirst().orElseThrow();
        check(moved.appointment().price().equals(new java.math.BigDecimal("20.00")), "Reschedule retains original price");
        metric("Reschedule selected appointment");
    }

    private void edgeCases() throws Exception {
        LocalDate day = DAY.plusWeeks(5);
        var obstacle = data.scheduler.createAvailability(1, day.atTime(9, 10), day.atTime(9, 50));
        ui.navigate(DesktopWindow.Route.AVAILABILITY);
        open("Working hours", "Working hours");
        choose("Working hours", "Apply to", "Selected barbers");
        toggle("Working hours", "Rami Haddad");
        toggle("Working hours", "Fadi Abed");
        choose("Working hours", "Period", "Custom date range");
        type(dialog("Working hours"), "First working date", day.toString());
        type(dialog("Working hours"), "Last working date", day.plusDays(6).toString());
        paste(dialog("Working hours"), "Opening time", "9 AM");
        paste(dialog("Working hours"), "Closing time", "6:00 PM");
        await("Multiple selected barbers and conflicts summary", () -> feedback("Working hours")
                .contains("2 barbers · 6 days") && button(dialog("Working hours"), "Save working hours").isEnabled());
        hit(dialog("Working hours"), "Save working hours");
        await("Multi-barber change persisted", () -> dialog("Working hours") == null);
        check(data.availability.find(obstacle.id()).orElseThrow().equals(obstacle), "Partial existing interval kept exactly");
        var rows = data.availability.byBarber(1, DateRange.day(day), false);
        check(rows.stream().anyMatch(slot -> slot.end().equals(obstacle.start()))
                        && rows.stream().anyMatch(slot -> slot.start().equals(obstacle.end())),
                "Gaps on both sides of an existing interval were filled");
        ui.showDialog("Working hours", "Working hours");
        choose("Working hours", "Period", "Custom date range");
        LocalDate friday = day.with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.FRIDAY));
        type(dialog("Working hours"), "First working date", friday.toString());
        type(dialog("Working hours"), "Last working date", friday.toString());
        await("Friday is initially excluded", () -> feedback("Working hours").contains("no selected working days"));
        toggle("Working hours", "Fri");
        ui.dialogButton("Working hours", "Save working hours");
        await("Manual Friday opening saved", () -> dialog("Working hours") == null);
        check(!data.availability.byBarber(1, DateRange.day(friday), false).isEmpty(), "Explicit Friday opening is supported");

        ui.navigate(DesktopWindow.Route.BARBERS);
        open("Add barber", "Add barber");
        type(dialog("Add barber"), "First name", "New");
        type(dialog("Add barber"), "Last name", "Receptionist");
        type(dialog("Add barber"), "Phone number", "555061018");
        hit(dialog("Add barber"), "Save");
        await("New barber saved", () -> dialog("Add barber") == null);
        var barber = data.barbers.search("New Receptionist").getFirst();
        check(!data.availability.byBarber(barber.id(), DateRange.allTime(), false).isEmpty(),
                "Barber added through the actual form receives default working hours");
        ui.appointmentList();
        ui.rows("Appointments table", 9);
        ui.click("Calendar");
        await("New barber column and non-bookable hours appear automatically", () -> hasLabel(ui.frame, "New Receptionist")
                && namedPrefix(ui.frame, "New Receptionist · Assign a service") != null);
    }

    private void reset() { clicks = fields = characters = 0; }

    private void metric(String label) {
        System.out.printf("MEASURE %s | %d fields | %d clicks | %d characters%n", label, fields, clicks, characters);
    }

    private void capture(String label) throws Exception {
        var modal = edt(() -> Arrays.stream(Window.getWindows()).filter(Window::isShowing)
                .filter(javax.swing.JDialog.class::isInstance).map(javax.swing.JDialog.class::cast).findFirst().orElse(null));
        var window = modal == null ? ui.frame : modal;
        if (label.endsWith("picker") || label.endsWith("search")) {
            ui.capture(ui.frame, label + ".png", -1, -1);
        } else {
            for (int[] size : new int[][]{{980, 620}, {1280, 720}, {1600, 900}, {1920, 1080}}) {
                edt(() -> {
                    ui.frame.setBounds(0, 0, size[0], size[1]);
                    if (modal != null) modal.setLocationRelativeTo(ui.frame);
                    return null;
                });
                ui.capture(ui.frame, label + "-" + size[0] + "x" + size[1] + ".png", size[0], size[1]);
            }
            edt(() -> {
                ui.frame.setBounds(0, 0, 1280, 720);
                if (window != ui.frame) window.setLocationRelativeTo(ui.frame);
                return null;
            });
        }
    }

    private void open(String action, String title) throws Exception {
        await("Open " + title, () -> {
            try { return button(ui.frame, action).isEnabled(); } catch (AssertionError pending) { return false; }
        });
        hit(ui.frame, action);
        await(title + " dialog", () -> dialog(title) != null);
    }

    private void choose(String title, String field, String match) throws Exception {
        await("Choice " + match, () -> {
            var box = combo(title, field);
            return box.isEnabled() && option(box, match) >= 0;
        });
        var box = edt(() -> combo(title, field));
        mouse(box, edt(() -> box.getWidth() - 12), edt(() -> box.getHeight() / 2));
        await("Dropdown opens for " + field, box::isPopupVisible);
        var target = edt(() -> {
            int index = option(box, match);
            JList<?> list = ((ComboPopup) box.getUI().getAccessibleChild(box, 0)).getList();
            list.ensureIndexIsVisible(index);
            return new java.util.AbstractMap.SimpleImmutableEntry<>(list, list.getCellBounds(index, index));
        });
        mouse(target.getKey(), target.getValue().x + 10, target.getValue().y + target.getValue().height / 2);
        fields++;
        await("Selected " + match, () -> value(title, field).startsWith(match));
    }

    private static int option(JComboBox<?> box, String match) {
        for (int i = 0; i < box.getItemCount(); i++) if (box.getItemAt(i).toString().startsWith(match)) return i;
        return -1;
    }

    private static JComboBox<?> combo(String title, String name) { return (JComboBox<?>) named(dialog(title), name); }
    private static String value(String title, String field) { return java.util.Objects.toString(combo(title, field).getSelectedItem(), ""); }
    private static String feedback(String title) { return ((JTextArea) named(dialog(title), "Form feedback")).getText(); }

    private void toggle(String title, String text) throws Exception {
        hit(dialog(title), text);
        fields++;
    }

    private void hit(Container container, String text) throws Exception { mouse(edt(() -> button(container, text))); }
    private void hitNamed(Container container, String name) throws Exception { mouse(edt(() -> named(container, name))); }

    private void hitAnywhere(String text) throws Exception {
        mouse(edt(() -> Arrays.stream(Window.getWindows()).filter(Window::isShowing)
                .flatMap(window -> children(window)).filter(AbstractButton.class::isInstance).map(AbstractButton.class::cast)
                .filter(button -> text.equals(button.getText())).findFirst().orElseThrow()));
    }

    private static Component namedPrefix(Container parent, String prefix) {
        return children(parent).filter(child -> child.getName() != null && child.getName().startsWith(prefix)).findFirst().orElse(null);
    }

    private static java.util.stream.Stream<Component> children(Container parent) {
        return Arrays.stream(parent.getComponents()).filter(Component::isShowing).flatMap(child -> child instanceof Container group
                ? java.util.stream.Stream.concat(java.util.stream.Stream.of(child), children(group)) : java.util.stream.Stream.of(child));
    }

    private void mouse(Component component) throws Exception {
        mouse(component, edt(() -> component.getWidth() / 2), edt(() -> component.getHeight() / 2));
    }

    private void mouse(Component component, int x, int y) throws Exception {
        var origin = edt(component::getLocationOnScreen);
        robot.mouseMove(origin.x + x, origin.y + y);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        robot.waitForIdle();
        clicks++;
    }

    private void type(Container parent, String name, String value) throws Exception {
        hitNamed(parent, name);
        chord(KeyEvent.VK_CONTROL, KeyEvent.VK_A);
        for (char ch : value.toCharArray()) {
            if (ch == ':') chord(KeyEvent.VK_SHIFT, KeyEvent.VK_SEMICOLON);
            else if (Character.isUpperCase(ch) || ch == '#') chord(KeyEvent.VK_SHIFT,
                    ch == '#' ? KeyEvent.VK_3 : KeyEvent.getExtendedKeyCodeForChar(ch));
            else key(KeyEvent.getExtendedKeyCodeForChar(ch));
        }
        robot.waitForIdle();
        fields++;
        characters += value.length();
    }

    private void paste(Container parent, String name, String value) throws Exception {
        hitNamed(parent, name);
        chord(KeyEvent.VK_CONTROL, KeyEvent.VK_A);
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(value), null);
        chord(KeyEvent.VK_CONTROL, KeyEvent.VK_V);
        robot.waitForIdle();
    }

    private void key(int key) {
        robot.keyPress(key);
        robot.keyRelease(key);
        robot.waitForIdle();
    }

    private void chord(int hold, int next) {
        robot.keyPress(hold);
        robot.keyPress(next);
        robot.keyRelease(next);
        robot.keyRelease(hold);
        robot.waitForIdle();
    }
}
