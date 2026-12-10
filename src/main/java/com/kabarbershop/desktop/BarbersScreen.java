package com.kabarbershop.desktop;

import com.kabarbershop.database.BarberServiceDao.Offering;
import com.kabarbershop.database.ReportingDao.BarberCommission;
import com.kabarbershop.database.ReportingDao.BarberWorkload;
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
    private Snapshot snapshot;
    private long detailRequest;

    BarbersScreen(DesktopWindow window) {
        super(window);
        directory.setEmptyMessage("No barbers on record.");
        directory.onSelection(this::showBarber);
        var right = Theme.clear(new BorderLayout(0, 12));
        var top = Theme.clear(new BorderLayout(0, 7));
        top.add(selection, BorderLayout.NORTH);
        top.add(Controls.summary(booked, completed, commissions), BorderLayout.CENTER);
        right.add(top, BorderLayout.NORTH);
        right.add(Controls.section("Assigned services", offerings), BorderLayout.CENTER);
        body.add(Controls.split(Controls.section("Barber records", directory), right, 0.32, 16), BorderLayout.CENTER);
    }

    private void showBarber(Barber barber) {
        long current = ++detailRequest;
        offerings.setRows(List.of());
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
        detail(() -> data.offerings.byBarber(barber.id()), rows -> {
            if (current == detailRequest) {
                offerings.setEmptyMessage("No services assigned to this barber.");
                offerings.setRows(rows);
            }
        }, message -> {
            if (current == detailRequest) {
                offerings.setEmptyMessage(message);
            }
        });
    }

    @Override void refresh() {
        load(() -> new Snapshot(data.barbers.list(), data.reports.barberWorkload(DateRange.allTime()),
                        data.reports.commissionsByBarber(DateRange.allTime())), result -> {
            snapshot = result;
            directory.setRows(result.barbers);
            showBarber(null);
            directory.selectFirst();
        });
    }
}
