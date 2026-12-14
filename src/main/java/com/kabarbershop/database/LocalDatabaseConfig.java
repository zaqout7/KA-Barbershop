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

/** Stores connection preferences next to the installed application. */
public final class LocalDatabaseConfig {
    public static final String FILE_NAME = "database.properties";
    public static final Profile DEFAULTS = new Profile(
            "jdbc:postgresql://127.0.0.1:5432/ka_barbershop", "postgres", false, false, "");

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

    public LocalDatabaseConfig(Path file) {
        this.file = file.toAbsolutePath();
    }

    public static LocalDatabaseConfig besideApplication() {
        try {
            Path source = Path.of(BarbershopApp.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path directory = Files.isDirectory(source) ? source : source.getParent();
            return new LocalDatabaseConfig(directory.resolve(FILE_NAME));
        } catch (URISyntaxException error) {
            throw DatabaseException.configuration("Could not locate the application for local database settings.");
        }
    }

    public Profile load() {
        var properties = new Properties();
        try (var input = Files.newInputStream(file)) {
            properties.load(input);
            boolean remember = flag(properties, "rememberConnection", true);
            boolean auto = flag(properties, "autoConnect", false);
            var settings = new DatabaseSettings(properties.getProperty("url", DEFAULTS.url()),
                    properties.getProperty("username", DEFAULTS.username()), "");
            return new Profile(settings.url(), settings.username(), remember, remember && auto,
                    remember ? properties.getProperty("password.dpapi", "") : "");
        } catch (NoSuchFileException missing) {
            return DEFAULTS;
        } catch (IOException | IllegalArgumentException | SecurityException error) {
            throw DatabaseException.configuration("Could not read database.properties. Check the file or enter settings again.");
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
            if (!remember) {
                Files.deleteIfExists(file);
                return "";
            }
            var properties = new Properties();
            properties.setProperty("url", settings.url());
            properties.setProperty("username", settings.username());
            properties.setProperty("rememberConnection", "true");
            properties.setProperty("autoConnect", Boolean.toString(autoConnect));
            String notice = "";
            if (!settings.password().isEmpty()) {
                if (WindowsDpapi.isWindows()) {
                    properties.setProperty("password.dpapi", WindowsDpapi.protect(settings.password()));
                } else {
                    notice = "Settings saved. Password stays in this session.";
                }
            }
            write(properties);
            return notice;
        } catch (IOException | SecurityException error) {
            throw DatabaseException.configuration("Could not update database.properties. Check that the application folder is writable.");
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
