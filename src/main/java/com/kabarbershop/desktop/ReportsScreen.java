package com.kabarbershop.desktop;

import com.kabarbershop.database.ReportingDao.RevenueBreakdown;
import com.kabarbershop.database.ReportingDao.RevenueTotals;
import com.kabarbershop.model.AppointmentStatus;
import com.kabarbershop.model.DateRange;
import java.awt.BorderLayout;
import java.awt.Font;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import javax.swing.JComboBox;
import javax.swing.JLabel;

import static com.kabarbershop.desktop.DataTable.*;

final class ReportsScreen extends Screen {
    private enum Group {
        BARBER("By barber"), SERVICE("By service"), BOTH("By barber and service");

        final String label;
        Group(String label) { this.label = label; }
        @Override public String toString() { return label; }

        boolean includes(RevenueBreakdown row) {
            return switch (this) {
                case BARBER -> row.barberId() != null && row.serviceId() == null;
                case SERVICE -> row.barberId() == null && row.serviceId() != null;
                case BOTH -> row.barberId() != null && row.serviceId() != null;
            };
        }

        String nameOf(RevenueBreakdown row) {
            return switch (this) {
                case BARBER -> row.barber();
                case SERVICE -> row.service();
                case BOTH -> row.barber() + " · " + row.service();
            };
        }
    }

    private record BreakdownRow(String name, RevenueTotals totals) {}
    private record StatusCount(AppointmentStatus status, long count) {}
    private record Snapshot(RevenueTotals totals, List<RevenueBreakdown> breakdown, Map<AppointmentStatus, Long> counts) {}

    private final javax.swing.JTextField search = Controls.input("Search breakdown", 15);
    private final Controls.Range dates;
    private final JComboBox<Group> group = new JComboBox<>(Group.values());
    private final JLabel rangeLabel = Theme.label("All time", 14, Font.BOLD, Theme.OLIVE);
    private final JLabel revenue = Controls.metric("Completed revenue");
    private final JLabel commission = Controls.metric("Barber commissions");
    private final JLabel net = Controls.metric("Net shop revenue");
    private final JLabel completed = Controls.metric("Completed appointments");
    private final DataTable<BreakdownRow> breakdown = new DataTable<>("Revenue breakdown",
            col("Group", 210, BreakdownRow::name),
            num("Visits", 75, row -> row.totals.completed()), money("Revenue", 102, row -> row.totals.revenue()),
            money("Commission", 110, row -> row.totals.commission()), money("Net", 102, row -> row.totals.netRevenue()));
    private final DataTable<StatusCount> statuses = new DataTable<>("Appointment counts by status",
            col("Status", 130, StatusCount::status), num("Count", 72, StatusCount::count));
    private List<RevenueBreakdown> snapshot = List.of();

    ReportsScreen(DesktopWindow window) {
        super(window);
        dates = new Controls.Range(() -> window.shopNow().toLocalDate());
        addControls(dates.toolbar(this::error, this::refresh));
        breakdown.setEmptyMessage("No completed appointments in this period.");
        Theme.combo(group);
        group.setName("Revenue grouping");
        group.getAccessibleContext().setAccessibleName("Revenue grouping");
        group.addActionListener(event -> showBreakdown());
        Controls.onText(search, this::filterBreakdown);

        var left = Theme.clear(new BorderLayout(0, 7));
        var heading = Theme.clear(new BorderLayout(0, 5));
        heading.add(Theme.label("Revenue breakdown", 16, Font.BOLD, Theme.CHARCOAL), BorderLayout.WEST);
        heading.add(group, BorderLayout.EAST);
        heading.add(Controls.toolbar(Controls.search("Filter rows", search),
                Theme.muted("Totals cover the date range.")), BorderLayout.SOUTH);
        left.add(heading, BorderLayout.NORTH);
        left.add(breakdown, BorderLayout.CENTER);
        var center = Theme.clear(new BorderLayout(0, 14));
        var metrics = Theme.clear(new BorderLayout(0, 7));
        metrics.add(rangeLabel, BorderLayout.NORTH);
        metrics.add(Controls.summary(revenue, commission, net, completed), BorderLayout.CENTER);
        center.add(metrics, BorderLayout.NORTH);
        center.add(Controls.split(left, Controls.section("Appointment statuses", statuses), 0.73, 16), BorderLayout.CENTER);
        body.add(center, BorderLayout.CENTER);
    }

    @Override void refresh() {
        DateRange range = dates.active();
        load(() -> new Snapshot(data.reports.revenueTotals(range), data.reports.revenueBreakdown(range),
                data.reports.statusCounts(range)), result -> {
            rangeLabel.setText(range.startInclusive() == null ? "All time"
                    : Format.DATE.format(range.startInclusive()) + " – " + Format.DATE.format(range.endExclusive().minusDays(1)));
            revenue.setText(Format.money(result.totals.revenue()));
            commission.setText(Format.money(result.totals.commission()));
            net.setText(Format.money(result.totals.netRevenue()));
            completed.setText(Long.toString(result.totals.completed()));
            statuses.setRows(Arrays.stream(AppointmentStatus.values())
                    .map(status -> new StatusCount(status, result.counts.get(status))).toList());
            snapshot = result.breakdown;
            showBreakdown();
        });
    }

    private void filterBreakdown() {
        Group mode = (Group) group.getSelectedItem();
        breakdown.setEmptyMessage(snapshot.stream().noneMatch(mode::includes)
                ? "No completed appointments in this period." : "No breakdown rows match the search.");
        breakdown.filter(row -> Controls.matches(search, row.name()));
    }

    private void showBreakdown() {
        Group mode = (Group) group.getSelectedItem();
        breakdown.setRows(snapshot.stream().filter(mode::includes)
                .map(row -> new BreakdownRow(mode.nameOf(row), row.totals())).toList());
        filterBreakdown();
    }
}
