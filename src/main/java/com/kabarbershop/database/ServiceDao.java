package com.kabarbershop.database;

import com.kabarbershop.model.Service;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public final class ServiceDao extends JdbcDao<Service> {
    public ServiceDao(Database database) {
        super(database, "service", "service_id");
    }

    public List<Service> search(String text) {
        return database.read(connection -> query(connection, this::map, """
                SELECT * FROM service WHERE servicename ILIKE ? ESCAPE '!' ORDER BY servicename, service_id
                """, searchPattern(text)));
    }

    Service insert(Connection connection, String name, int durationMinutes) throws SQLException {
        return returning(connection, this::map, """
                INSERT INTO service (service_id, servicename, duration_mins) VALUES (?, ?, ?) RETURNING *
                """, nextId(connection), name, durationMinutes);
    }

    Service update(Connection connection, int id, String name, int durationMinutes) throws SQLException {
        require(connection, id);
        return returning(connection, this::map, """
                UPDATE service SET servicename = ?, duration_mins = ? WHERE service_id = ? RETURNING *
                """, name, durationMinutes, id);
    }

    boolean hasShorterUpcomingSlot(Connection connection, int id, int durationMinutes) throws SQLException {
        return exists(connection, """
                SELECT 1 FROM appointment a
                JOIN barber_service bs ON bs.barber_service_id = a.barber_service_id
                JOIN availability av ON av.availability_id = a.availability_id
                WHERE bs.service_id = ? AND a.status = 'upcoming'
                  AND av.endtime - av.starttime < make_interval(mins => ?)
                LIMIT 1
                """, id, durationMinutes);
    }

    @Override
    Service map(ResultSet row) throws SQLException {
        return new Service(row.getInt("service_id"), row.getString("servicename"), row.getInt("duration_mins"));
    }
}
