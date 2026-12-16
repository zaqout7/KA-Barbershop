package com.kabarbershop.desktop;

import com.kabarbershop.model.AppointmentStatus;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

public final class DesktopIntegration {
    private record View(DesktopWindow.Route route, String table, int rows, String details, int detailRows) {}

    private static final View[] VIEWS = {
        new View(DesktopWindow.Route.OVERVIEW, "Daily schedule", 7, "Recent appointments", 8),
        new View(DesktopWindow.Route.APPOINTMENTS, "Appointments table", 8, null, 0),
        new View(DesktopWindow.Route.CUSTOMERS, "Customer records", 5, "Customer appointment history", 2),
        new View(DesktopWindow.Route.BARBERS, "Barber records", 5, "Assigned services", 2),
        new View(DesktopWindow.Route.SERVICES, "Service catalog", 5, "Barber-specific pricing", 2),
        new View(DesktopWindow.Route.AVAILABILITY, "Availability windows", 7, null, 0),
        new View(DesktopWindow.Route.REPORTS, "Revenue breakdown", 5, "Appointment counts by status", 4),
        new View(DesktopWindow.Route.REVIEWS, "Reviews table", 5, "Average barber ratings", 5)
    };

    final DesktopWindow frame;
    final Path screenshots;
    private final Robot robot;
    private boolean qa;

    DesktopIntegration(DesktopWindow frame, Path screenshots) throws Exception {
        this.frame = frame;
        this.screenshots = screenshots;
        robot = new Robot();
        robot.setAutoDelay(30);
    }

    public static void main(String[] args) throws Exception {
        Path output = Files.createDirectories(Path.of(args[0]));
        SwingUtilities.invokeLater(() -> DesktopWindow.open(java.time.Clock.fixed(
                java.time.Instant.parse("2026-12-10T10:00:00Z"), Format.SHOP_ZONE)));
        await("Main desktop window", () -> frame() != null);
        DesktopWindow frame = edt(DesktopIntegration::frame);
        try {
            DesktopIntegration test = new DesktopIntegration(frame, output);
            test.qa = args.length > 4 && args[4].equals("--qa");
            test.readWorkflows();
            if (test.qa) {
                new QualityDesktop(test).regressions();
            }
            test.captureScreens();
            test.settings();
            test.responsiveness();
            test.reconnect(args[1], args[2], args[3]);
            if (args.length > 4 && (args[4].equals("--business") || test.qa)) {
                new BusinessWorkflows(test).run();
                if (test.qa) {
                    QualityDesktop.emptyDatabase(output);
                    QualityDesktop.connectionRace(output);
                }
            }
            System.out.println("PASS eight live Swing views, " + (test.qa ? 32 : 16)
                    + " screen captures, compact window, settings, and recovery.");
        } finally {
            edt(() -> {
                for (Window window : Window.getWindows()) {
                    window.dispose();
                }
                return null;
            });
        }
    }

    static DesktopWindow frame() {
        return Arrays.stream(Window.getWindows()).filter(Window::isShowing)
                .filter(DesktopWindow.class::isInstance).map(DesktopWindow.class::cast).findFirst().orElse(null);
    }

