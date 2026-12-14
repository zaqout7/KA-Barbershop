package com.kabarbershop.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public final class Database {
    private final DatabaseSettings defaultSettings;
    private volatile DatabaseSettings sessionSettings;

    public Database() {
        this(null);
    }

    public Database(DatabaseSettings settings) {
        this.defaultSettings = settings;
    }

    /** Replace the session settings only after the new connection succeeds. */
    public void connectForSession(DatabaseSettings settings) {
        verifySettings(settings);
        useVerifiedSession(settings);
    }

    /** Apply settings previously verified on a background worker. */
    public void useVerifiedSession(DatabaseSettings settings) {
        sessionSettings = settings;
    }

    public void clearSessionSettings() {
        sessionSettings = null;
    }

    public void verify() {
        verifySettings(currentSettings());
    }

    private DatabaseSettings currentSettings() {
        DatabaseSettings settings = sessionSettings;
        if (settings == null) {
            settings = defaultSettings == null ? DatabaseSettings.fromEnvironment() : defaultSettings;
        }
        return settings;
    }

    public static void verifySettings(DatabaseSettings settings) {
        try (Connection connection = open(settings)) {
            try (var statement = connection.prepareStatement("""
                    SELECT to_regclass('customer') IS NOT NULL AND to_regclass('barber') IS NOT NULL
                       AND to_regclass('service') IS NOT NULL AND to_regclass('barber_service') IS NOT NULL
                       AND to_regclass('availability') IS NOT NULL AND to_regclass('appointment') IS NOT NULL
                       AND to_regclass('review') IS NOT NULL
                    """); var result = statement.executeQuery()) {
                if (!result.next() || !result.getBoolean(1)) {
                    throw DatabaseException.configuration("The expected KA-Barbershop schema is missing from this database.");
                }
            }
        } catch (SQLException error) {
            throw DatabaseException.from(error);
        }
    }

    private static Connection open(DatabaseSettings settings) throws SQLException {
        if (settings == null) {
            throw DatabaseException.configuration("Set KA_DB_URL and KA_DB_USER or supply session connection settings.");
        }
        Properties properties = new Properties();
        properties.setProperty("user", settings.username());
        properties.setProperty("password", settings.password());
        properties.setProperty("connectTimeout", "5");
        properties.setProperty("socketTimeout", "20");
        return DriverManager.getConnection(settings.url(), properties);
    }

    @FunctionalInterface
    interface Work<T> {
        T run(Connection connection) throws SQLException;
    }

    <T> T read(Work<T> work) {
        try (Connection connection = open(currentSettings())) {
            return work.run(connection);
        } catch (SQLException error) {
            throw DatabaseException.from(error);
        }
    }

    <T> T write(Work<T> work) {
        try (Connection connection = open(currentSettings())) {
            connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            connection.setAutoCommit(false);
            try {
                // A shared key serializes all application writes within this database.
                try (var lock = connection.prepareStatement("SELECT pg_advisory_xact_lock(?)")) {
                    lock.setLong(1, 0x4B41424152424552L);
                    lock.execute();
                }
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException error) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    // Closing the connection ends any unfinished transaction. Keep driver details private.
                }
                throw error;
            }
        } catch (SQLException error) {
            throw DatabaseException.from(error);
        }
    }
}
