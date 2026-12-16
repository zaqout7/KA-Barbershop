package com.kabarbershop.database;

import com.kabarbershop.model.Availability;
import com.kabarbershop.model.Barber;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** Adds working hours around existing slots. Every call uses one transaction. */
public final class WorkingHoursService {
    public static final ZoneId SHOP_ZONE = ZoneId.of("Asia/Hebron");
    public static final Set<DayOfWeek> DEFAULT_DAYS = Set.copyOf(EnumSet.complementOf(EnumSet.of(DayOfWeek.FRIDAY)));
    private static final int BLOCK_MINUTES = 30;
    private final Database database;

    public record Plan(LocalDate first, LocalDate last, LocalTime opens, LocalTime closes, Set<DayOfWeek> days) {
        public Plan {
            if (first.isAfter(last)) throw new IllegalArgumentException("The end date must be on or after the start date.");
            if (opens.equals(closes)) throw new IllegalArgumentException("Opening and closing times must differ.");
            if (days.isEmpty()) throw new IllegalArgumentException("Select at least one working day.");
            days = Set.copyOf(days);
        }
    }

    public record Result(long added, long daysKept) {
        private Result plus(Result other) {
            return new Result(added + other.added, daysKept + other.daysKept);
        }
    }

    public WorkingHoursService(Database database) {
        this.database = database;
    }

    public Result save(List<Barber> selected, Plan plan, boolean missingOnly) {
        var barbers = List.copyOf(selected);
        if (barbers.isEmpty()) throw new BusinessException("Choose at least one barber.");
        return database.write(connection -> {
            var directory = new BarberDao(database);
            for (Barber barber : barbers) {
                if (!directory.require(connection, barber.id()).equals(barber)) {
                    throw new BusinessException("A selected barber changed. Reopen Working hours and review the selection.");
                }
            }
            try (var writer = new AvailabilityDao.BatchInsert(connection)) {
                Result result = new Result(0, 0);
                for (Barber barber : barbers.stream().distinct().toList()) {
                    if (missingOnly && JdbcDao.exists(connection,
                            "SELECT 1 FROM availability WHERE barber_id = ? LIMIT 1", barber.id())) {
                        continue;
                    }
                    var existing = existing(connection, barber.id(), plan.first(), plan.last());
                    result = result.plus(writeHours(writer, barber.id(), plan.first(), plan.last(), plan.days(),
                            day -> window(day, plan.opens(), plan.closes()), existing));
                }
                writer.flush();
                return result;
            }
        });
    }

    static void initializeFresh(Connection connection) throws SQLException {
        var ids = JdbcDao.query(connection, row -> row.getInt(1), "SELECT barber_id FROM barber ORDER BY barber_id");
        defaults(connection, ids, LocalDate.now(SHOP_ZONE));
    }

    static void defaults(Connection connection, List<Integer> ids, LocalDate today) throws SQLException {
        LocalDate last = today.plusDays(29);
        try (var writer = new AvailabilityDao.BatchInsert(connection)) {
            for (int id : ids) {
                writeHours(writer, id, today, last, DEFAULT_DAYS, day -> {
                    var random = ThreadLocalRandom.current();
                    return window(day, LocalTime.of(8, 0).plusMinutes(random.nextInt(9) * 15L),
                            LocalTime.of(18, 0).plusMinutes(random.nextInt(17) * 15L));
                }, existing(connection, id, today, last));
            }
            writer.flush();
        }
    }

    private static List<Availability> existing(Connection connection, int id, LocalDate first, LocalDate last)
            throws SQLException {
        var dao = new AvailabilityDao(null);
        return JdbcDao.query(connection, dao::map, """
                SELECT * FROM availability
                WHERE barber_id = ? AND starttime < ? AND endtime > ?
                ORDER BY starttime, availability_id
                """, id, last.plusDays(2).atStartOfDay(), first.atStartOfDay());
    }

    private static SchedulingService.Window window(LocalDate day, LocalTime opens, LocalTime closes) {
        LocalDate end = closes.isBefore(opens) ? day.plusDays(1) : day;
        return new SchedulingService.Window(day.atTime(opens), end.atTime(closes));
    }

    private static Result writeHours(AvailabilityDao.BatchInsert writer, int id, LocalDate first, LocalDate last,
                                     Set<DayOfWeek> days, java.util.function.Function<LocalDate, SchedulingService.Window> hours,
                                     List<Availability> existing) throws SQLException {
        long added = 0;
        long kept = 0;
        int firstExisting = 0;
        for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
            if (!days.contains(day.getDayOfWeek())) continue;
            var window = hours.apply(day);
            while (firstExisting < existing.size() && !existing.get(firstExisting).end().isAfter(window.start())) {
                firstExisting++;
            }
            LocalDateTime cursor = window.start();
            boolean overlap = false;
            for (int i = firstExisting; i < existing.size(); i++) {
                var slot = existing.get(i);
                if (!slot.start().isBefore(window.end())) break;
                if (!slot.end().isAfter(cursor)) continue;
                overlap = true;
                added += writeGap(writer, id, cursor, slot.start());
                cursor = slot.end();
                if (!cursor.isBefore(window.end())) break;
            }
            if (overlap) kept++;
            added += writeGap(writer, id, cursor, window.end());
        }
        return new Result(added, kept);
    }

    private static long writeGap(AvailabilityDao.BatchInsert writer, int id, LocalDateTime start, LocalDateTime end)
            throws SQLException {
        long count = 0;
        for (LocalDateTime time = start; time.plusMinutes(1).compareTo(end) <= 0;) {
            LocalDateTime next = time.plusMinutes(BLOCK_MINUTES);
            if (next.isAfter(end)) next = end;
            writer.add(id, time, next);
            time = next;
            count++;
        }
        return count;
    }
}
