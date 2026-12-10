package com.kabarbershop.database;

/** Connection details kept in memory for the lifetime of this application session. */
public record DatabaseSettings(String url, String username, String password) {
    public DatabaseSettings {
        if (url == null || !url.strip().startsWith("jdbc:postgresql:")
                || url.strip().equals("jdbc:postgresql:") || username == null || username.isBlank()) {
            throw DatabaseException.configuration("Enter a PostgreSQL JDBC URL and a database username.");
        }
        url = url.strip();
        int query = url.indexOf('?');
        String endpoint = query < 0 ? url : url.substring(0, query);
        String location = endpoint.substring("jdbc:postgresql:".length());
        int slash = location.indexOf('/', 2);
        String authority = location.startsWith("//") ? location.substring(2, slash < 0 ? location.length() : slash) : "";
        if (authority.contains("@") || query >= 0 && containsCredentialOption(url.substring(query + 1))) {
            throw DatabaseException.configuration("Enter credentials in the username and password fields, or their environment variables.");
        }
        username = username.strip();
        password = password == null ? "" : password;
    }

    private static boolean containsCredentialOption(String options) {
        for (String option : options.split("&")) {
            String name = option.split("=", 2)[0];
            try {
                name = java.net.URLDecoder.decode(name, java.nio.charset.StandardCharsets.UTF_8);
            } catch (IllegalArgumentException malformed) {
                throw DatabaseException.configuration("The database URL contains an invalid option.");
            }
            if (name.equalsIgnoreCase("user") || name.equalsIgnoreCase("password")) {
                return true;
            }
        }
        return false;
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
