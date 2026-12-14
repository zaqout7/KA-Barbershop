package com.kabarbershop.database;

import com.kabarbershop.model.BarberService;
import com.kabarbershop.model.Barber;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public final class BarberServiceDao extends JdbcDao<BarberService> {
    public BarberServiceDao(Database database) {
        super(database, "barber_service", "barber_service_id");
    }

    public record Offering(BarberService pricing, String serviceName, int durationMinutes) {}

    public record AssignedBarber(Barber barber, BarberService pricing) {}

    public List<AssignedBarber> eligibleBarbers(int serviceId) {
        return database.read(connection -> query(connection,
                row -> new AssignedBarber(new Barber(row.getInt("barber_id"), row.getString("fname"),
                        row.getString("lname"), row.getString("phonenumber")), map(row)), """
                SELECT bs.*, b.fname, b.lname, b.phonenumber
                FROM barber_service bs JOIN barber b USING (barber_id)
                WHERE bs.service_id = ? ORDER BY b.lname, b.fname, b.barber_id
                """, serviceId));
    }

    public List<Offering> byBarber(int barberId) {
        return database.read(connection -> query(connection,
                row -> new Offering(map(row), row.getString("servicename"), row.getInt("duration_mins")), """
                SELECT bs.*, s.servicename, s.duration_mins FROM barber_service bs
                JOIN service s ON s.service_id = bs.service_id
                WHERE bs.barber_id = ? ORDER BY s.servicename, bs.barber_service_id
                """, barberId));
    }

    public List<BarberService> byService(int serviceId) {
        return database.read(connection -> query(connection, this::map, """
                SELECT * FROM barber_service WHERE service_id = ? ORDER BY barber_id, barber_service_id
                """, serviceId));
    }

    BarberService insert(Connection connection, int barberId, int serviceId, BigDecimal price, BigDecimal rate)
            throws SQLException {
        return returning(connection, this::map, """
                INSERT INTO barber_service (barber_service_id, barber_id, service_id, price, commission_rate)
                VALUES (?, ?, ?, ?, ?) RETURNING *
                """, nextId(connection), barberId, serviceId, price, rate);
    }

    BarberService updatePricing(Connection connection, int id, BigDecimal price, BigDecimal rate) throws SQLException {
        require(connection, id);
        return returning(connection, this::map, """
                UPDATE barber_service SET price = ?, commission_rate = ? WHERE barber_service_id = ? RETURNING *
                """, price, rate, id);
    }

    @Override
    BarberService map(ResultSet row) throws SQLException {
        return new BarberService(row.getInt("barber_service_id"), row.getInt("barber_id"), row.getInt("service_id"),
                row.getBigDecimal("price"), row.getBigDecimal("commission_rate"));
    }
}
