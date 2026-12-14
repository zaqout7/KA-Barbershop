package com.kabarbershop.database;

import com.kabarbershop.model.Appointment;
import com.kabarbershop.model.AppointmentStatus;
import com.kabarbershop.model.Availability;
import com.kabarbershop.model.Barber;
import com.kabarbershop.model.DateRange;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class ReportingDao {
    private static final String APPOINTMENT_JOINS = """
            FROM appointment a
            JOIN availability av ON av.availability_id = a.availability_id
            JOIN barber_service bs ON bs.barber_service_id = a.barber_service_id
            JOIN barber b ON b.barber_id = bs.barber_id
            JOIN service s ON s.service_id = bs.service_id
            """;
    private static final String DATE_FILTER = """
            av.starttime >= COALESCE(?, '-infinity'::timestamp)
            AND av.starttime < COALESCE(?, 'infinity'::timestamp)
            """;
    private static final String REVENUE_COLUMNS = """
            COUNT(*) AS completed,
            COALESCE(SUM(a.price), 0.00) AS revenue,
            COALESCE(SUM(a.commission_amount), 0.00) AS commission,
            COALESCE(SUM(a.price - a.commission_amount), 0.00) AS net_revenue
            """;

    private final Database database;
    private final AppointmentDao appointments;

    public ReportingDao(Database database) {
        this.database = database;
        appointments = new AppointmentDao(database);
    }

    public record ScheduleEntry(Appointment appointment, int barberId, String customer, String barber, String service,
                                LocalDateTime start, LocalDateTime end) {}

    public record CalendarSlot(Barber barber, boolean hasServices, Availability availability, ScheduleEntry booking) {}

    /** One snapshot includes empty barber columns and every window intersecting the selected day. */
    public List<CalendarSlot> calendar(LocalDate day) {
        return database.read(connection -> JdbcDao.query(connection, row -> {
            Barber barber = new Barber(row.getInt("barber_id"), row.getString("fname"),
                    row.getString("lname"), row.getString("phonenumber"));
            Integer slotId = row.getObject("slot_id", Integer.class);
            Availability slot = slotId == null ? null : new Availability(slotId, barber.id(),
                    row.getObject("starttime", LocalDateTime.class), row.getObject("endtime", LocalDateTime.class));
            ScheduleEntry booking = row.getObject("appointment_id") == null ? null : mapSchedule(row);
            return new CalendarSlot(barber, row.getBoolean("has_services"), slot, booking);
        }, """
                SELECT b.*, av.availability_id AS slot_id, av.starttime, av.endtime, a.*,
                       EXISTS (SELECT 1 FROM barber_service offering WHERE offering.barber_id = b.barber_id) AS has_services,
                       c.fname || ' ' || c.lname AS customer_name, b.fname || ' ' || b.lname AS barber_name,
                       s.servicename
                FROM barber b
                LEFT JOIN availability av ON av.barber_id = b.barber_id
                    AND av.starttime < ? AND av.endtime > ?
                LEFT JOIN appointment a ON a.availability_id = av.availability_id
                    AND a.status IN ('upcoming', 'completed')
                LEFT JOIN customer c ON c.customer_id = a.customer_id
                LEFT JOIN barber_service bs ON bs.barber_service_id = a.barber_service_id
                LEFT JOIN service s ON s.service_id = bs.service_id
                ORDER BY b.lname, b.fname, b.barber_id, av.starttime, av.availability_id
                """, day.plusDays(1).atStartOfDay(), day.atStartOfDay()));
    }

    public record BarberWorkload(int barberId, String barber, long total, long upcoming, long completed,
                                 long canceled, long notAttended) {}

    public record RevenueTotals(long completed, BigDecimal revenue, BigDecimal commission, BigDecimal netRevenue) {}

    /** A null ID represents a subtotal across that dimension. */
    public record RevenueBreakdown(Integer barberId, String barber, Integer serviceId, String service,
                                   RevenueTotals totals) {}

    public record BarberCommission(int barberId, String barber, long completed, BigDecimal commission) {}

    public record BarberRating(int barberId, String barber, long reviewCount, BigDecimal averageRating) {}

    public Map<AppointmentStatus, Long> statusCounts(DateRange range) {
        Map<AppointmentStatus, Long> counts = new EnumMap<>(AppointmentStatus.class);
        for (AppointmentStatus status : AppointmentStatus.values()) {
            counts.put(status, 0L);
        }
        database.read(connection -> JdbcDao.query(connection,
                row -> Map.entry(AppointmentStatus.fromDatabase(row.getString("status")), row.getLong("total")),
                """
                SELECT a.status, COUNT(*) AS total
                FROM appointment a JOIN availability av ON av.availability_id = a.availability_id
                WHERE
                """ + DATE_FILTER + " GROUP BY a.status", range.startTime(), range.endTime()))
                .forEach(entry -> counts.put(entry.getKey(), entry.getValue()));
        return Collections.unmodifiableMap(counts);
    }

    public List<ScheduleEntry> dailySchedule(LocalDate day) {
        return schedule(null, DateRange.day(day));
    }

    public List<ScheduleEntry> schedule(DateRange range) {
        return schedule(null, range);
    }

    public List<ScheduleEntry> customerHistory(int customerId, DateRange range) {
        return schedule(customerId, range);
    }

    private static final String SCHEDULE_COLUMNS = """
            SELECT a.*, b.barber_id, c.fname || ' ' || c.lname AS customer_name,
                   b.fname || ' ' || b.lname AS barber_name, s.servicename, av.starttime, av.endtime
            """ + APPOINTMENT_JOINS + " JOIN customer c ON c.customer_id = a.customer_id ";

    public List<ScheduleEntry> recentSchedule(int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("Request at least one appointment.");
        }
        return database.read(connection -> JdbcDao.query(connection, this::mapSchedule,
                SCHEDULE_COLUMNS + " ORDER BY av.starttime DESC, a.appointment_id DESC LIMIT ?", limit));
    }

    private List<ScheduleEntry> schedule(Integer customerId, DateRange range) {
        return database.read(connection -> JdbcDao.query(connection, this::mapSchedule,
                SCHEDULE_COLUMNS + " WHERE a.customer_id = COALESCE(?, a.customer_id) AND "
                        + DATE_FILTER + " ORDER BY av.starttime, a.appointment_id",
                customerId, range.startTime(), range.endTime()));
    }

    private ScheduleEntry mapSchedule(ResultSet row) throws SQLException {
        return new ScheduleEntry(appointments.map(row), row.getInt("barber_id"),
                row.getString("customer_name"), row.getString("barber_name"), row.getString("servicename"),
                row.getObject("starttime", LocalDateTime.class), row.getObject("endtime", LocalDateTime.class));
    }

    public List<BarberWorkload> barberWorkload(DateRange range) {
        return database.read(connection -> JdbcDao.query(connection,
                row -> new BarberWorkload(row.getInt("barber_id"), row.getString("barber_name"), row.getLong("total"),
                        row.getLong("upcoming"), row.getLong("completed"), row.getLong("canceled"),
                        row.getLong("not_attended")),
                """
                SELECT b.barber_id, b.fname || ' ' || b.lname AS barber_name, COUNT(*) AS total,
                       COUNT(*) FILTER (WHERE a.status = 'upcoming') AS upcoming,
                       COUNT(*) FILTER (WHERE a.status = 'completed') AS completed,
                       COUNT(*) FILTER (WHERE a.status = 'canceled') AS canceled,
                       COUNT(*) FILTER (WHERE a.status = 'not attended') AS not_attended
                """ + APPOINTMENT_JOINS + " WHERE " + DATE_FILTER
                        + " GROUP BY b.barber_id ORDER BY b.lname, b.fname, b.barber_id",
                range.startTime(), range.endTime()));
    }

    public RevenueTotals revenueTotals(DateRange range) {
        return database.read(connection -> JdbcDao.returning(connection, ReportingDao::mapRevenue,
                "SELECT " + REVENUE_COLUMNS + """
                FROM appointment a JOIN availability av ON av.availability_id = a.availability_id
                WHERE a.status = 'completed' AND
                """ + DATE_FILTER, range.startTime(), range.endTime()));
    }

    /** Includes completed revenue for each barber/service pair and subtotals by barber and by service. */
    public List<RevenueBreakdown> revenueBreakdown(DateRange range) {
        return database.read(connection -> JdbcDao.query(connection,
                row -> new RevenueBreakdown(row.getObject("barber_id", Integer.class), row.getString("barber_name"),
                        row.getObject("service_id", Integer.class), row.getString("servicename"), mapRevenue(row)),
                """
                SELECT b.barber_id, b.fname || ' ' || b.lname AS barber_name, s.service_id, s.servicename,
                """ + REVENUE_COLUMNS + APPOINTMENT_JOINS + " WHERE a.status = 'completed' AND " + DATE_FILTER + """
                GROUP BY GROUPING SETS (
                    (b.barber_id, b.fname, b.lname, s.service_id, s.servicename),
                    (b.barber_id, b.fname, b.lname),
                    (s.service_id, s.servicename)
                )
                ORDER BY b.barber_id NULLS LAST, s.service_id NULLS LAST
                """, range.startTime(), range.endTime()));
    }

    public List<BarberCommission> commissionsByBarber(DateRange range) {
        return database.read(connection -> JdbcDao.query(connection,
                row -> new BarberCommission(row.getInt("barber_id"), row.getString("barber_name"),
                        row.getLong("completed"), row.getBigDecimal("commission")),
                """
                SELECT b.barber_id, b.fname || ' ' || b.lname AS barber_name,
                       COUNT(*) AS completed, SUM(a.commission_amount) AS commission
                """ + APPOINTMENT_JOINS + " WHERE a.status = 'completed' AND " + DATE_FILTER
                        + " GROUP BY b.barber_id ORDER BY b.lname, b.fname, b.barber_id",
                range.startTime(), range.endTime()));
    }

    public List<BarberRating> averageBarberRatings(DateRange range) {
        return database.read(connection -> JdbcDao.query(connection,
                row -> new BarberRating(row.getInt("barber_id"), row.getString("barber_name"),
                        row.getLong("review_count"), row.getBigDecimal("average_rating")),
                """
                SELECT b.barber_id, b.fname || ' ' || b.lname AS barber_name,
                       COUNT(*) AS review_count, AVG(r.rating) AS average_rating
                """ + APPOINTMENT_JOINS + " JOIN review r ON r.appointment_id = a.appointment_id"
                        + " WHERE a.status = 'completed' AND " + DATE_FILTER
                        + " GROUP BY b.barber_id ORDER BY b.lname, b.fname, b.barber_id",
                range.startTime(), range.endTime()));
    }

    private static RevenueTotals mapRevenue(ResultSet row) throws SQLException {
        return new RevenueTotals(row.getLong("completed"), row.getBigDecimal("revenue"),
                row.getBigDecimal("commission"), row.getBigDecimal("net_revenue"));
    }
}
