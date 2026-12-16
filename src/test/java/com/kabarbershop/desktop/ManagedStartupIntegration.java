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
            var shop = ui.frame.data;
            Path snapshot = Path.of(root).resolve("schedule-snapshot.txt");
            if (phase.equals("first")) {
                check(shop.customers.search("").size() == 5, "Academic seed installed once");
                var today = edt(ui.frame::shopNow).toLocalDate();
                var range = new com.kabarbershop.model.DateRange(today, today.plusDays(30));
                for (var barber : shop.barbers.list()) {
                    var generated = shop.availability.byBarber(barber.id(), range, false).stream()
                            .filter(slot -> slot.id() > 7).toList();
                    check(!generated.isEmpty() && generated.stream().noneMatch(slot ->
                            slot.start().getDayOfWeek() == java.time.DayOfWeek.FRIDAY), "Fresh barber schedule is ready and Friday is closed");
                }
                ui.showDialog("New appointment", "New appointment");
                choose("Customer", "Ahmad");
                choose("Service", "Haircut & Beard Combo");
                await("First managed launch has an eligible barber", () -> choice("Barber").startsWith("Zaid"));
                await("First managed launch has future 45-minute times", () -> options("Time slot").getItemCount() > 2);
                edt(() -> { options("Time slot").setSelectedIndex(1); return null; });
                ui.dialogButton("New appointment", "Confirm booking");
                await("First-launch booking saved", () -> dialog("New appointment") == null);
                ui.rows("Recent appointments", 8);
                var saved = shop.reports.schedule(com.kabarbershop.model.DateRange.allTime()).stream()
                        .filter(row -> row.appointment().id() > 8).findFirst().orElseThrow();
                check(java.time.Duration.between(saved.start(), saved.end()).toMinutes() >= 45
                        && saved.appointment().price().equals(new java.math.BigDecimal("35.00")), "Immediate booking persisted with the correct duration and quote");
                var removable = shop.availability.byBarber(1, range, false).stream()
                        .filter(slot -> slot.id() > 7).findFirst().orElseThrow();
                shop.scheduler.deleteAvailability(removable);
                var manual = shop.availability.byBarber(2, range, false).stream()
                        .filter(slot -> slot.id() > 7).findFirst().orElseThrow();
                shop.scheduler.updateAvailability(manual, manual.start().plusMinutes(1), manual.end());
                shop.catalog.createCustomer("Managed", "Verification", "555021031");
                Files.writeString(snapshot, shop.availability.list() + "\n" + shop.reports.schedule(
                        com.kabarbershop.model.DateRange.allTime()));
                System.out.println("Booked a 45-minute service on first launch and manually edited the managed schedule.");
            } else {
                check(!shop.customers.search("Managed Verification").isEmpty(), "Saved customer survived");
                check(shop.customers.search("").size() == 6, "Saved customer survived without reseeding");
                check(Files.readString(snapshot).equals(shop.availability.list() + "\n" + shop.reports.schedule(
                        com.kabarbershop.model.DateRange.allTime())),
                        "Restart kept every slot, including manual changes and removals, plus the booked price and commission");
            }
        } finally {
            edt(() -> { if (frame() != null) frame().dispose(); return null; });
        }
    }

    private static javax.swing.JComboBox<?> options(String field) {
        return (javax.swing.JComboBox<?>) named(dialog("New appointment"), field);
    }

    private static String choice(String field) {
        return java.util.Objects.toString(options(field).getSelectedItem(), "");
    }

    private static void choose(String field, String label) throws Exception {
        await("Managed selection " + label, () -> {
            var combo = options(field);
            for (int i = 0; i < combo.getItemCount(); i++) {
                if (combo.getItemAt(i).toString().startsWith(label)) {
                    combo.setSelectedIndex(i);
                    return true;
                }
            }
            return false;
        });
    }
}
