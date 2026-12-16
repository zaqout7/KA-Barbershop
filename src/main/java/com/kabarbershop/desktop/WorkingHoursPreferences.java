package com.kabarbershop.desktop;

import com.kabarbershop.database.LocalDatabaseConfig;
import com.kabarbershop.database.WorkingHoursService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

final class WorkingHoursPreferences {
    record Values(LocalTime opens, LocalTime closes, Set<DayOfWeek> days, String period, boolean automatic) {}
    private static final Values DEFAULTS = new Values(LocalTime.of(9, 0), LocalTime.of(18, 0),
            WorkingHoursService.DEFAULT_DAYS, "WEEK", true);

    private WorkingHoursPreferences() {}

    static Values load() {
        try {
            var properties = new Properties();
            try (var input = Files.newInputStream(file())) { properties.load(input); }
            Set<DayOfWeek> days = Arrays.stream(properties.getProperty("days").split(","))
                    .map(DayOfWeek::valueOf).collect(Collectors.toUnmodifiableSet());
            return new Values(LocalTime.parse(properties.getProperty("opens")), LocalTime.parse(properties.getProperty("closes")),
                    days, properties.getProperty("period", DEFAULTS.period()),
                    Boolean.parseBoolean(properties.getProperty("automatic", "true")));
        } catch (IOException | RuntimeException unavailable) {
            return DEFAULTS;
        }
    }

    static synchronized void save(Values values) {
        var properties = new Properties();
        properties.setProperty("opens", values.opens().toString());
        properties.setProperty("closes", values.closes().toString());
        properties.setProperty("days", values.days().stream().sorted().map(Enum::name).collect(Collectors.joining(",")));
        properties.setProperty("period", values.period());
        properties.setProperty("automatic", Boolean.toString(values.automatic()));
        try {
            var target = file();
            Files.createDirectories(target.getParent());
            var temp = Files.createTempFile(target.getParent(), "hours-", ".tmp");
            try {
                try (var output = Files.newOutputStream(temp)) { properties.store(output, "KA-Barbershop working hours"); }
                try { Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
                catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException | SecurityException unavailable) {
            // Remembering preferences is optional. The PostgreSQL save has already completed.
        }
    }

    private static java.nio.file.Path file() {
        return LocalDatabaseConfig.forCurrentUser().directory().resolve("working-hours.properties");
    }
}