    private void readWorkflows() throws Exception {
        LocalDate today = edt(() -> frame.shopNow().toLocalDate());
        int expectedToday = today.equals(LocalDate.of(2026, 12, 1)) ? 7
                : today.equals(LocalDate.of(2026, 12, 2)) ? 1 : 0;
        rows("Daily schedule", expectedToday);
        check(edt(() -> text("Schedule date").getText().equals(today.toString())),
                "Overview defaults to today in Asia/Hebron");
        set("Schedule date", "2026-12-01");
        click("Show date");
        rows("Daily schedule", 7);
        rows("Daily barber workload", 5);
        rows("Recent appointments", 8);
        await("Completed overview totals", () -> hasLabel(frame, "ILS 113.00") && hasLabel(frame, "ILS 49.20"));

        keyboard(KeyEvent.VK_ALT, KeyEvent.VK_2);
        selectAppointmentList();
        rows("Appointments table", 8);
        edt(() -> {
            table("Appointments table").getRowSorter().toggleSortOrder(6);
            return null;
        });
        await("Appointment price sorts numerically", () -> new BigDecimal("10.00")
                .equals(table("Appointments table").getValueAt(0, 6)));
        set("Search appointments", "Omar");
        rows("Appointments table", 2);
        choose("Appointment status", "Completed");
        rows("Appointments table", 1);
        set("From date", "2026-12-02");
        set("Through date", "2026-12-02");
        click("Apply dates");
        rows("Appointments table", 0);
        check(edt(() -> hasLabel(frame, "No appointments match the current filters.")), "Empty-state label");
        choose("Appointment status", "All statuses");
        set("Search appointments", "");
        rows("Appointments table", 1);
        click("All time");
        rows("Appointments table", 8);
        edt(() -> {
            table("Appointments table").getRowSorter().setSortKeys(java.util.List.of());
            return null;
        });
        selectFirst("Appointments table");
        showDialog("View details", "Appointment #8");
        dialogButton("Appointment #8", "Close");

        navigate(DesktopWindow.Route.CUSTOMERS);
        rows("Customer records", 5);
        rows("Customer appointment history", 2);
        set("Search customers", "Omar");
        rows("Customer records", 1);
        await("Selected customer history reloads", () -> table("Customer appointment history").getRowCount() == 2
                && table("Customer appointment history").getValueAt(1, 3) == AppointmentStatus.UPCOMING);
        set("Search customers", "");
        rows("Customer records", 5);
        selectFirst("Customer records");

        navigate(DesktopWindow.Route.BARBERS);
        rows("Barber records", 5);
        rows("Assigned services", 2);
        await("Barber commission", () -> hasLabel(frame, "ILS 8.00"));

        navigate(DesktopWindow.Route.SERVICES);
        rows("Service catalog", 5);
        rows("Barber-specific pricing", 2);

        navigate(DesktopWindow.Route.AVAILABILITY);
        rows("Availability windows", 7);
        choose("Availability barber", "Rami Haddad");
        rows("Availability windows", 3);
        set("From date", "2026-12-01");
        set("Through date", "2026-12-01");
        click("Apply dates");
        rows("Availability windows", 2);
        choose("Availability barber", "All barbers");
        rows("Availability windows", 6);
        click("All time");
        rows("Availability windows", 7);

        navigate(DesktopWindow.Route.REPORTS);
        rows("Revenue breakdown", 5);
        await("All-time financials", () -> hasLabel(frame, "ILS 113.00")
                && hasLabel(frame, "ILS 49.20") && hasLabel(frame, "ILS 63.80"));
        choose("Revenue grouping", "By service");
        rows("Revenue breakdown", 4);
        choose("Revenue grouping", "By barber and service");
        rows("Revenue breakdown", 5);
        choose("Revenue grouping", "By barber");
        set("From date", "2026-12-02");
        set("Through date", "2026-12-02");
        click("Apply dates");
        rows("Revenue breakdown", 0);
        await("Zero realized revenue on not-attended date", () -> hasLabel(frame, "ILS 0.00"));
        click("All time");
        rows("Revenue breakdown", 5);

        navigate(DesktopWindow.Route.REVIEWS);
        rows("Reviews table", 5);
        rows("Average barber ratings", 5);
        selectFirst("Reviews table");
        showDialog("View review", "Review #5");
        dialogButton("Review #5", "Close");
        System.out.println("PASS live reads, keyboard navigation, search, numeric sorting, statuses, date filters, and details.");
    }

