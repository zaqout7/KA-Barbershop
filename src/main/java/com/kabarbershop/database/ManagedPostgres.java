package com.kabarbershop.database;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Owns a PostgreSQL cluster in the current user's application data directory. */
public final class ManagedPostgres {
    private static final String ROLE = "ka_barbershop_owner";
    private static final String DATABASE = "ka_barbershop";
    private static final int PORT_ATTEMPTS = 4;

    private final Path home;
    private final Path data;
    private final Path log;
    private final Path serverLog;
    private Path bin;
    private FileChannel lockChannel;
    private FileLock lock;
    private boolean ownsServer;

    public ManagedPostgres(LocalDatabaseConfig settings) {
        home = settings.directory().resolve("managed-postgres");
        data = home.resolve("data");
        log = home.resolve("postgres.log");
        serverLog = home.resolve("postgres-server.log");
    }

    public synchronized DatabaseSettings connect() {
        try {
            if (lock == null) acquire();
            if (bin == null) {
                bin = PostgresRuntime.resolve(home);
                Path versionOutput = home.resolve("version.log");
                if (run("postgres", versionOutput, "--version") != 0
                        || !Files.readString(versionOutput).matches("(?s).*PostgreSQL\\) 17\\..*")) {
                    bin = null;
                    throw DatabaseException.configuration("The local database needs compatible PostgreSQL 17 binaries.");
                }
            }
            if (Files.notExists(data)) initialize();
            Path passwordFile = data.resolve("ka-credential");
            if (!Files.isRegularFile(passwordFile) || !Files.readString(data.resolve("PG_VERSION")).strip().equals("17")) {
                throw DatabaseException.configuration("The local database folder could not be verified. Its contents were kept.");
            }
            String stored = Files.readString(passwordFile);
            String password = WindowsDpapi.isWindows() ? WindowsDpapi.unprotect(stored) : stored;
            int port = startServer();
            DatabaseSettings settings = settings(port, DATABASE, password);
            bootstrap(port, password);
            Database.verifySettings(settings);
            return settings;
        } catch (IOException error) {
            throw DatabaseException.configuration("The local PostgreSQL setup could not complete. Retry or check the managed-postgres log.");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw DatabaseException.configuration("Local PostgreSQL startup was interrupted. Select Retry to continue.");
        } catch (SQLException error) {
            throw DatabaseException.from(error);
        }
    }

