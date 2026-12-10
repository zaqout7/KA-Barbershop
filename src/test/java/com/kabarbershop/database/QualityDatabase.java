package com.kabarbershop.database;

import com.kabarbershop.model.AppointmentStatus;
import com.kabarbershop.model.BookingChannel;
import java.time.LocalDateTime;
import com.kabarbershop.model.DateRange;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class QualityDatabase {
    public static void main(String[] args) throws Exception {
        Database database = new Database();
        ReportingDao reports = new ReportingDao(database);
        try (Connection connection = DriverManager.getConnection(System.getenv("KA_DB_URL"),
                System.getenv("KA_DB_USER"), System.getenv("KA_DB_PASSWORD"))) {
            verifySeed(connection, reports);
            measure(connection, database, reports);
            testSafety(database);
        }
    }

    private static void verifySeed(Connection connection, ReportingDao reports) throws SQLException {
        try (var query = connection.prepareStatement("""
                SELECT (SELECT count(*) FROM customer) + (SELECT count(*) FROM barber)
                     + (SELECT count(*) FROM service) + (SELECT count(*) FROM barber_service)
                     + (SELECT count(*) FROM availability) + (SELECT count(*) FROM appointment)
                     + (SELECT count(*) FROM review) AS records,
                       count(*) AS appointments,
                       count(*) FILTER (WHERE status = 'completed') AS completed,
                       count(*) FILTER (WHERE status = 'upcoming') AS upcoming,
                       count(*) FILTER (WHERE status = 'canceled') AS canceled,
                       count(*) FILTER (WHERE status = 'not attended') AS absent,
                       sum(price) FILTER (WHERE status = 'completed') AS revenue,
                       sum(commission_amount) FILTER (WHERE status = 'completed') AS commission
                FROM appointment
                """); var rows = query.executeQuery()) {
            require(rows.next(), "Independent seed query returned data");
            require(rows.getInt("records") == 41 && rows.getInt("appointments") == 8, "Original record counts");
            var expected = Map.of(AppointmentStatus.COMPLETED, 5L, AppointmentStatus.UPCOMING, 1L,
                    AppointmentStatus.CANCELED, 1L, AppointmentStatus.NOT_ATTENDED, 1L);
            require(expected.equals(reports.statusCounts(DateRange.allTime())), "Report status counts match the original seed");
            require(rows.getLong("completed") == 5 && rows.getLong("upcoming") == 1
                    && rows.getLong("canceled") == 1 && rows.getLong("absent") == 1, "Independent SQL status counts");
            var measured = reports.revenueTotals(DateRange.allTime());
            var revenue = rows.getBigDecimal("revenue");
            var commission = rows.getBigDecimal("commission");
            require(revenue.equals(new BigDecimal("113.00")) && measured.revenue().equals(revenue), "Revenue agrees with SQL");
            require(commission.equals(new BigDecimal("49.20")) && measured.commission().equals(commission), "Commission agrees with SQL");
            require(measured.netRevenue().equals(revenue.subtract(commission))
                    && measured.netRevenue().equals(new BigDecimal("63.80")), "Net agrees with SQL");
            System.out.println("PASS independent SQL and report seed totals (41 records, 8 appointments, 113.00 / 49.20 / 63.80 ILS).");
        }
    }

    private static void measure(Connection connection, Database database, ReportingDao reports) throws SQLException {
        connection.setAutoCommit(false);
        try {
            execute(connection, """
                    INSERT INTO availability (availability_id, barber_id, starttime, endtime)
                    SELECT 10000 + n, 1, timestamp '2028-01-01' + n * interval '1 hour',
                           timestamp '2028-01-01' + n * interval '1 hour' + interval '45 minutes'
                    FROM generate_series(1, 3000) AS n
                    """);
            execute(connection, """
                    INSERT INTO appointment (appointment_id, customer_id, barber_service_id, availability_id,
                                             status, booking_channel, price, commission_amount)
                    SELECT 10000 + n, 1, 1, 10000 + n, 'completed', 'onsite', 20, 8
                    FROM generate_series(1, 2000) AS n
                    """);
            connection.commit();
        } catch (SQLException failure) {
            connection.rollback();
            throw failure;
        }

        try {
            SchedulingService scheduler = new SchedulingService(database);
            benchmark("Compatible slots", 1001, () -> scheduler.compatibleSlots(1, 1, null));
            benchmark("All-time schedule", 2008, () -> reports.schedule(DateRange.allTime()));
            benchmark("Bounded recent schedule", 8, () -> reports.recentSchedule(8));
            var all = reports.schedule(DateRange.allTime());
            require(reports.recentSchedule(8).equals(all.reversed().subList(0, 8)), "Recent schedule matches full ordering");
        } finally {
            execute(connection, "DELETE FROM appointment WHERE appointment_id BETWEEN 10001 AND 12000");
            execute(connection, "DELETE FROM availability WHERE availability_id BETWEEN 10001 AND 13000");
            connection.commit();
        }
        require(reports.schedule(DateRange.allTime()).size() == 8, "Synthetic fixture removed");
    }

    private static void testSafety(Database database) {
        String url = System.getenv("KA_DB_URL");
        String user = System.getenv("KA_DB_USER");
        String password = System.getenv("KA_DB_PASSWORD");
        String join = url.contains("?") ? "&" : "?";
        try {
            new DatabaseSettings(url + join + "pass%77ord=invalid", user, password);
            throw new AssertionError("Inline URL credentials were accepted");
        } catch (DatabaseException error) {
            require(error.kind() == DatabaseException.Kind.CONFIGURATION, "URL credential conflicts rejected");
            require(!error.getMessage().contains("invalid"), "Credential value omitted from the error");
        }
        try {
            database.connectForSession(new DatabaseSettings(url + join + "currentSchema=qa_nonexistent", user, password));
            throw new AssertionError("Missing schema was accepted");
        } catch (DatabaseException error) {
            require(error.kind() == DatabaseException.Kind.CONFIGURATION, "Wrong schema classified at connect time");
        }
        database.verify();
        require(DatabaseException.from(new SQLException("role cannot write", "42501")).kind()
                == DatabaseException.Kind.PERMISSION, "Write privilege error does not disconnect a valid session");

        SchedulingService scheduler = new SchedulingService(database);
        LocalDateTime start = LocalDateTime.of(2029, 4, 1, 9, 0);
        var shown = scheduler.createAvailability(1, start, start.plusHours(1));
        var moved = scheduler.updateAvailability(shown.id(), start.plusMinutes(15), start.plusHours(1));
        rejected("slot changed", () -> scheduler.book(1, 1, shown, BookingChannel.PHONE, null));
        var current = scheduler.book(1, 1, moved, BookingChannel.PHONE, null);
        var target = scheduler.createAvailability(1, start.plusDays(1), start.plusDays(1).plusHours(1));
        var second = scheduler.reschedule(current, target);
        rejected("appointment changed", () -> scheduler.changeStatus(current, AppointmentStatus.COMPLETED));
        rejected("appointment changed", () -> scheduler.reschedule(current, moved));
        require(scheduler.changeStatus(second, AppointmentStatus.COMPLETED).status() == AppointmentStatus.COMPLETED,
                "Current snapshot transitions normally");
        require(scheduler.compatibleSlots(1, 1, null, start).equals(List.of(moved)),
                "Cutoff and occupied slot exclusion match historical write constraints");
        System.out.println("PASS stale slot and appointment rejection, report ordering, credential options, and schema verification.");
    }

    private static void rejected(String expected, Runnable action) {
        try {
            action.run();
            throw new AssertionError("A stale action was accepted");
        } catch (BusinessException error) {
            require(error.getMessage().contains(expected), "Expected stale action feedback");
        }
    }

    private static void execute(Connection connection, String sql) throws SQLException {
        try (var statement = connection.prepareStatement(sql)) {
            statement.executeUpdate();
        }
    }

    private static void benchmark(String label, int expected, Supplier<? extends List<?>> query) {
        require(query.get().size() == expected, label + " warm-up count");
        long[] samples = new long[3];
        for (int attempt = 0; attempt < samples.length; attempt++) {
            long start = System.nanoTime();
            require(query.get().size() == expected, label + " sample count");
            samples[attempt] = (System.nanoTime() - start) / 1_000_000;
        }
        Arrays.sort(samples);
        System.out.printf("%s median %d ms, samples %s ms%n", label, samples[1], Arrays.toString(samples));
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
