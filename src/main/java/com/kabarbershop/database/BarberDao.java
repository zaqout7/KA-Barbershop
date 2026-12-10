package com.kabarbershop.database;

import com.kabarbershop.model.Barber;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public final class BarberDao extends JdbcDao<Barber> {
    public BarberDao(Database database) {
        super(database, "barber", "barber_id");
    }

    public List<Barber> search(String text) {
        String pattern = searchPattern(text);
        return database.read(connection -> query(connection, this::map, """
                SELECT * FROM barber
                WHERE (fname || ' ' || lname) ILIKE ? ESCAPE '!' OR phonenumber ILIKE ? ESCAPE '!'
                ORDER BY lname, fname, barber_id
                """, pattern, pattern));
    }

    Barber insert(Connection connection, String firstName, String lastName, String phone) throws SQLException {
        return returning(connection, this::map, """
                INSERT INTO barber (barber_id, fname, lname, phonenumber)
                VALUES (?, ?, ?, ?) RETURNING *
                """, nextId(connection), firstName, lastName, phone);
    }

    Barber update(Connection connection, int id, String firstName, String lastName, String phone) throws SQLException {
        require(connection, id);
        return returning(connection, this::map, """
                UPDATE barber SET fname = ?, lname = ?, phonenumber = ? WHERE barber_id = ? RETURNING *
                """, firstName, lastName, phone, id);
    }

    @Override
    Barber map(ResultSet row) throws SQLException {
        return new Barber(row.getInt("barber_id"), row.getString("fname"), row.getString("lname"),
                row.getString("phonenumber"));
    }
}