    private void captureScreens() throws Exception {
        int[][] sizes = qa ? new int[][]{{980, 620}, {1280, 720}, {1600, 900}, {1920, 1080}}
                : new int[][]{{1280, 720}, {1600, 900}};
        for (int[] size : sizes) {
            setWindowSize(size[0], size[1]);
            for (View view : VIEWS) {
                navigate(view.route);
                if (view.route == DesktopWindow.Route.APPOINTMENTS) selectAppointmentList();
                rows(view.table, view.rows);
                if (view.details != null) {
                    rows(view.details, view.detailRows);
                }
                if (size[0] == 980 && view.route == DesktopWindow.Route.OVERVIEW) {
                    check(edt(() -> visible(frame, JLabel.class)
                            .filter(label -> label.getLabelFor() instanceof JLabel)
                            .allMatch(label -> label.getFontMetrics(label.getFont()).stringWidth(label.getText())
                                    <= label.getWidth())), "Daily Overview labels fit at 980 pixels");
                }
                String name = String.format(Locale.ENGLISH, "%02d-%s-%dx%d.png", view.route.ordinal() + 1,
                        view.route.name().toLowerCase(Locale.ENGLISH), size[0], size[1]);
                capture(frame, name, size[0], size[1]);
            }
            System.out.println("Captured eight live Swing views at " + size[0] + "×" + size[1] + ".");
        }

        setWindowSize(980, 620);
        for (View view : VIEWS) {
            navigate(view.route);
            if (view.route == DesktopWindow.Route.APPOINTMENTS) selectAppointmentList();
            rows(view.table, view.rows);
            if (view.details != null) {
                rows(view.details, view.detailRows);
            }
            check(edt(() -> {
                JTable table = table(view.table);
                var rect = SwingUtilities.convertRectangle(table, table.getVisibleRect(), frame);
                return rect.width > 100 && rect.height > 30 && frame.getBounds().contains(rect);
            }), "Usable table viewport at 980×620 for " + view.route.label);
        }
        appointmentList();
        rows("Appointments table", 8);
        check(edt(() -> ((javax.swing.JScrollPane) SwingUtilities.getAncestorOfClass(
                javax.swing.JScrollPane.class, table("Appointments table"))).getHorizontalScrollBar().isVisible()),
                "Wide appointment table scrolls horizontally at the compact width");
        capture(frame, "compact-appointments-980x620.png", 980, 620);
        setWindowSize(1280, 720);
    }

    private void settings() throws Exception {
        showDialog("Database settings", "Database settings");
        JDialog dialog = edt(() -> dialog("Database settings"));
        captureDialog(dialog, "connection-settings.png");
        edt(() -> {
            JTextField url = (JTextField) named(dialog, "Database URL");
            check(url.getText().equals("jdbc:postgresql://127.0.0.1:5432/ka_barbershop"), "Default JDBC URL");
            check(((JTextField) named(dialog, "Database username")).getText().equals("postgres"), "Default database user");
            url.setText("");
            return null;
        });
        dialogButton("Database settings", "Connect");
        await("Missing URL validation", () -> ((JTextArea) named(dialog, "Connection feedback")).getText()
                .contains("Enter a PostgreSQL JDBC URL"));
        edt(() -> {
            ((JTextField) named(dialog, "Database URL")).setText(System.getenv("KA_DB_URL"));
            ((JTextField) named(dialog, "Database username")).setText(System.getenv("KA_DB_USER"));
            ((JTextField) named(dialog, "Database password")).setText(System.getenv("KA_DB_PASSWORD") + "-invalid");
            return null;
        });
        dialogButton("Database settings", "Connect");
        await("Invalid login feedback", () -> ((JTextArea) named(dialog, "Connection feedback")).getText()
                .contains("rejected the login"));
        edt(() -> {
            ((JTextField) named(dialog, "Database password")).setText(System.getenv("KA_DB_PASSWORD"));
            return null;
        });
        dialogButton("Database settings", "Connect");
        await("Settings accepted and closed", () -> dialog("Database settings") == null);
        rows("Recent appointments", 8);
        appointmentList();
        rows("Appointments table", 8);
        click("Refresh");
        rows("Appointments table", 8);
        System.out.println("PASS connection dialog, invalid configuration and credentials, and session connection.");
    }

