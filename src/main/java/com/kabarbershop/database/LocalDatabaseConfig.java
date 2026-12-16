package com.kabarbershop.database;

import com.kabarbershop.BarbershopApp;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/** Stores connection preferences in the current user’s application data directory. */
public final class LocalDatabaseConfig {
    public static final String FILE_NAME = "database.properties";
    public static final Profile DEFAULTS = new Profile(
            "jdbc:postgresql://127.0.0.1:5432/ka_barbershop", "postgres", true, true, "");

    public record Profile(String url, String username, boolean remember, boolean autoConnect, String protectedPassword) {
        public DatabaseSettings forStartup() {
            if (!autoConnect) {
                throw DatabaseException.configuration("Open Database settings to connect to PostgreSQL.");
            }
            String environmentPassword = System.getenv("KA_DB_PASSWORD");
            return environmentPassword == null ? withRememberedPassword(settings("")) : settings(environmentPassword);
        }

        public DatabaseSettings settings(String enteredPassword) {
            return new DatabaseSettings(url, username, enteredPassword);
        }

        public DatabaseSettings withRememberedPassword(DatabaseSettings settings) {
            if (settings.password().isEmpty() && !protectedPassword.isEmpty()
                    && url.equals(settings.url()) && username.equals(settings.username())) {
                return new DatabaseSettings(url, username, WindowsDpapi.unprotect(protectedPassword));
            }
            return settings;
        }

        public boolean hasRememberedPassword() {
            return !protectedPassword.isEmpty();
        }
    }

    private final Path file;

    private final Path legacyDirectory;

    private LocalDatabaseConfig(Path file, Path legacyDirectory) {
        this.file = file;
        this.legacyDirectory = legacyDirectory;
    }

    public static LocalDatabaseConfig forCurrentUser() {
        boolean windows = WindowsDpapi.isWindows();
        String base = System.getenv(windows ? "LOCALAPPDATA" : "XDG_CONFIG_HOME");
        Path home = Path.of(System.getProperty("user.home"));
        Path root = base != null && !base.isBlank() && Path.of(base).isAbsolute() ? Path.of(base)
                : windows ? home.resolve("AppData/Local") : home.resolve(".config");
        try {
            Path source = Path.of(BarbershopApp.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path legacy = Files.isDirectory(source) ? source : source.getParent();
            return new LocalDatabaseConfig(root.resolve("KA-Barbershop").resolve(FILE_NAME), legacy);
        } catch (URISyntaxException error) {
            throw DatabaseException.configuration("Could not locate the application for local database settings.");
        }
    }

    public Path directory() {
        return file.getParent();
    }

    public Profile load() {
        try {
            return read(file);
        } catch (NoSuchFileException missing) {
            return migrate();
        } catch (IOException | IllegalArgumentException | SecurityException error) {
            throw readFailure();
        }
    }

    private Profile migrate() {
        // Inspect the v1.0.1 code location first. Maven also places the JAR and classes in adjacent locations.
        var candidates = new java.util.LinkedHashSet<Path>();
        candidates.add(legacyDirectory.resolve(FILE_NAME));
        if (legacyDirectory.endsWith("target/classes")) {
            candidates.add(legacyDirectory.getParent().resolve(FILE_NAME));
        } else if (legacyDirectory.endsWith("target")) {
            candidates.add(legacyDirectory.resolve("classes").resolve(FILE_NAME));
        }
        for (Path candidate : candidates) {
            try {
                Profile previous = read(candidate);
                // Keep an explicit opt-out. New installations opt in by default.
                return store(previous, true);
            } catch (NoSuchFileException missing) {
                continue;
            } catch (IOException | IllegalArgumentException | SecurityException error) {
                throw readFailure();
            }
        }
        return DEFAULTS;
    }

    private static DatabaseException readFailure() {
        return DatabaseException.configuration("Could not read or migrate database.properties. Open Database settings to reconnect.");
    }

    private Profile read(Path path) throws IOException {
        var properties = new Properties();
        try (var input = Files.newInputStream(path)) {
            properties.load(input);
            boolean remember = flag(properties, "rememberConnection", true);
            boolean auto = flag(properties, "autoConnect", true);
            var settings = new DatabaseSettings(properties.getProperty("url", DEFAULTS.url()),
                    properties.getProperty("username", DEFAULTS.username()), "");
            return new Profile(settings.url(), settings.username(), remember, remember && auto,
                    remember ? properties.getProperty("password.dpapi", "") : "");
        }
    }

    private static boolean flag(Properties props, String name, boolean fallback) {
        String value = props.getProperty(name, Boolean.toString(fallback)).strip();
        if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
            throw new IllegalArgumentException("Invalid setting");
        }
        return Boolean.parseBoolean(value);
    }

    /** Returns a notice when a successful connection's password is available only for this session. */
    public String save(DatabaseSettings settings, boolean remember, boolean autoConnect) {
        try {
            String encrypted = "";
            String notice = "";
            if (remember && !settings.password().isEmpty()) {
                if (WindowsDpapi.isWindows()) {
                    encrypted = WindowsDpapi.protect(settings.password());
                } else {
                    notice = "Settings saved. Password stays in this session.";
                }
            }
            Profile profile = remember
                    ? new Profile(settings.url(), settings.username(), true, autoConnect, encrypted)
                    : new Profile(DEFAULTS.url(), DEFAULTS.username(), false, false, "");
            store(profile, false);
            return notice;
        } catch (IOException | SecurityException error) {
            throw DatabaseException.configuration("Could not update database.properties. Check that your user configuration folder is writable.");
        }
    }

    private Profile store(Profile profile, boolean migrating) throws IOException {
        Files.createDirectories(file.getParent());
        // Several launch modes may start together. A migration must never replace a newer profile.
        synchronized (LocalDatabaseConfig.class) {
            try (var channel = java.nio.channels.FileChannel.open(file.resolveSibling("settings.lock"),
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.WRITE);
                 var lock = channel.lock()) {
                if (migrating && Files.exists(file)) return read(file);
                var properties = new Properties();
                properties.setProperty("rememberConnection", Boolean.toString(profile.remember()));
                properties.setProperty("autoConnect", Boolean.toString(profile.autoConnect()));
                if (profile.remember()) {
                    properties.setProperty("url", profile.url());
                    properties.setProperty("username", profile.username());
                    if (profile.hasRememberedPassword()) properties.setProperty("password.dpapi", profile.protectedPassword());
                }
                write(properties);
                return profile;
            }
        }
    }

    private void write(Properties properties) throws IOException {
        Path temporary = Files.createTempFile(file.getParent(), FILE_NAME + ".", ".tmp");
        try {
            try (var output = Files.newOutputStream(temporary)) {
                properties.store(output, "KA-Barbershop local database settings");
            }
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
