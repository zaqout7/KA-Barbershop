package com.kabarbershop.desktop;

import com.kabarbershop.database.ReportingDao.BarberRating;
import com.kabarbershop.database.ReportingDao.ScheduleEntry;
import com.kabarbershop.model.DateRange;
import com.kabarbershop.model.Review;
import java.awt.BorderLayout;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.swing.JButton;

import static com.kabarbershop.desktop.DataTable.*;
import static com.kabarbershop.desktop.RecordDialog.Field;

final class ReviewsScreen extends Screen {
    private record ReviewRow(Review review, ScheduleEntry appointment) {}
    private record Snapshot(List<ReviewRow> reviews, List<BarberRating> ratings) {}

    private final DataTable<ReviewRow> reviews = new DataTable<>("Reviews table",
            time("Appointment", 138, row -> row.appointment.start()), col("Customer", 117, row -> row.appointment.customer()),
            col("Barber", 113, row -> row.appointment.barber()), num("Rating / 10", 78, row -> row.review.rating()),
            col("Comments", 185, row -> row.review.comments()));
    private final DataTable<BarberRating> ratings = new DataTable<>("Average barber ratings",
            col("Barber", 124, BarberRating::barber), num("Reviews", 69, BarberRating::reviewCount),
            num("Avg / 10", 68, row -> row.averageRating().doubleValue()));
    private final JButton details;
    private final javax.swing.JTextField search = Controls.input("Search reviews", 16);

    ReviewsScreen(DesktopWindow window) {
        super(window);
        details = Theme.button("View review", null, false, () -> {
            ReviewRow selected = reviews.selected();
            if (selected != null) {
                showReview(selected);
            }
        });
        details.setEnabled(false);
        reviews.onSelection(row -> details.setEnabled(row != null));
        reviews.onOpen(this::showReview);
        reviews.setEmptyMessage("No reviews on record.");
        ratings.setEmptyMessage("No barber ratings on record.");
        addControls(Controls.toolbar(
                Theme.button("Add review", null, true, () -> ReviewDialog.open(window, null, null)),
                FormActions.selection("Edit review", reviews, row -> true,
                        row -> ReviewDialog.open(window, row.review, row.appointment)),
                FormActions.selection("Delete review", reviews, row -> true, row ->
                        EditDialog.confirm(window, "Delete review", "Delete the review for "
                                + row.appointment.customer() + "?", "Delete review",
                                () -> data.reviewService.deleteReview(row.review.id()))), details,
                Controls.search("Search", search)));
        Controls.onText(search, this::filter);
        body.add(Controls.split(Controls.section("Customer reviews", reviews),
                Controls.section("Average barber ratings", ratings), 0.72, 16), BorderLayout.CENTER);
    }

    @Override void refresh() {
        load(this::readReviews, result -> {
            reviews.setRows(result.reviews);
            ratings.setRows(result.ratings);
            details.setEnabled(false);
            filter();
        });
    }

    private void filter() {
        String value = search.getText().strip().toLowerCase(java.util.Locale.ENGLISH);
        reviews.filter(row -> (row.appointment.customer() + " " + row.appointment.barber() + " "
                + row.appointment.service() + " " + java.util.Objects.toString(row.review.comments(), ""))
                .toLowerCase(java.util.Locale.ENGLISH).contains(value));
    }

    private Snapshot readReviews() {
        Map<Integer, ScheduleEntry> appointments = data.reports.schedule(DateRange.allTime()).stream()
                .collect(Collectors.toMap(row -> row.appointment().id(), Function.identity()));
        var entries = data.reviews.list().stream().filter(review -> appointments.containsKey(review.appointmentId()))
                .map(review -> new ReviewRow(review, appointments.get(review.appointmentId())))
                .sorted(Comparator.comparing((ReviewRow row) -> row.appointment.start()).reversed()).toList();
        return new Snapshot(entries, data.reports.averageBarberRatings(DateRange.allTime()));
    }

    private void showReview(ReviewRow row) {
        RecordDialog.show(window, "Review #" + row.review.id(), List.of(
                new Field("Customer", row.appointment.customer()), new Field("Barber", row.appointment.barber()),
                new Field("Service", row.appointment.service()), new Field("Appointment", "#" + row.review.appointmentId()),
                new Field("Start", Format.DATE_TIME.format(row.appointment.start())),
                new Field("Rating", row.review.rating() + " / 10")),
                row.review.comments() == null || row.review.comments().isBlank() ? "No comments." : row.review.comments());
    }
}
