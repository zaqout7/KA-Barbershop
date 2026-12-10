package com.kabarbershop.database;

import com.kabarbershop.model.Review;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public final class ReviewDao extends JdbcDao<Review> {
    public ReviewDao(Database database) {
        super(database, "review", "review_id");
    }

    public Optional<Review> byAppointment(int appointmentId) {
        return database.read(connection -> query(connection, this::map,
                "SELECT * FROM review WHERE appointment_id = ?", appointmentId).stream().findFirst());
    }

    public List<Review> byBarber(int barberId) {
        return database.read(connection -> query(connection, this::map, """
                SELECT r.* FROM review r
                JOIN appointment a ON a.appointment_id = r.appointment_id
                JOIN barber_service bs ON bs.barber_service_id = a.barber_service_id
                WHERE bs.barber_id = ? ORDER BY r.review_id
                """, barberId));
    }

    Review insert(Connection connection, int appointmentId, int rating, String comments) throws SQLException {
        return returning(connection, this::map, """
                INSERT INTO review (review_id, appointment_id, rating, comments)
                VALUES (?, ?, ?, ?) RETURNING *
                """, nextId(connection), appointmentId, rating, comments);
    }

    Review update(Connection connection, int id, int rating, String comments) throws SQLException {
        return returning(connection, this::map, """
                UPDATE review SET rating = ?, comments = ? WHERE review_id = ? RETURNING *
                """, rating, comments, id);
    }

    @Override
    Review map(ResultSet row) throws SQLException {
        return new Review(row.getInt("review_id"), row.getInt("appointment_id"), row.getInt("rating"),
                row.getString("comments"));
    }
}