    private void responsiveness() throws Exception {
        try (var connection = DriverManager.getConnection(System.getenv("KA_DB_URL"),
                System.getenv("KA_DB_USER"), System.getenv("KA_DB_PASSWORD"))) {
            connection.setAutoCommit(false);
            try (var lock = connection.prepareStatement("LOCK TABLE appointment IN ACCESS EXCLUSIVE MODE")) {
                lock.execute();
            }
            click("Refresh");
            await("Appointments is waiting on the database", () -> hasLabel(frame, "Loading"));
            navigate(DesktopWindow.Route.SERVICES);
            rows("Service catalog", 5);
            connection.rollback();
        }
        check(edt(() -> table("Service catalog").isShowing()), "Services stays active after a superseded query");
        System.out.println("PASS navigation remains responsive while a database query is blocked.");
    }

    private void reconnect(String data, String log, String options) throws Exception {
        postgres("pg_ctl", "-D", data, "-w", "-m", "fast", "stop");
        try {
            navigate(DesktopWindow.Route.REPORTS);
            await("Disconnected state", () -> hasLabel(frame, "Database disconnected")
                    && visible(frame, JTable.class).findAny().isEmpty());
        } finally {
            postgres("pg_ctl", "-D", data, "-w", "-l", log, "-o", options, "start");
        }
        click("Retry");
        rows("Recent appointments", 8);
        navigate(DesktopWindow.Route.REPORTS);
        rows("Revenue breakdown", 5);
        await("Revenue visible after reconnection", () -> hasLabel(frame, "ILS 63.80"));
        System.out.println("PASS server outage clears live figures and retry reloads them after restart.");
    }

    void appointmentList() throws Exception {
        navigate(DesktopWindow.Route.APPOINTMENTS);
        selectAppointmentList();
    }

    void selectAppointmentList() throws Exception {
        await("Appointment view controls are available", () -> visible(frame, AbstractButton.class)
                .anyMatch(button -> "List".equals(button.getText())));
        click("List");
    }

    void navigate(DesktopWindow.Route view) throws Exception {
        edt(() -> {
            ((AbstractButton) named(frame, "Navigate " + view.label)).doClick(0);
            return null;
        });
    }

    void selectFirst(String name) throws Exception {
        edt(() -> {
            table(name).setRowSelectionInterval(0, 0);
            return null;
        });
    }

    void choose(String name, String label) throws Exception {
        edt(() -> {
            JComboBox<?> menu = (JComboBox<?>) named(frame, name);
            for (int index = 0; index < menu.getItemCount(); index++) {
                if (menu.getItemAt(index).toString().equals(label)) {
                    menu.setSelectedIndex(index);
                    return null;
                }
            }
            throw new AssertionError("Missing option " + label);
        });
    }

    private JTextField text(String name) {
        return (JTextField) named(frame, name);
    }

    void set(String field, String value) throws Exception {
        edt(() -> {
            text(field).setText(value);
            return null;
        });
    }

    void rows(String name, int count) throws Exception {
        await(name + " has " + count + " rows", () -> {
            JTable table = table(name);
            return table != null && table.getRowCount() == count;
        });
    }

    JTable table(String name) {
        return visible(frame, JTable.class).filter(table -> name.equals(table.getName())).findFirst().orElse(null);
    }

    void click(String label) throws Exception {
        edt(() -> {
            button(frame, label).doClick(0);
            return null;
        });
    }

    private void keyboard(int modifier, int key) {
        robot.keyPress(modifier);
        robot.keyPress(key);
        robot.keyRelease(key);
        robot.keyRelease(modifier);
        robot.waitForIdle();
    }

