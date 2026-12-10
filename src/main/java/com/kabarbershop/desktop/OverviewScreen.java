package com.kabarbershop.desktop;

import com.kabarbershop.database.ReportingDao.BarberWorkload;
import com.kabarbershop.database.ReportingDao.RevenueTotals;
import com.kabarbershop.database.ReportingDao.ScheduleEntry;
import com.kabarbershop.model.AppointmentStatus;
import com.kabarbershop.model.DateRange;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

import static com.kabarbershop.desktop.DataTable.*;

final class OverviewScreen extends Screen {
    private record Snapshot(List<ScheduleEntry> schedule, List<ScheduleEntry> recent,
                            Map<AppointmentStatus, Long> counts, RevenueTotals totals,
                            List<BarberWorkload> workload) {}

    private final JTextField date = Controls.input("Schedule date", 10);
    private LocalDate day;
    private final JLabel scope = Theme.muted("");
    private final JLabel upcoming = Controls.metric("Upcoming");
    private final JLabel completed = Controls.metric("Completed");
    private final JLabel canceled = Controls.metric("Canceled");
    private final JLabel missed = Controls.metric("Not attended");
    private final JLabel sales = Controls.metric("Completed sales");
    private final JLabel commission = Controls.metric("Commissions");
    private final DataTable<ScheduleEntry> schedule = new DataTable<>("Daily schedule",
            col("Time", 72, row -> Format.TIME.format(row.start())),
            col("Customer", 136, ScheduleEntry::customer), col("Barber", 127, ScheduleEntry::barber),
            col("Service", 154, ScheduleEntry::service), col("Status", 98, row -> row.appointment().status()));
    private final DataTable<BarberWorkload> workload = new DataTable<>("Daily barber workload",
            col("Barber", 128, BarberWorkload::barber), num("Booked", 65, BarberWorkload::total),
            num("Completed", 84, BarberWorkload::completed));
    private final DataTable<ScheduleEntry> recent = new DataTable<>("Recent appointments",
            time("Start", 160, ScheduleEntry::start), col("Customer", 144, ScheduleEntry::customer),
            col("Barber", 132, ScheduleEntry::barber), col("Service", 169, ScheduleEntry::service),
            col("Status", 116, row -> row.appointment().status()), money("Price", 95, row -> row.appointment().price()));

    OverviewScreen(DesktopWindow window) {
        super(window);
        day = window.shopNow().toLocalDate();
        date.setText(day.toString());
        date.setToolTipText("YYYY-MM-DD in shop time");
        date.addActionListener(event -> applyDate());
        addControls(Controls.rows(Controls.toolbar(Controls.field("Schedule date", date),
                Theme.button("Show date", Glyph.CALENDAR, false, this::applyDate),
                Theme.button("Today", null, false, () -> {
                    date.setText(window.shopNow().toLocalDate().toString());
                    applyDate();
                })),
                Controls.toolbar(
                        Theme.button("New appointment", null, true, () -> new BookingDialog(window).open()),
                        Theme.button("Add customer", null, false, () -> CatalogDialogs.customer(window, null)),
                        Theme.button("Add availability", null, false, () -> AvailabilityDialog.open(window, null, null)))));
        schedule.setEmptyMessage("No appointments on this date.");
        workload.setEmptyMessage("No barber activity on this date.");
        recent.setEmptyMessage("No appointments on record.");
        schedule.onOpen(row -> AppointmentsScreen.showDetails(window, row));
        recent.onOpen(row -> AppointmentsScreen.showDetails(window, row));
        JPanel center = Theme.clear(new BorderLayout(0, 14));
        JPanel figures = Theme.clear(new BorderLayout(0, 5));
        figures.add(scope, BorderLayout.NORTH);
        figures.add(Controls.summary(upcoming, completed, canceled, missed, sales, commission), BorderLayout.SOUTH);
        center.add(figures, BorderLayout.NORTH);
        JPanel daily = Controls.split(Controls.section("Daily schedule", schedule),
                Controls.section("Barber workload", workload), 0.68, 15);
        JPanel tables = Controls.stack(daily, Controls.section("Recent appointments · all dates", recent), 0.57, 13);
        center.add(tables, BorderLayout.CENTER);
        body.add(center, BorderLayout.CENTER);
    }

    private void applyDate() {
        try {
            day = Controls.day(date);
        } catch (IllegalArgumentException error) {
            error(error.getMessage());
            return;
        }
        error("");
        refresh();
    }

    @Override
    void refresh() {
        LocalDate requested = day;
        DateRange range = DateRange.day(requested);
        load(() -> new Snapshot(data.reports.dailySchedule(requested),
                        data.reports.recentSchedule(8),
                        data.reports.statusCounts(range), data.reports.revenueTotals(range), data.reports.barberWorkload(range)),
                result -> {
                    scope.setText("Daily figures · " + Format.DATE.format(requested));
                    upcoming.setText(result.counts.get(AppointmentStatus.UPCOMING).toString());
                    completed.setText(result.counts.get(AppointmentStatus.COMPLETED).toString());
                    canceled.setText(result.counts.get(AppointmentStatus.CANCELED).toString());
                    missed.setText(result.counts.get(AppointmentStatus.NOT_ATTENDED).toString());
                    sales.setText(Format.money(result.totals.revenue()));
                    commission.setText(Format.money(result.totals.commission()));
                    schedule.setRows(result.schedule);
                    workload.setRows(result.workload);
                    recent.setRows(result.recent);
                });
    }
}
