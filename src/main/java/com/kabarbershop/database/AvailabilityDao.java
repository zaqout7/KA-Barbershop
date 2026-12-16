package com.kabarbershop.database;

import com.kabarbershop.model.Availability;
import com.kabarbershop.model.DateRange;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

public final class AvailabilityDao extends JdbcDao<Availability> {
    public AvailabilityDao(Database database) {
        super(database, "availability", "availability_id");
    }

    public List<Availability> byBarber(int barberId, DateRange range, boolean openOnly) {
        return database.read(connection -> byBarber(connection, barberId, range, openOnly));
    }

    List<Availability> byBarber(Connection connection, int barberId, DateRange range, boolean openOnly)
            throws SQLException {
        return query(connection, this::map, """
                SELECT av.* FROM availability av
                WHERE av.barber_id = ?
                  AND av.starttime >= COALESCE(?, '-infinity'::timestamp)
                  AND av.starttime < COALESCE(?, 'infinity'::timestamp)
                  AND (NOT ? OR NOT EXISTS (
                      SELECT 1 FROM appointment a
                      JOIN availability booked ON booked.availability_id = a.availability_id
                      JOIN barber_service bs ON bs.barber_service_id = a.barber_service_id
                      WHERE a.status IN ('upcoming', 'completed')
                        AND (booked.barber_id = av.barber_id OR bs.barber_id = av.barber_id)
                        AND booked.starttime < av.endtime AND booked.endtime > av.starttime))
                ORDER BY av.starttime, av.availability_id
                """, barberId, range.startTime(), range.endTime(), openOnly);
    }

    private static final String OPEN_PIECES = """
                FROM availability candidate
                WHERE candidate.barber_id = ?
                  AND candidate.starttime >= COALESCE(?, '-infinity'::timestamp)
                  AND candidate.endtime - candidate.starttime >= make_interval(mins => ?)
                  AND NOT EXISTS (
                      SELECT 1 FROM appointment a
                      JOIN availability booked ON booked.availability_id = a.availability_id
                      JOIN barber_service bs ON bs.barber_service_id = a.barber_service_id
                      WHERE a.status IN ('upcoming', 'completed')
                        AND a.appointment_id IS DISTINCT FROM ?
                        AND booked.starttime < candidate.endtime AND booked.endtime > candidate.starttime
                        AND (a.customer_id = ? OR booked.barber_id = candidate.barber_id
                             OR bs.barber_id = candidate.barber_id))
                ORDER BY candidate.starttime, candidate.availability_id
                """;

    List<Availability> compatible(Connection connection, int barberId, int minutes, Integer customerId,
                                  Integer excludedAppointmentId, LocalDateTime notBefore) throws SQLException {
        return query(connection, this::map, "SELECT candidate.* " + OPEN_PIECES,
                barberId, notBefore, minutes, excludedAppointmentId, customerId);
    }

    record Piece(Availability slot, boolean historical) {}

    List<Piece> pieces(Connection connection, int barberId, Integer customerId,
                       Integer excludedAppointmentId, LocalDateTime notBefore) throws SQLException {
        return query(connection, row -> new Piece(map(row), row.getBoolean("historical")), """
                SELECT candidate.*, EXISTS (
                    SELECT 1 FROM appointment WHERE availability_id = candidate.availability_id
                ) AS historical
                """ + OPEN_PIECES, barberId, notBefore, 0, excludedAppointmentId, customerId);
    }

    boolean overlaps(Connection connection, int barberId, LocalDateTime start, LocalDateTime end, Integer excludedId)
            throws SQLException {
        return exists(connection, """
                SELECT 1 FROM availability
                WHERE barber_id = ? AND starttime < ? AND endtime > ?
                  AND availability_id IS DISTINCT FROM ?
                LIMIT 1
                """, barberId, end, start, excludedId);
    }

    boolean hasAppointments(Connection connection, int id) throws SQLException {
        return exists(connection, "SELECT 1 FROM appointment WHERE availability_id = ? LIMIT 1", id);
    }

    Availability insert(Connection connection, int barberId, LocalDateTime start, LocalDateTime end) throws SQLException {
        return returning(connection, this::map, """
                INSERT INTO availability (availability_id, barber_id, starttime, endtime)
                VALUES (?, ?, ?, ?) RETURNING *
                """, nextId(connection), barberId, start, end);
    }

    Availability update(Connection connection, int id, LocalDateTime start, LocalDateTime end) throws SQLException {
        return returning(connection, this::map, """
                UPDATE availability SET starttime = ?, endtime = ? WHERE availability_id = ? RETURNING *
                """, start, end, id);
    }

    static void lockForWrite(Connection connection) throws SQLException {
        try (var lock = connection.prepareStatement("LOCK TABLE availability IN SHARE ROW EXCLUSIVE MODE")) {
            lock.execute();
        }
    }

    /** Allocate IDs once, then send bounded JDBC batches while the write lock is held. */
    static final class BatchInsert implements AutoCloseable {
        private final java.sql.PreparedStatement insert;
        private long nextId;
        private int pending;

        BatchInsert(Connection connection) throws SQLException {
            nextId = new AvailabilityDao(null).nextId(connection);
            insert = connection.prepareStatement("""
                    INSERT INTO availability (availability_id, barber_id, starttime, endtime)
                    VALUES (?, ?, ?, ?)
                    """);
        }

        void add(int barberId, LocalDateTime start, LocalDateTime end) throws SQLException {
            if (nextId > Integer.MAX_VALUE) throw new BusinessException("The database has reached the availability ID limit.");
            insert.setInt(1, (int) nextId++);
            insert.setInt(2, barberId);
            insert.setObject(3, start);
            insert.setObject(4, end);
            insert.addBatch();
            if (++pending == 256) flush();
        }

        void flush() throws SQLException {
            if (pending == 0) return;
            insert.executeBatch();
            pending = 0;
        }

        @Override public void close() throws SQLException { insert.close(); }
    }

    @Override
    Availability map(ResultSet row) throws SQLException {
        return new Availability(row.getInt("availability_id"), row.getInt("barber_id"),
                row.getObject("starttime", LocalDateTime.class), row.getObject("endtime", LocalDateTime.class));
    }
}