    void showDialog(String openButton, String title) throws Exception {
        await(openButton + " is available", () -> visible(frame, AbstractButton.class)
                .anyMatch(button -> openButton.equals(button.getText()) && button.isEnabled()));
        SwingUtilities.invokeLater(() -> button(frame, openButton).doClick(0));
        await(title + " dialog opens", () -> dialog(title) != null);
    }

    void dialogButton(String title, String button) throws Exception {
        await(button + " is enabled in " + title, () -> dialog(title) != null && button(dialog(title), button).isEnabled());
        edt(() -> {
            button(dialog(title), button).doClick(0);
            return null;
        });
    }

    static JDialog dialog(String title) {
        return Arrays.stream(Window.getWindows()).filter(Window::isShowing).filter(JDialog.class::isInstance)
                .map(JDialog.class::cast).filter(dialog -> title.equals(dialog.getTitle())).findFirst().orElse(null);
    }

    private void setWindowSize(int width, int height) throws Exception {
        edt(() -> {
            frame.setBounds(0, 0, width, height);
            frame.validate();
            return null;
        });
    }

    void captureDialog(JDialog dialog, String name) throws Exception {
        capture(dialog, name, -1, -1);
        if (!qa) {
            return;
        }
        for (int[] size : new int[][]{{980, 620}, {1280, 720}, {1600, 900}, {1920, 1080}}) {
            setWindowSize(size[0], size[1]);
            edt(() -> { dialog.setLocationRelativeTo(frame); return null; });
            capture(frame, name.replace(".png", "-" + size[0] + "x" + size[1] + ".png"), size[0], size[1]);
        }
        setWindowSize(1280, 720);
        edt(() -> { dialog.setLocationRelativeTo(frame); return null; });
    }

    void capture(Window window, String file, int width, int height) throws Exception {
        robot.waitForIdle();
        Rectangle bounds = edt(window::getBounds);
        if (width > 0) {
            check(bounds.width == width && bounds.height == height, "Requested capture size for " + file);
        }
        var screen = new Rectangle(GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds());
        check(screen.contains(bounds), "Capture fits the Xvfb screen");
        check(ImageIO.write(robot.createScreenCapture(bounds), "png", screenshots.resolve(file).toFile()), "Write PNG");
    }

    private static void postgres(String... command) throws Exception {
        var process = new ProcessBuilder(command).inheritIO().start();
        boolean completed = process.waitFor(30, TimeUnit.SECONDS);
        if (!completed) {
            process.destroyForcibly();
        }
        check(completed && process.exitValue() == 0, "PostgreSQL control command");
    }

    static Component named(Container root, String name) {
        return visible(root, Component.class).filter(component -> name.equals(component.getName())).findFirst()
                .orElseThrow(() -> new AssertionError("No visible component named " + name));
    }

    static AbstractButton button(Container root, String text) {
        return visible(root, AbstractButton.class).filter(button -> text.equals(button.getText())).findFirst()
                .orElseThrow(() -> new AssertionError("No visible button named " + text));
    }

    static boolean hasLabel(Container root, String text) {
        return visible(root, JLabel.class).anyMatch(label -> text.equals(label.getText()));
    }

    private static <T extends Component> Stream<T> visible(Component root, Class<T> type) {
        return descendants(root).filter(Component::isShowing).filter(type::isInstance).map(type::cast);
    }

    private static Stream<Component> descendants(Component root) {
        return root instanceof Container container
                ? Stream.concat(Stream.of(root), Arrays.stream(container.getComponents()).flatMap(DesktopIntegration::descendants))
                : Stream.of(root);
    }

    static void await(String action, Callable<Boolean> condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        do {
            if (edt(condition)) {
                return;
            }
            Thread.sleep(50);
        } while (System.nanoTime() < deadline);
        throw new AssertionError("Timed out: " + action);
    }

    static <T> T edt(Callable<T> work) throws Exception {
        var task = new FutureTask<>(work);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
