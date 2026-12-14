package com.kabarbershop.database;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.tukaani.xz.XZInputStream;

final class PostgresRuntime {
    private PostgresRuntime() {}

    static Path resolve(Path home) throws IOException {
        String arch = System.getProperty("os.arch").toLowerCase(Locale.ROOT);
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        if (arch.equals("amd64") || arch.equals("x86_64")) {
            if (WindowsDpapi.isWindows()) {
                return unpack(home, "windows", "2456fe3f7b6a43a265b9b7220c575d2e4ef862720025d3990214e4bd02c3e1d1");
            }
            if (os.startsWith("linux")) {
                return unpack(home, "linux", "bda08128dff36b46a3c14cc98bc61d7207e2072d29733b4d69b64541703a785c");
            }
        }
        String path = System.getenv().getOrDefault("PATH", "");
        for (String directory : path.split(java.io.File.pathSeparator)) {
            Path bin = Path.of(directory);
            if (bin.isAbsolute() && Files.isExecutable(bin.resolve(tool("initdb")))
                    && Files.isExecutable(bin.resolve(tool("pg_ctl"))) && Files.isExecutable(bin.resolve(tool("postgres")))) {
                return bin;
            }
        }
        throw DatabaseException.configuration("This platform needs PostgreSQL 17 tools on PATH.");
    }

    static String tool(String name) {
        return WindowsDpapi.isWindows() ? name + ".exe" : name;
    }

    private static Path unpack(Path home, String os, String hash) throws IOException {
        Path bin = home.resolve("runtime-" + os + "-17.12.0").resolve("bin");
        if (Files.isRegularFile(bin.resolve(tool("pg_ctl")))) return bin;

        try (var archive = PostgresRuntime.class.getResourceAsStream("/postgres-" + os + "-x86_64.txz")) {
            if (archive == null) throw new IOException("Missing packaged PostgreSQL archive");
            byte[] compressed = archive.readAllBytes();
            if (!hash.equals(sha256(compressed))) throw new IOException("PostgreSQL archive checksum mismatch");
            Path staging = Files.createTempDirectory(home, "runtime-stage-");
            try (var tar = new TarArchiveInputStream(new XZInputStream(new java.io.ByteArrayInputStream(compressed)))) {
                for (var entry = tar.getNextEntry(); entry != null; entry = tar.getNextEntry()) {
                    Path output = staging.resolve(entry.getName()).normalize();
                    if (!output.startsWith(staging)) throw new IOException("Invalid PostgreSQL archive entry");
                    if (entry.isDirectory()) {
                        Files.createDirectories(output);
                    } else if (entry.isSymbolicLink()) {
                        Path target = Path.of(entry.getLinkName());
                        if (target.isAbsolute() || target.getNameCount() != 1)
                            throw new IOException("Invalid PostgreSQL library link");
                        Files.createSymbolicLink(output, target);
                    } else if (entry.isFile()) {
                        Files.createDirectories(output.getParent());
                        Files.copy(tar, output);
                        if (!WindowsDpapi.isWindows() && (entry.getMode() & 0100) != 0)
                            Files.setPosixFilePermissions(output, java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"));
                    } else {
                        throw new IOException("Unsupported PostgreSQL archive entry");
                    }
                }
            }
            Files.move(staging, bin.getParent());
            return bin;
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }
}