    private void acquire() throws IOException {
        if (WindowsDpapi.isWindows()) {
            Files.createDirectories(home);
        } else {
            Files.createDirectories(home, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        }
        lockChannel = FileChannel.open(home.resolve("run.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            lock = lockChannel.tryLock();
        } catch (OverlappingFileLockException busy) {
            lock = null;
        }
        if (lock == null) {
            lockChannel.close();
            throw DatabaseException.configuration("Another KA-Barbershop window is using the local database. Close it and select Retry.");
        }
        Runtime.getRuntime().addShutdownHook(new Thread(this::stop, "KA-Barbershop PostgreSQL shutdown"));
    }

    private void initialize() throws IOException, InterruptedException {
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        String password = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        String protectedPassword = WindowsDpapi.isWindows() ? WindowsDpapi.protect(password) : password;
        Path stage = Files.createTempDirectory(home, "cluster-stage-");
        Path passwordFile = stage.resolve("init-password");
        try {
            Files.writeString(passwordFile, password + "\n", StandardOpenOption.CREATE_NEW);
            Path cluster = stage.resolve("data");
            if (run("initdb", log, "-D", cluster.toString(), "-U", ROLE, "--auth=scram-sha-256",
                    "--encoding=UTF8", "--no-locale", "--pwfile=" + passwordFile) != 0) {
                throw new IOException("initdb failed");
            }
            Files.writeString(cluster.resolve("postgresql.conf"),
                    "\nlisten_addresses = '127.0.0.1'\nunix_socket_directories = ''\npassword_encryption = 'scram-sha-256'\n",
                    StandardOpenOption.APPEND);
            Files.writeString(cluster.resolve("ka-credential"), protectedPassword, StandardOpenOption.CREATE_NEW);
            Files.delete(passwordFile);
            Files.move(cluster, data);
        } finally {
            Files.deleteIfExists(passwordFile);
        }
    }

    private int startServer() throws IOException, InterruptedException {
        if (run("pg_ctl", log, "-D", data.toString(), "status") == 0) {
            ownsServer = true;
            return Integer.parseInt(Files.readAllLines(data.resolve("postmaster.pid")).get(3));
        }
        for (int attempt = 0; attempt < PORT_ATTEMPTS; attempt++) {
            int port;
            try (var socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
                port = socket.getLocalPort();
            }
            if (run("pg_ctl", log, "-D", data.toString(), "-l", serverLog.toString(),
                    "-o", "-p " + port, "-w", "-t", "15", "start") == 0) {
                ownsServer = true;
                return port;
            }
        }
        throw new IOException("PostgreSQL did not start on an available port");
    }

    private void bootstrap(int port, String password) throws SQLException, IOException {
        try (var admin = open(settings(port, "postgres", password)); var statement = admin.createStatement()) {
            try (var result = statement.executeQuery("SHOW data_directory")) {
                if (!result.next() || !Files.isSameFile(Path.of(result.getString(1)), data))
                    throw new IOException("Unexpected PostgreSQL data directory");
            }
            boolean exists;
            try (var result = statement.executeQuery("SELECT 1 FROM pg_database WHERE datname = 'ka_barbershop'")) {
                exists = result.next();
            }
            if (!exists) statement.execute("CREATE DATABASE ka_barbershop");
        }
        try (var connection = open(settings(port, DATABASE, password)); var statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            boolean initialized;
            try (var result = statement.executeQuery("SELECT to_regclass('ka_internal.bootstrap') IS NOT NULL")) {
                result.next();
                initialized = result.getBoolean(1);
            }
            if (!initialized) {
                statement.execute(sql("creatingAndAlter.sql"));
                statement.execute(sql("insertStatments.sql"));
                WorkingHoursService.initializeFresh(connection);
                statement.execute("CREATE SCHEMA ka_internal");
                statement.execute("CREATE TABLE ka_internal.bootstrap (installed_at timestamptz DEFAULT now())");
                statement.execute("INSERT INTO ka_internal.bootstrap DEFAULT VALUES");
            }
            connection.commit();
        }
    }

    private static String sql(String name) throws IOException {
        try (var resource = ManagedPostgres.class.getResourceAsStream("/academic-sql/" + name)) {
            if (resource == null) throw new IOException("Missing packaged academic SQL");
            return new String(resource.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static DatabaseSettings settings(int port, String database, String password) {
        return new DatabaseSettings("jdbc:postgresql://127.0.0.1:" + port + "/" + database
                + "?connectTimeout=3&socketTimeout=15&sslmode=disable&requireAuth=scram-sha-256", ROLE, password);
    }

    private static Connection open(DatabaseSettings settings) throws SQLException {
        return DriverManager.getConnection(settings.url(), settings.username(), settings.password());
    }

    private int run(String executable, Path output, String... arguments) throws IOException, InterruptedException {
        var command = new ArrayList<>(List.of(bin.resolve(PostgresRuntime.tool(executable)).toString()));
        command.addAll(List.of(arguments));
        var builder = new ProcessBuilder(command).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.appendTo(output.toFile()));
        builder.environment().keySet().removeIf(key -> key.startsWith("PG"));
        if (WindowsDpapi.isWindows()) {
            builder.environment().put("PATH", Path.of(System.getProperty("java.home"), "bin")
                    + ";" + builder.environment().getOrDefault("PATH", ""));
        }
        var process = builder.start();
        if (process.waitFor(50, TimeUnit.SECONDS)) return process.exitValue();
        process.destroyForcibly();
        throw new IOException(executable + " timed out");
    }

    private synchronized void stop() {
        try {
            if (ownsServer) run("pg_ctl", log, "-D", data.toString(), "-m", "fast", "-w", "-t", "10", "stop");
        } catch (IOException ignored) {
            // The next launch can reattach to this same cluster.
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } finally {
            try {
                lockChannel.close();
            } catch (IOException ignored) {
                // Process exit also releases the lock.
            }
        }
    }
}
