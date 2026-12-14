package com.kabarbershop.desktop;

import static com.kabarbershop.desktop.DesktopIntegration.*;

import com.kabarbershop.BarbershopApp;
import com.kabarbershop.database.LocalDatabaseConfig;
import java.io.File;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import javax.swing.JCheckBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/** Exercises the packaged application's normal startup and manual settings on fresh JVMs. */
public final class DatabaseStartupIntegration {
    private static final String DIALOG = "Database settings";
    private static final boolean WINDOWS = System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows");

    public static void main(String[] args) throws Exception {
        if (args.length == 2) {
            try {
                verifyWindow(args[1]);
            } finally {
                edt(() -> { if (frame() != null) frame().dispose(); return null; });
            }
        } else {
            verifyRestart(Path.of(args[0]).toAbsolutePath());
        }
    }

    private static void verifyRestart(Path builtJar) throws Exception {
        var scratch = Files.createTempDirectory("ka-db startup ");
        try {
            var installation = Files.createDirectory(scratch.resolve("Application files"));
            var working = Files.createDirectory(scratch.resolve("Other directory"));
            var jar = Files.copy(builtJar, installation.resolve("KA-Barbershop.jar"));
            var propertiesFile = scratch.resolve("user-data/KA-Barbershop").resolve(LocalDatabaseConfig.FILE_NAME);
            String url = System.getenv("KA_DB_URL");
            String user = System.getenv("KA_DB_USER");
            String password = System.getenv("KA_DB_PASSWORD");
            check(url != null && user != null && password != null && !password.isEmpty(), "Disposable database environment");
            Files.createDirectories(propertiesFile.getParent());
            Files.writeString(propertiesFile, "rememberConnection=true\nautoConnect=false\n");
            child(jar, working, "remember", url, user, password, null);
            check(Files.exists(propertiesFile) && !Files.exists(working.resolve(LocalDatabaseConfig.FILE_NAME)),
                    "The profile is stored under per-user application data");
            var properties = new Properties();
            try (var input = Files.newInputStream(propertiesFile)) { properties.load(input); }
            check("true".equals(properties.getProperty("autoConnect")), "Saved startup preference");
            check(!Files.readString(propertiesFile).contains(password), "No plaintext password on disk");
            check(WINDOWS == properties.containsKey("password.dpapi"), "DPAPI credential saved only on Windows");
            child(jar, working, "connected", url, user, password, WINDOWS ? null : password);
            Path classDirectory = Files.createDirectories(installation.resolve("target/classes"));
            copyTree(builtJar.getParent().resolve("classes"), classDirectory);
            copyTree(Path.of("src/main"), installation.resolve("src/main"));
            // Simulate a v1.0.1 saved profile at the original compiled-classes location.
            Files.move(propertiesFile, classDirectory.resolve(LocalDatabaseConfig.FILE_NAME));
            child(jar, working, "ide", url, user, password, WINDOWS ? null : password);
            check(Files.exists(propertiesFile), "Migrated legacy classes profile");
            child(jar, working, "ide", url, user, password, WINDOWS ? null : password);
            Files.copy(Path.of("pom.xml"), installation.resolve("pom.xml"));
            maven(installation, "clean");
            check(!Files.exists(classDirectory) && Files.exists(propertiesFile), "Maven clean preserved the profile");
            installation = Files.move(installation, scratch.resolve("Moved project"));
            maven(installation, "package");
            jar = installation.resolve("target/KA-Barbershop.jar");
            child(jar, working, "connected", url, user, password, WINDOWS ? null : password);
            child(jar, working, "authentication", url, user, password, password + "-invalid");
            int unusedPort;
            try (var server = new ServerSocket(0)) { unusedPort = server.getLocalPort(); }
            properties.setProperty("url", "jdbc:postgresql://127.0.0.1:" + unusedPort + "/ka_barbershop?connectTimeout=2");
            try (var output = Files.newOutputStream(propertiesFile)) { properties.store(output, null); }
            child(jar, working, "unavailable", url, user, password, password);
            properties.setProperty("autoConnect", "false");
            try (var output = Files.newOutputStream(propertiesFile)) { properties.store(output, null); }
            child(jar, working, "disabled", url, user, password, password);
            child(jar, working, "forget", url, user, password, null);
            var forgotten = new Properties();
            try (var input = Files.newInputStream(propertiesFile)) { forgotten.load(input); }
            check(forgotten.size() == 2 && forgotten.getProperty("rememberConnection").equals("false"),
                    "Forgetting removes all credentials and prevents legacy settings from returning");
            System.out.println("PASS packaged startup across fresh JVMs, preferences location, login failure, outage and forget."
                    + (WINDOWS ? " Windows DPAPI persisted and decrypted the PostgreSQL password." : " Linux used the password environment variable."));
        } finally {
            try (var files = Files.walk(scratch)) {
                for (var path : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }

    private static void copyTree(Path from, Path to) throws Exception {
        try (var files = Files.walk(from)) {
            for (Path source : files.toList()) {
                Path copy = to.resolve(from.relativize(source));
                if (Files.isDirectory(source)) Files.createDirectories(copy);
                else Files.copy(source, copy);
            }
        }
    }

    private static void maven(Path project, String goal) throws Exception {
        var command = new java.util.ArrayList<String>();
        if (WINDOWS) command.addAll(java.util.List.of("cmd.exe", "/d", "/c"));
        command.addAll(java.util.List.of(WINDOWS ? "mvn.cmd" : "mvn", "-o", "-q"));
        if (System.getenv("KA_MAVEN_REPO") != null)
            command.add("-Dmaven.repo.local=" + System.getenv("KA_MAVEN_REPO"));
        command.add(goal);
        check(new ProcessBuilder(command).directory(project.toFile()).inheritIO().start().waitFor() == 0,
                "Maven " + goal + " on the isolated project");
    }

    private static void child(Path jar, Path cwd, String mode, String url, String user, String password, String startupPassword)
            throws Exception {
        Path classes = Path.of(DatabaseStartupIntegration.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Path java = Path.of(System.getProperty("java.home"), "bin", WINDOWS ? "java.exe" : "java");
        String classpath = classes + File.pathSeparator + (mode.equals("ide")
                ? jar.getParent().resolve("target/classes") + File.pathSeparator : "") + jar;
        var builder = new ProcessBuilder(java.toString(), "-cp", classpath,
                DatabaseStartupIntegration.class.getName(), "child", mode).directory(cwd.toFile()).inheritIO();
        var env = builder.environment();
        env.put(WINDOWS ? "LOCALAPPDATA" : "XDG_CONFIG_HOME", cwd.getParent().resolve("user-data").toString());
        env.remove("KA_DB_URL");
        env.remove("KA_DB_USER");
        env.remove("KA_DB_PASSWORD");
        if (startupPassword != null) env.put("KA_DB_PASSWORD", startupPassword);
        if (mode.equals("remember") || mode.equals("forget")) {
            env.put("KA_TEST_DB_URL", url);
            env.put("KA_TEST_DB_USER", user);
            env.put("KA_TEST_DB_PASSWORD", password);
        }
        var process = builder.start();
        if (!process.waitFor(40, TimeUnit.SECONDS)) {
            process.destroyForcibly().waitFor();
            throw new AssertionError("Startup subprocess timed out: " + mode);
        }
        check(process.exitValue() == 0, "Startup subprocess: " + mode);
    }

    private static void verifyWindow(String mode) throws Exception {
        BarbershopApp.main(new String[0]);
        await("Application window", () -> frame() != null);
        check(edt(() -> dialog(DIALOG) == null), "Settings opens only on request");
        if (mode.equals("ide")) check(Files.isDirectory(Path.of(BarbershopApp.class.getProtectionDomain()
                .getCodeSource().getLocation().toURI())), "IDE restart uses compiled classes");
        var ui = new DesktopIntegration(edt(DesktopIntegration::frame), Path.of("."));
        if (mode.equals("remember") || mode.equals("forget")) {
            await("Ready for manual settings", () -> hasLabel(ui.frame, "Database disconnected"));
            javax.swing.SwingUtilities.invokeLater(() ->
                    ui.frame.getRootPane().getActionMap().get("settings").actionPerformed(
                            new java.awt.event.ActionEvent(ui.frame, java.awt.event.ActionEvent.ACTION_PERFORMED, "settings")));
            await("Manual settings opened from the shortcut", () -> dialog(DIALOG) != null);
            edt(() -> {
                var form = dialog(DIALOG);
                ((JTextField) named(form, "Database URL")).setText(System.getenv("KA_TEST_DB_URL"));
                ((JTextField) named(form, "Database username")).setText(System.getenv("KA_TEST_DB_USER"));
                ((JTextField) named(form, "Database password")).setText(System.getenv("KA_TEST_DB_PASSWORD"));
                var remember = (JCheckBox) named(form, "Remember connection");
                var autoConnect = (JCheckBox) named(form, "Automatically connect on startup");
                boolean enable = mode.equals("remember");
                if (enable) check(remember.isSelected(), "Remember enabled at initial setup");
                if (remember.isSelected() != enable) remember.doClick(0);
                if (enable && !autoConnect.isSelected()) autoConnect.doClick(0);
                else check(!autoConnect.isEnabled(), "Startup option follows Remember connection");
                return null;
            });
            ui.dialogButton(DIALOG, "Connect");
            await("Successful connection closes the form", () -> dialog(DIALOG) == null);
        }
        switch (mode) {
            case "authentication" -> expectProblem(ui, "rejected the login");
            case "unavailable" -> expectProblem(ui, "Could not reach PostgreSQL");
            case "disabled" -> expectProblem(ui, "Open Database settings");
            default -> ui.rows("Recent appointments", 8);
        }
    }

    private static void expectProblem(DesktopIntegration ui, String message) throws Exception {
        await("Disconnected with " + message, () -> hasLabel(ui.frame, "Database disconnected")
                && ((JTextArea) named(ui.frame, "Workspace feedback")).getText().contains(message));
    }
}
