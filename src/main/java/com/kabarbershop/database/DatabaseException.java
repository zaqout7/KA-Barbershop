package com.kabarbershop.database;

import java.sql.SQLException;

public final class DatabaseException extends RuntimeException {
    public enum Kind {
        CONFIGURATION, CONNECTION, AUTHENTICATION, PERMISSION, DUPLICATE, REFERENCE, INVALID_DATA, RETRY, DATABASE
    }

    private final Kind kind;
    private final String sqlState;

    private DatabaseException(Kind kind, String message, String sqlState) {
        super(message);
        this.kind = kind;
        this.sqlState = sqlState;
    }

    public Kind kind() {
        return kind;
    }

    public String sqlState() {
        return sqlState;
    }

    static DatabaseException configuration(String message) {
        return new DatabaseException(Kind.CONFIGURATION, message, null);
    }

    static DatabaseException from(SQLException error) {
        String state = error.getSQLState();
        // Driver messages may contain connection details, parameters, or customer data.
        if (state == null || !state.matches("[A-Z0-9]{5}")) {
            return new DatabaseException(Kind.DATABASE, "The database operation failed.", null);
        }
        if (state.startsWith("08") || state.startsWith("57P0")) {
            return new DatabaseException(Kind.CONNECTION,
                    "Could not reach PostgreSQL. Check the server and connection settings. "
                            + "If a save was interrupted, verify its outcome before retrying.", state);
        }
        if (state.startsWith("28")) {
            return new DatabaseException(Kind.AUTHENTICATION,
                    "PostgreSQL rejected the login. Check the username, password, and server access.", state);
        }
        if (state.startsWith("22")) {
            return new DatabaseException(Kind.INVALID_DATA, "A value is outside the database's supported format or range.", state);
        }
        return switch (state) {
            case "23505" -> new DatabaseException(Kind.DUPLICATE,
                    "A record with those details already exists or the slot is booked.", state);
            case "23503" -> new DatabaseException(Kind.REFERENCE,
                    "A related record is missing or another record still uses this item.", state);
            case "23502", "23514" -> new DatabaseException(Kind.INVALID_DATA,
                    "A value violates a database rule. Check the supplied details.", state);
            case "40001", "40P01", "55P03" -> new DatabaseException(Kind.RETRY,
                    "Another database operation conflicted with this one. Refresh the data and retry.", state);
            case "3D000" -> new DatabaseException(Kind.CONFIGURATION,
                    "The PostgreSQL database named in the connection settings does not exist.", state);
            case "42P01", "42703" -> new DatabaseException(Kind.CONFIGURATION,
                    "The expected KA-Barbershop schema is missing. Check the database configuration.", state);
            case "42501" -> new DatabaseException(Kind.PERMISSION,
                    "The database user lacks permission for this operation.", state);
            default -> new DatabaseException(Kind.DATABASE, "The database operation failed.", state);
        };
    }
}
