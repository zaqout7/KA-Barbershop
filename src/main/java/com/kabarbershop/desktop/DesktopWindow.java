package com.kabarbershop.desktop;

import com.kabarbershop.database.Database;
import com.kabarbershop.database.DatabaseException;
import com.kabarbershop.database.DatabaseSettings;
import com.kabarbershop.database.LocalDatabaseConfig;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingWorker;

public final class DesktopWindow extends JFrame {
    enum Route {
        OVERVIEW("Overview", "Schedule, workload and recent appointments", Glyph.OVERVIEW),
        APPOINTMENTS("Appointments", "Booking history and appointment details", Glyph.CALENDAR),
        CUSTOMERS("Customers", "Customer directory and appointment history", Glyph.CUSTOMERS),
        BARBERS("Barbers", "Barber directory, services and workload", Glyph.BARBER),
        SERVICES("Services", "Service catalog and barber-specific pricing", Glyph.SERVICES),
        AVAILABILITY("Availability", "Time windows and booking occupancy", Glyph.CLOCK),
        REPORTS("Financial reports", "Completed revenue, commissions and appointment activity", Glyph.REPORTS),
        REVIEWS("Reviews", "Customer feedback and barber ratings", Glyph.REVIEWS);

        final String label;
        final String description;
        final Glyph glyph;

        Route(String label, String description, Glyph glyph) {
            this.label = label;
            this.description = description;
            this.glyph = glyph;
        }
    }

    private final Database database;
    private final LocalDatabaseConfig localConfig = LocalDatabaseConfig.forCurrentUser();
    private final com.kabarbershop.database.ManagedPostgres managed = new com.kabarbershop.database.ManagedPostgres(localConfig);
    private boolean managedConnection;
    private Theme.FlatButton settingsButton;
    private final java.time.Clock clock;
    private final JLabel saved = Theme.muted("");
    final ShopData data;
    private final CardLayout cards = new CardLayout();
    private final JPanel screens = Theme.clear(cards);
    private final Map<Route, Screen> pages = new EnumMap<>(Route.class);
    private final Map<Route, Theme.FlatButton> navigation = new EnumMap<>(Route.class);
    private final JLabel title = Theme.label("", 27, Font.BOLD, Theme.CHARCOAL);
    private final JLabel description = Theme.muted("");
    private final JLabel status = Theme.label("Checking connection", 13, Font.PLAIN, Theme.ON_DARK);
    private Route route = Route.OVERVIEW;
    private boolean connected;
    private boolean checking;
    private boolean openingSettings;
    private boolean useStartupPreferences;
    private long request;
    private long connectionRequest;
    private String disconnected = "Connect to PostgreSQL to view shop records.";

    public static void open() {
        open(java.time.Clock.system(Format.SHOP_ZONE));
    }

    static void open(java.time.Clock clock) {
        open(clock, new Database(), true);
    }

    static void open(java.time.Clock clock, Database database) {
        open(clock, database, false);
    }

    private static void open(java.time.Clock clock, Database database, boolean useStartupPreferences) {
        Theme.install();
        DesktopWindow window = new DesktopWindow(database, clock);
        window.useStartupPreferences = useStartupPreferences;
        window.settingsButton.setVisible(!useStartupPreferences);
        window.setVisible(true);
        window.verify();
    }

    private DesktopWindow(Database database, java.time.Clock clock) {
        super("K&A Barbershop");
        this.database = database;
        this.clock = clock.withZone(Format.SHOP_ZONE);
        data = new ShopData(database);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(980, 620));
        setSize(1280, 760);
        setLocationRelativeTo(null);
        getContentPane().setBackground(Theme.IVORY);

        pages.put(Route.OVERVIEW, new OverviewScreen(this));
        pages.put(Route.APPOINTMENTS, new AppointmentsScreen(this));
        pages.put(Route.CUSTOMERS, new CustomersScreen(this));
        pages.put(Route.BARBERS, new BarbersScreen(this));
        pages.put(Route.SERVICES, new ServicesScreen(this));
        pages.put(Route.AVAILABILITY, new AvailabilityScreen(this));
        pages.put(Route.REPORTS, new ReportsScreen(this));
        pages.put(Route.REVIEWS, new ReviewsScreen(this));
        pages.forEach((name, screen) -> screens.add(screen, name.name()));

