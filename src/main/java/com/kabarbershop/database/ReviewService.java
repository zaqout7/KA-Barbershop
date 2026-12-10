package com.kabarbershop.database;

import com.kabarbershop.model.AppointmentStatus;
import com.kabarbershop.model.Review;
import java.sql.Connection;
import java.sql.SQLException;

public final class ReviewService {
    private final Database database;
    private final AppointmentDao appointments;
    private final ReviewDao reviews;

    public ReviewService(Database database) {
        this.database = database;
        appointments = new AppointmentDao(database);
        reviews = new ReviewDao(database);
    }

    public Review createReview(int appointmentId, int rating, String comments) {
        validateRating(rating);
        return database.write(connection -> {
            requireCompleted(connection, appointmentId);
            return reviews.insert(connection, appointmentId, rating, comments);
        });
    }

    public Review updateReview(int id, int rating, String comments) {
        validateRating(rating);
        return database.write(connection -> {
            Review existing = reviews.require(connection, id);
            requireCompleted(connection, existing.appointmentId());
            return reviews.update(connection, id, rating, comments);
        });
    }

    public void deleteReview(int id) {
        database.write(connection -> {
            reviews.delete(connection, id);
            return null;
        });
    }

    private void requireCompleted(Connection connection, int appointmentId) throws SQLException {
        if (appointments.require(connection, appointmentId).status() != AppointmentStatus.COMPLETED) {
            throw new BusinessException("Only completed appointments can be reviewed.");
        }
    }

    private static void validateRating(int rating) {
        if (rating < 0 || rating > 10) {
            throw new BusinessException("Review rating must be between 0 and 10.");
        }
    }
}
