package com.kabarbershop.database;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** Calls Windows Data Protection for the current Windows account. */
final class WindowsDpapi {
    private static final String SCRIPT = """
            $ErrorActionPreference = 'Stop'
            Add-Type -AssemblyName System.Security
            $inputBytes = [Convert]::FromBase64String([Console]::In.ReadToEnd())
            $result = [Security.Cryptography.ProtectedData]::%s(
                $inputBytes, $null, [Security.Cryptography.DataProtectionScope]::CurrentUser)
            [Console]::Write([Convert]::ToBase64String($result))
            """;

    private WindowsDpapi() {}

    static boolean isWindows() {
        return System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows");
    }

    static String protect(String password) {
        byte[] plain = password.getBytes(StandardCharsets.UTF_8);
        byte[] input = Base64.getEncoder().encode(plain);
        try {
            if (plain.length > 1024) throw failure("Protect");
            return new String(transform("Protect", input), StandardCharsets.US_ASCII);
        } finally {
            Arrays.fill(plain, (byte) 0);
            Arrays.fill(input, (byte) 0);
        }
    }

    static String unprotect(String encrypted) {
        if (encrypted.length() > 3072) throw failure("Unprotect");
        byte[] output = transform("Unprotect", encrypted.getBytes(StandardCharsets.US_ASCII));
        byte[] plain = null;
        try {
            plain = Base64.getDecoder().decode(output);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException error) {
            throw failure("Unprotect");
        } finally {
            Arrays.fill(output, (byte) 0);
            if (plain != null) Arrays.fill(plain, (byte) 0);
        }
    }

    private static byte[] transform(String operation, byte[] input) {
        String windows = System.getenv("SystemRoot");
        if (!isWindows() || windows == null || windows.isBlank()) throw failure(operation);
        Process process = null;
        try {
            String powershell = Path.of(windows, "System32", "WindowsPowerShell", "v1.0", "powershell.exe").toString();
            String command = Base64.getEncoder().encodeToString(SCRIPT.formatted(operation).getBytes(StandardCharsets.UTF_16LE));
            process = new ProcessBuilder(powershell, "-NoLogo", "-NoProfile", "-NonInteractive", "-EncodedCommand",
                    command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            // Credentials travel through process pipes, never as command-line arguments.
            try (var pipe = process.getOutputStream()) {
                pipe.write(input);
            }
            if (!process.waitFor(10, TimeUnit.SECONDS) || process.exitValue() != 0) throw failure(operation);
            try (var pipe = process.getInputStream()) {
                byte[] output = pipe.readAllBytes();
                if (output.length == 0) throw failure(operation);
                return output;
            }
        } catch (IOException | SecurityException error) {
            throw failure(operation);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw failure(operation);
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
        }
    }

    private static DatabaseException failure(String operation) {
        return DatabaseException.configuration(operation.equals("Protect")
                ? "Windows could not protect the password. Previous settings are unchanged."
                : "Windows could not open the remembered password. Enter the password again in Database settings.");
    }
}