        add(sidebar(), BorderLayout.WEST);
        JPanel content = Theme.clear(new BorderLayout(0, 16));
        content.setBorder(Theme.inset(20, 24, 14, 24));
        content.add(header(), BorderLayout.NORTH);
        content.add(screens, BorderLayout.CENTER);
        JPanel footer = Theme.clear(new BorderLayout());
        footer.add(Theme.muted("Shop time  ·  Asia/Hebron"), BorderLayout.WEST);
        footer.add(Theme.muted("Amounts in ILS"), BorderLayout.EAST);
        saved.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        footer.add(saved, BorderLayout.CENTER);
        content.add(footer, BorderLayout.SOUTH);
        add(content, BorderLayout.CENTER);

        shortcut("F5", "refresh", this::refresh);
        shortcut("ctrl COMMA", "settings", this::openSettings);
        navigate(route);
    }

    private JPanel header() {
        JPanel header = Theme.clear(new BorderLayout(16, 0));
        JPanel headings = Theme.clear(new BorderLayout(0, 3));
        headings.add(title, BorderLayout.NORTH);
        headings.add(description, BorderLayout.CENTER);
        header.add(headings, BorderLayout.CENTER);
        JPanel actions = Theme.clear(new java.awt.FlowLayout(java.awt.FlowLayout.TRAILING, 0, 4));
        var refresh = Theme.button("Refresh", Glyph.REFRESH, false, this::refresh);
        refresh.setToolTipText("Refresh this screen (F5)");
        actions.add(refresh);
        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private JPanel sidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(Theme.CHARCOAL);
        sidebar.setPreferredSize(new Dimension(210, 0));
        sidebar.setBorder(Theme.inset(22, 13, 15, 13));

        JPanel upper = Theme.clear(new BorderLayout(0, 22));
        JLabel brand = Theme.label("K&A Barbershop", 19, Font.BOLD, Theme.WHITE);
        brand.setIcon(new GlyphIcon(Glyph.SCISSORS, Theme.ON_DARK, 22));
        brand.setIconTextGap(8);
        brand.setBorder(Theme.inset(3, 9, 2, 0));
        upper.add(brand, BorderLayout.NORTH);

        JPanel links = Theme.clear(new java.awt.GridLayout(0, 1, 0, 4));
        for (Route destination : Route.values()) {
            Theme.FlatButton item = new Theme.FlatButton(destination.label,
                    new GlyphIcon(destination.glyph, Theme.ON_DARK), Theme.CHARCOAL, Theme.ON_DARK, null) {
                @Override Color fill() {
                    return route == destination ? Theme.OLIVE : super.fill();
                }
            };
            item.setBorder(Theme.inset(10, 12, 10, 8));
            item.setFont(Theme.font(15, Font.BOLD));
            item.setName("Navigate " + destination.label);
            item.addActionListener(event -> navigate(destination));
            item.setToolTipText(destination.label + " (Alt+" + (destination.ordinal() + 1) + ")");
            shortcut("alt " + (destination.ordinal() + 1), destination.name(), () -> navigate(destination));
            navigation.put(destination, item);
            links.add(item);
        }
        upper.add(links, BorderLayout.CENTER);
        sidebar.add(upper, BorderLayout.NORTH);

        JPanel utilities = Theme.clear(new BorderLayout(0, 6));
        utilities.setBorder(Theme.inset(10, 0, 0, 0));
        status.setBorder(Theme.inset(4, 12, 4, 2));
        status.setName("Connection status");
        utilities.add(status, BorderLayout.NORTH);
        settingsButton = new Theme.FlatButton("Database settings",
                new GlyphIcon(Glyph.SETTINGS, Theme.ON_DARK), Theme.CHARCOAL, Theme.ON_DARK, new Color(0x536152));
        settingsButton.setName("Open database settings");
        settingsButton.setBorder(Theme.inset(9, 11, 9, 7));
        settingsButton.setToolTipText("Database settings (Ctrl+,)");
        settingsButton.addActionListener(event -> openSettings());
        utilities.add(settingsButton, BorderLayout.SOUTH);
        sidebar.add(utilities, BorderLayout.SOUTH);
        return sidebar;
    }

    private void shortcut(String key, String action, Runnable command) {
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), action);
        getRootPane().getActionMap().put(action, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { command.run(); }
        });
    }

    void navigate(Route destination) {
        request++;
        saved.setText("");
        route = destination;
        title.setText(route.label);
        description.setText(route.description);
        cards.show(screens, route.name());
        navigation.forEach((key, button) -> {
            button.setForeground(key == route ? Theme.WHITE : Theme.ON_DARK);
            button.getAccessibleContext().setAccessibleDescription(key == route ? "Current screen" : null);
            button.repaint();
        });
        if (isShowing()) {
            navigation.get(route).requestFocusInWindow();
        }
        showCurrent();
    }

    void refresh() {
        if (!connected && !checking) {
            verify();
        } else {
            showCurrent();
        }
    }

    private void showCurrent() {
        Screen screen = pages.get(route);
        if (checking) {
            screen.loading("Checking the PostgreSQL connection.");
        } else if (connected) {
            screen.refresh();
        } else {
            screen.unavailable("Database disconnected", disconnected, settingsButton.isVisible());
        }
    }

    private void verify() {
        if (managedConnection) {
            switchConnection(managed::connect, false, database::useVerifiedSession, message -> {});
            return;
        }
        if (!useStartupPreferences) {
            switchConnection(() -> {
                database.verify();
                return null;
            }, false, ignored -> {}, message -> {});
            return;
        }
        switchConnection(() -> {
            DatabaseSettings environment = DatabaseSettings.fromEnvironment();
            if (environment != null) {
                Database.verifySettings(environment);
                return new StartupConnection(environment, false);
            }
            var profile = localConfig.load();
            if ((profile == LocalDatabaseConfig.DEFAULTS || !profile.remember())
                    && System.getenv("KA_DB_PASSWORD") == null) {
                return new StartupConnection(managed.connect(), true);
            }
            DatabaseSettings settings = profile.forStartup();
            Database.verifySettings(settings);
            return new StartupConnection(settings, false);
        }, false, result -> {
            database.useVerifiedSession(result.settings());
            managedConnection = result.managed();
            settingsButton.setVisible(!managedConnection);
            useStartupPreferences = false;
        }, message -> {});
    }

    private record StartupConnection(DatabaseSettings settings, boolean managed) {}

    void openSettings() {
        if (openingSettings) return;
        openingSettings = true;
        dialogQuery(localConfig::load, profile -> showSettings(profile, null),
                message -> showSettings(LocalDatabaseConfig.DEFAULTS, message));
    }

    private void showSettings(LocalDatabaseConfig.Profile profile, String message) {
        try {
            new SettingsDialog(this, profile, message).setVisible(true);
        } finally {
            openingSettings = false;
        }
    }

    private record SavedConnection(DatabaseSettings settings, String notice) {}

    void saveConnection(DatabaseSettings entered, LocalDatabaseConfig.Profile profile, boolean remember,
                        boolean autoConnect, Runnable success, Consumer<String> failure) {
        switchConnection(() -> {
            DatabaseSettings settings = profile.withRememberedPassword(entered);
            Database.verifySettings(settings);
            try {
                return new SavedConnection(settings, localConfig.save(settings, remember, autoConnect));
            } catch (DatabaseException error) {
                return new SavedConnection(settings, "Connected. " + error.getMessage());
            }
        }, true, result -> {
            database.useVerifiedSession(result.settings());
            managedConnection = false;
            settingsButton.setVisible(true);
            useStartupPreferences = false;
            saved.setText(result.notice());
            success.run();
        }, failure);
    }

    void useEnvironment(Runnable success, Consumer<String> failure) {
        useStartupPreferences = false;
        managedConnection = false;
        switchConnection(() -> {
            database.clearSessionSettings();
            database.verify();
            return null;
        }, false, ignored -> success.run(), failure);
    }

    private <T> void switchConnection(Supplier<T> check, boolean keepOnFailure, Consumer<T> success, Consumer<String> failure) {
        long current = ++connectionRequest;
        request++;
        checking = true;
        saved.setText("");
        status.setText("Checking connection");
        showCurrent();
        run(check, result -> {
            if (current != connectionRequest) {
                return;
            }
            checking = false;
            connected = true;
            status.setText("Connected to PostgreSQL");
            success.accept(result);
            if (route != Route.OVERVIEW) {
                String notice = saved.getText();
                navigate(Route.OVERVIEW);
                saved.setText(notice);
            } else {
                showCurrent();
            }
        }, problem -> {
            if (current != connectionRequest) {
                return;
            }
            checking = false;
            String message = friendly(problem);
            if (!keepOnFailure || !connected) {
                disconnect(message);
            } else {
                status.setText("Connected to PostgreSQL");
                showCurrent();
            }
            failure.accept(message);
        });
    }

    <T> void load(Screen screen, Supplier<T> action, Consumer<T> result) {
        load(screen, action, result, false);
    }

    <T> void load(Screen screen, Supplier<T> action, Consumer<T> result, boolean keepControls) {
        if (pages.get(route) != screen || !connected || checking) {
            return;
        }
        long current = ++request;
        if (keepControls) screen.ready();
        else screen.loading("Reading " + route.label.toLowerCase(java.util.Locale.ENGLISH) + " from PostgreSQL.");
        run(action, value -> {
            if (current == request) {
                result.accept(value);
                screen.ready();
            }
        }, error -> {
            if (current != request) {
                return;
            }
            if (isDisconnected(error)) {
                disconnect(friendly(error));
            } else {
                screen.unavailable("Could not load this view", friendly(error), false);
            }
        });
    }

    <T> void detail(Screen screen, Supplier<T> action, Consumer<T> result, Consumer<String> failure) {
        long current = request;
        if (pages.get(route) != screen || !connected || checking) {
            return;
        }
        run(action, value -> {
            if (current == request) {
                result.accept(value);
            }
        }, error -> {
            if (current == request) {
                if (isDisconnected(error)) {
                    disconnect(friendly(error));
                } else {
                    failure.accept(friendly(error));
                }
            }
        });
    }

    private void disconnect(String message) {
        request++;
        connected = false;
        saved.setText("");
        disconnected = message;
        status.setText("Database disconnected");
        showCurrent();
    }

    <T> void dialogQuery(Supplier<T> work, Consumer<T> result, Consumer<String> failure) {
        run(work, result, error -> failure.accept(friendly(error)));
    }

    void save(Runnable work, Runnable success, Consumer<String> failure) {
        saved.setText("");
        run(() -> {
            work.run();
            return null;
        }, ignored -> {
            success.run();
            saved.setText("Changes saved");
            refresh();
        }, problem -> {
            if (isDisconnected(problem)) {
                disconnect(friendly(problem));
            }
            failure.accept(friendly(problem));
        });
    }

    java.time.LocalDateTime shopNow() {
        return java.time.LocalDateTime.now(clock);
    }

    private static boolean isDisconnected(Throwable problem) {
        return problem instanceof DatabaseException db && (db.kind() == DatabaseException.Kind.CONNECTION
                || db.kind() == DatabaseException.Kind.AUTHENTICATION);
    }

    private static String friendly(Throwable problem) {
        return problem instanceof DatabaseException || problem instanceof com.kabarbershop.database.BusinessException
                ? problem.getMessage() : "The operation could not be completed. Refresh to try again.";
    }

    private static <T> void run(Supplier<T> work, Consumer<T> success, Consumer<Throwable> failure) {
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() {
                return work.get();
            }

            @Override protected void done() {
                try {
                    success.accept(get());
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    failure.accept(error);
                } catch (ExecutionException error) {
                    failure.accept(error.getCause());
                }
            }
        }.execute();
    }

}
