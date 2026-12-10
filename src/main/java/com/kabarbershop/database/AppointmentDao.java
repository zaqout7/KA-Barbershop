package com.kabarbershop.database;

import com.kabarbershop.model.Appointment;
import com.kabarbershop.model.AppointmentStatus;
import com.kabarbershop.model.Availability;
import com.kabarbershop.model.BookingChannel;
import com.kabarbershop.model.DateRange;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public final class AppointmentDao extends JdbcDao<Appointment> {
    public AppointmentDao(Database database) {
        super(database, "appointment", "appointment_id");
    }

    /** A null customer, barber, or status includes every value for that filter. */
    public List<Appointment> filter(Integer customerId, Integer barberId, AppointmentStatus status, DateRange range) {
        String statusValue = status == null ? null : status.databaseValue();
        return database.read(connection -> query(connection, this::map, """
                SELECT a.* FROM appointment a
                JOIN availability av ON av.availability_id = a.availability_id
                JOIN barber_service bs ON bs.barber_service_id = a.barber_service_id
                WHERE a.customer_id = COALESCE(?, a.customer_id)
                  AND bs.barber_id = COALESCE(?, bs.barber_id)
                  AND a.status = COALESCE(?, a.status)
                  AND av.starttime >= COALESCE(?, '-infinity'::timestamp)
                  AND av.starttime < COALESCE(?, 'infinity'::timestamp)
                ORDER BY av.starttime, a.appointment_id
                """, customerId, barberId, statusValue, range.startTime(), range.endTime()));
    }

    boolean conflicts(Connection connection, Integer customerId, Availability slot, Integer excludedId) throws SQLException {
        return exists(connection, """
                SELECT 1 FROM appointment a
                JOIN availability av ON av.availability_id = a.availability_id
                JOIN barber_service bs ON bs.barber_service_id = a.barber_service_id
                WHERE a.status IN ('upcoming', 'completed') AND a.appointment_id IS DISTINCT FROM ?
                  AND av.starttime < ? AND av.endtime > ?
                  AND (a.customer_id = ? OR av.barber_id = ? OR bs.barber_id = ?)
                LIMIT 1
                """, excludedId, slot.end(), slot.start(), customerId, slot.barberId(), slot.barberId());
    }

    Appointment insert(Connection connection, int customerId, int barberServiceId, int availabilityId,
                       BookingChannel channel, BigDecimal price, BigDecimal commission) throws SQLException {
        return returning(connection, this::map, """
                INSERT INTO appointment (appointment_id, customer_id, barber_service_id, availability_id,
                                         status, booking_channel, price, commission_amount)
                VALUES (?, ?, ?, ?, 'upcoming', ?, ?, ?) RETURNING *
                """, nextId(connection), customerId, barberServiceId, availabilityId, channel.databaseValue(),
                price, commission);
    }

    Appointment changeStatus(Connection connection, int id, AppointmentStatus status) throws SQLException {
        return returning(connection, this::map, """
                UPDATE appointment SET status = ? WHERE appointment_id = ? RETURNING *
                """, status.databaseValue(), id);
    }

    Appointment reschedule(Connection connection, int id, int availabilityId) throws SQLException {
        return returning(connection, this::map, """
                UPDATE appointment SET availability_id = ? WHERE appointment_id = ? RETURNING *
                """, availabilityId, id);
    }

    @Override
    Appointment map(ResultSet row) throws SQLException {
        return new Appointment(row.getInt("appointment_id"), row.getInt("customer_id"), row.getInt("barber_service_id"),
                row.getInt("availability_id"), AppointmentStatus.fromDatabase(row.getString("status")),
                BookingChannel.fromDatabase(row.getString("booking_channel")), row.getBigDecimal("price"),
                row.getBigDecimal("commission_amount"));
    }
}
