package com.kabarbershop.desktop;

import com.kabarbershop.database.BarberServiceDao.Offering;
import com.kabarbershop.database.ReportingDao.BarberCommission;
import com.kabarbershop.database.ReportingDao.BarberWorkload;
import com.kabarbershop.database.ReportingDao.ScheduleEntry;
import com.kabarbershop.model.Barber;
import com.kabarbershop.model.DateRange;
import java.awt.BorderLayout;
import java.awt.Font;
import java.math.BigDecimal;
import java.util.List;
import javax.swing.JLabel;

import static com.kabarbershop.desktop.DataTable.*;

final class BarbersScreen extends Screen {
    private record Snapshot(List<Barber> barbers, List<BarberWorkload> workload, List<BarberCommission> commissions) {}

    private final JLabel selection = Theme.label("Barber activity", 16, Font.BOLD, Theme.CHARCOAL);
    private final JLabel booked = Controls.metric("All-time appointments");
    private final JLabel completed = Controls.metric("Completed");
    private final JLabel commissions = Controls.metric("Earned commission");
    private final DataTable<Barber> directory = new DataTable<>("Barber records",
            col("Barber", 158, ShopData::barberName), col("Phone", 102, Barber::phoneNumber));
    private final DataTable<Offering> offerings = new DataTable<>("Assigned services",
            col("Service", 166, Offering::serviceName), num("Minutes", 80, Offering::durationMinutes),
            money("Price", 90, row -> row.pricing().price()),
            num("Rate (%)", 90, row -> row.pricing().commissionRate().doubleValue()));
    private final DataTable<ScheduleEntry> schedule = new DataTable<>("Barber schedule",
            time("Starts", 146, ScheduleEntry::start), col("Customer", 126, ScheduleEntry::customer),
            col("Service", 138, ScheduleEntry::service), col("Status", 105, row -> row.appointment().status()));
    private final javax.swing.JTextField search = Controls.input("Search barbers", 15);
    private record Details(List<Offering> offerings, List<ScheduleEntry> schedule) {}

    private Snapshot snapshot;
    private long detailRequest;

    BarbersScreen(DesktopWindow window) {
        super(window);
        addControls(Controls.rows(Controls.toolbar(
                Theme.button("Add barber", null, true, () -> CatalogDialogs.barber(window, null)),
                FormActions.selection("Edit barber", directory, row -> true, row -> CatalogDialogs.barber(window, row)),
                FormActions.selection("Delete barber", directory, row -> true, row ->
                        EditDialog.confirm(window, "Delete barber", "Delete " + ShopData.barberName(row)
                                + "? This also removes unreferenced service assignments and availability.", "Delete barber",
                                () -> data.catalog.deleteBarber(row.id()))),
                Controls.field("Search", search)),
                Controls.toolbar(
                        FormActions.selection("Assign service", directory, row -> true, row -> CatalogDialogs.assign(window, row, null)),
                        FormActions.selection("Edit pricing", offerings, row -> true, row -> CatalogDialogs.pricing(window, row.pricing())),
                        FormActions.selection("Remove assignment", offerings, row -> true, row -> CatalogDialogs.remove(window, row.pricing())))));
        Controls.onText(search, this::filter);
        schedule.onOpen(row -> AppointmentsScreen.showDetails(window, row));
        directory.setEmptyMessage("No barbers on record.");
        directory.onSelection(this::showBarber);
        var right = Theme.clear(new BorderLayout(0, 12));
        var top = Theme.clear(new BorderLayout(0, 7));
        top.add(selection, BorderLayout.NORTH);
        top.add(Controls.summary(booked, completed, commissions), BorderLayout.CENTER);
        right.add(top, BorderLayout.NORTH);
        right.add(Controls.stack(Controls.section("Assigned services", offerings),
                Controls.section("Barber schedule · all dates", schedule), 0.46, 12), BorderLayout.CENTER);
        body.add(Controls.split(Controls.section("Barber records", directory), right, 0.32, 16), BorderLayout.CENTER);
    }

    private void showBarber(Barber barber) {
        long current = ++detailRequest;
        offerings.setRows(List.of());
        schedule.setRows(List.of());
        schedule.setEmptyMessage(barber == null ? "Select a barber." : "Loading schedule…");
        if (barber == null) {
            selection.setText("Barber activity");
            booked.setText("—");
            completed.setText("—");
            commissions.setText("—");
            offerings.setEmptyMessage("Select a barber to view assigned services.");
            return;
        }
        selection.setText("Barber activity · " + ShopData.barberName(barber));
        var load = snapshot.workload.stream().filter(row -> row.barberId() == barber.id()).findFirst();
        booked.setText(Long.toString(load.map(BarberWorkload::total).orElse(0L)));
        completed.setText(Long.toString(load.map(BarberWorkload::completed).orElse(0L)));
        BigDecimal earned = snapshot.commissions.stream().filter(row -> row.barberId() == barber.id())
                .map(BarberCommission::commission).findFirst().orElse(BigDecimal.ZERO);
        commissions.setText(Format.money(earned));
        offerings.setEmptyMessage("Loading assigned services…");
        detail(() -> new Details(data.offerings.byBarber(barber.id()),
                data.reports.schedule(DateRange.allTime()).stream()
                        .filter(row -> row.barberId() == barber.id()).toList()), result -> {
            if (current == detailRequest) {
                offerings.setEmptyMessage("No services assigned to this barber.");
                offerings.setRows(result.offerings);
                schedule.setEmptyMessage("No appointments for this barber.");
                schedule.setRows(result.schedule);
            }
        }, message -> {
            if (current == detailRequest) {
                offerings.setEmptyMessage(message);
                schedule.setEmptyMessage(message);
            }
        });
    }

    private void filter() {
        String value = search.getText().strip().toLowerCase(java.util.Locale.ENGLISH);
        directory.filter(row -> (ShopData.barberName(row) + " " + row.phoneNumber())
                .toLowerCase(java.util.Locale.ENGLISH).contains(value));
        if (directory.selected() == null) {
            directory.selectFirst();
        }
    }

    @Override void refresh() {
        var selected = directory.selected();
        load(() -> new Snapshot(data.barbers.list(), data.reports.barberWorkload(DateRange.allTime()),
                        data.reports.commissionsByBarber(DateRange.allTime())), result -> {
            snapshot = result;
            directory.setRows(result.barbers);
            showBarber(null);
            if (selected != null) {
                directory.selectMatching(row -> row.id() == selected.id());
            }
            filter();
        });
    }
}
