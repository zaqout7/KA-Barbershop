package com.kabarbershop.desktop;

import com.kabarbershop.database.ReportingDao.ScheduleEntry;
import com.kabarbershop.model.AppointmentStatus;
import com.kabarbershop.model.DateRange;
import com.kabarbershop.model.Review;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

final class ReviewDialog {
    private ReviewDialog() {}

    static void open(DesktopWindow window, Review review, ScheduleEntry appointment) {
        var dialog = new EditDialog(window, review == null ? "Add review" : "Edit review", "Save review");
        var appointments = dialog.choice("Completed appointment",
                appointment == null ? List.<ScheduleEntry>of() : List.of(appointment),
                ReviewDialog::caption, appointment == null ? "Choose a completed appointment" : null);
        appointments.setEnabled(review == null);
        var rating = dialog.text("Rating (0–10)", review == null ? "" : Integer.toString(review.rating()));
        var comments = new JTextArea(review == null ? "" : review.comments(), 4, 27);
        comments.setName("Comments");
        comments.setLineWrap(true);
        comments.setWrapStyleWord(true);
        Theme.input(comments);
        dialog.field("Comments", new JScrollPane(comments));
        if (review == null) {
            dialog.valid(false);
            appointments.addActionListener(event -> dialog.valid(EditDialog.selected(appointments) != null));
            dialog.fetch(() -> {
                var reviewed = window.data.reviews.list().stream().map(Review::appointmentId).collect(Collectors.toSet());
                return ShopData.latest(window.data.reports.schedule(DateRange.allTime())).stream()
                        .filter(row -> row.appointment().status() == AppointmentStatus.COMPLETED
                                && !reviewed.contains(row.appointment().id())).toList();
            }, rows -> EditDialog.choices(appointments, rows, ReviewDialog::caption,
                    rows.isEmpty() ? "No unreviewed completed appointments" : "Choose a completed appointment"));
        }
        dialog.open(() -> {
            int value = FormActions.integer(rating.getText(), "Rating");
            if (value < 0 || value > 10) {
                throw new IllegalArgumentException("Rating must be between 0 and 10.");
            }
            String note = comments.getText().strip();
            String saved = note.isEmpty() ? null : note;
            if (review != null) {
                return () -> window.data.reviewService.updateReview(review.id(), value, saved);
            }
            var selected = EditDialog.require(EditDialog.selected(appointments), "Choose a completed appointment.");
            return () -> window.data.reviewService.createReview(selected.appointment().id(), value, saved);
        });
    }

    private static String caption(ScheduleEntry row) {
        return "#" + row.appointment().id() + " · " + row.customer() + " · " + Format.DATE.format(row.start());
    }
}
