package com.kabarbershop.database;

/** Connection details kept in memory for the lifetime of this application session. */
public record DatabaseSettings(String url, String username, String password) {
    public DatabaseSettings {
        if (url == null || !url.strip().startsWith("jdbc:postgresql:")
                || url.strip().equals("jdbc:postgresql:") || username == null || username.isBlank()) {
            throw DatabaseException.configuration("Enter a PostgreSQL JDBC URL and a database username.");
        }
        url = url.strip();
        username = username.strip();
        password = password == null ? "" : password;
    }

    static DatabaseSettings fromEnvironment() {
        String url = System.getenv("KA_DB_URL");
        String username = System.getenv("KA_DB_USER");
        if (url == null && username == null && System.getenv("KA_DB_PASSWORD") == null) {
            return null;
        }
        return new DatabaseSettings(url, username, System.getenv("KA_DB_PASSWORD"));
    }

    @Override
    public String toString() {
        return "DatabaseSettings[redacted]";
    }
}
