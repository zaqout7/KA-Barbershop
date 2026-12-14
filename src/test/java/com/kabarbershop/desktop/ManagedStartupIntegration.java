package com.kabarbershop.desktop;

import static com.kabarbershop.desktop.DesktopIntegration.*;

import com.kabarbershop.BarbershopApp;
import java.io.File;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Comparator;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import javax.swing.JTextArea;

public final class ManagedStartupIntegration {
    private static final boolean WINDOWS = System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows");

    public static void main(String[] args) throws Exception {
        if (args.length == 2) {
            runWindow(args[0], args[1]);
            return;
        }
        Path scratch = Files.createTempDirectory("ka-managed-test ");
        try {
            Path built = Path.of(args[0]).toAbsolutePath();
            Path install = Files.createDirectory(scratch.resolve("installation"));
            Path jar = Files.copy(built, install.resolve("KA-Barbershop.jar"));
            Path user = scratch.resolve("user");
            try (var external = DriverManager.getConnection(System.getenv("KA_DB_URL"),
                    System.getenv("KA_DB_USER"), System.getenv("KA_DB_PASSWORD"))) {
                int externalPort = URI.create(System.getenv("KA_DB_URL").substring("jdbc:".length())).getPort();
                child(jar, user, "first", externalPort);
                Path cluster = user.resolve("KA-Barbershop/managed-postgres/data");
                check(Files.isRegularFile(cluster.resolve("PG_VERSION")), "Dedicated cluster initialized");
                check(Files.readString(cluster.resolve("pg_hba.conf")).lines().filter(line ->
                        !line.isBlank() && !line.stripLeading().startsWith("#"))
                        .allMatch(line -> line.contains("scram-sha-256")), "Managed database accepts SCRAM authentication");
                check(Files.readString(cluster.resolve("postgresql.conf")).contains("listen_addresses = '127.0.0.1'"),
                        "Managed listener is loopback-only");
                install = Files.move(install, scratch.resolve("moved installation"));
                child(install.resolve("KA-Barbershop.jar"), user, "second", externalPort);
                try (var statement = external.createStatement(); var rows = statement.executeQuery("SELECT count(*) FROM customer")) {
                    check(rows.next() && rows.getInt(1) == 5, "Existing PostgreSQL database was untouched");
                }
            }
            System.out.println("PASS credential-free first launch, persisted edits after relaunch and folder move, and coexistence");
        } finally {
            try (var files = Files.walk(scratch)) {
                for (Path path : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static void child(Path jar, Path user, String phase, int externalPort) throws Exception {
        Path classes = Path.of(ManagedStartupIntegration.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Path java = Path.of(System.getProperty("java.home"), "bin", WINDOWS ? "java.exe" : "java");
        var builder = new ProcessBuilder(java.toString(), "-cp", classes + File.pathSeparator + jar,
                ManagedStartupIntegration.class.getName(), phase, Integer.toString(externalPort))
                .directory(jar.getParent().toFile()).inheritIO();
        var env = builder.environment();
        env.keySet().removeIf(key -> key.startsWith("KA_DB_") || key.startsWith("PG"));
        env.put(WINDOWS ? "LOCALAPPDATA" : "XDG_CONFIG_HOME", user.toString());
        var process = builder.start();
        if (!process.waitFor(160, TimeUnit.SECONDS)) {
            process.destroyForcibly().waitFor();
            throw new AssertionError("Managed PostgreSQL application timed out");
        }
        if (process.exitValue() != 0) {
            for (String name : new String[]{"postgres.log", "postgres-server.log"}) {
                Path log = user.resolve("KA-Barbershop/managed-postgres").resolve(name);
                if (Files.exists(log)) System.err.println(Files.readString(log));
            }
            throw new AssertionError("Managed startup failed in " + phase);
        }
    }

    private static void runWindow(String phase, String port) throws Exception {
        BarbershopApp.main(new String[0]);
        try {
            await("Main window appears", () -> frame() != null);
            var ui = new DesktopIntegration(edt(DesktopIntegration::frame), Path.of("."));
            long limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(120);
            while (System.nanoTime() < limit && !edt(() -> hasLabel(ui.frame, "Connected to PostgreSQL"))) {
                String failure = edt(() -> hasLabel(ui.frame, "Database disconnected")
                        ? ((JTextArea) named(ui.frame, "Workspace feedback")).getText() : "");
                check(failure.isBlank(), failure);
                Thread.sleep(100);
            }
            ui.rows("Recent appointments", 8);
            check(edt(() -> dialog("Database settings") == null), "No credential dialog");
            String root = System.getenv(WINDOWS ? "LOCALAPPDATA" : "XDG_CONFIG_HOME");
            Path data = Path.of(root).resolve("KA-Barbershop/managed-postgres/data");
            check(!Files.readAllLines(data.resolve("postmaster.pid")).get(3).equals(port), "Independent managed port");
            if (phase.equals("first")) {
                check(ui.frame.data.customers.search("").size() == 5, "Academic seed installed once");
                ui.frame.data.catalog.createCustomer("Managed", "Verification", "555021031");
                System.out.println("Saved a customer to the managed cluster");
            } else {
                check(!ui.frame.data.customers.search("Managed Verification").isEmpty(), "Saved customer survived");
                check(ui.frame.data.customers.search("").size() == 6, "Saved customer survived without reseeding");
            }
        } finally {
            edt(() -> { if (frame() != null) frame().dispose(); return null; });
        }
    }
}
