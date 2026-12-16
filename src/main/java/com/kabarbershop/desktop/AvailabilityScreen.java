package com.kabarbershop.desktop;

import com.kabarbershop.model.Availability;
import com.kabarbershop.model.Barber;
import com.kabarbershop.model.DateRange;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.JComboBox;

import static com.kabarbershop.desktop.DataTable.*;

final class AvailabilityScreen extends Screen {
    private record BarberChoice(Barber barber) {
        @Override public String toString() {
            return barber == null ? "All barbers" : ShopData.barberName(barber);
        }
    }
    private record Slot(Barber barber, Availability availability, Occupancy occupancy) {
        String barberName() { return ShopData.barberName(barber); }
    }
    private record Snapshot(List<Barber> barbers, List<Slot> slots) {}

    private final javax.swing.JTextField search = Controls.input("Search availability", 14);
    private final JComboBox<BarberChoice> barber = new JComboBox<>();
    private final Controls.Range dates;
    private final DataTable<Slot> slots = new DataTable<>("Availability windows",
            col("Barber", 148, Slot::barberName), time("Starts", 165, row -> row.availability.start()),
            time("Ends", 165, row -> row.availability.end()),
            num("Minutes", 102, row -> java.time.Duration.between(row.availability.start(), row.availability.end()).toMinutes()),
            col("Occupancy", 126, Slot::occupancy));
    private boolean populating;

    AvailabilityScreen(DesktopWindow window) {
        super(window);
        dates = new Controls.Range(() -> window.shopNow().toLocalDate());
        barber.addItem(new BarberChoice(null));
        Theme.combo(barber);
        barber.setName("Availability barber");
        barber.getAccessibleContext().setAccessibleName("Availability barber");
        barber.addActionListener(event -> {
            if (!populating) {
                refresh();
            }
        });
        addControls(Controls.rows(Controls.toolbar(
                Theme.button("Working hours", null, true, () -> {
                    BarberChoice current = (BarberChoice) barber.getSelectedItem();
                    WorkingHoursDialog.open(window, current == null ? null : current.barber);
                }),
                Theme.button("Add availability", null, false, () -> {
                    BarberChoice current = (BarberChoice) barber.getSelectedItem();
                    AvailabilityDialog.open(window, null, current == null ? null : current.barber);
                }),
                FormActions.selection("Edit availability", slots, row -> true,
                        row -> AvailabilityDialog.open(window, row.availability, row.barber)),
                FormActions.selection("Delete availability", slots, row -> true, row ->
                        EditDialog.confirm(window, "Delete availability", "Delete this window for "
                                + row.barberName() + "? Windows referenced by appointment history are protected.",
                                "Delete availability", () -> data.scheduler.deleteAvailability(row.availability)))),
                dates.toolbar(this::error, this::refresh, Controls.field("Barber", barber)),
                Controls.toolbar(Controls.search("Search", search))));
        slots.setEmptyMessage("No availability windows match this selection.");
        Controls.onText(search, this::filter);
        body.add(slots, BorderLayout.CENTER);
    }

    @Override void refresh() {
        BarberChoice selected = (BarberChoice) barber.getSelectedItem();
        Integer id = selected == null || selected.barber == null ? null : selected.barber.id();
        DateRange range = dates.active();
        load(() -> loadSlots(id, range), result -> {
            populating = true;
            try {
                barber.removeAllItems();
                barber.addItem(new BarberChoice(null));
                for (Barber row : result.barbers) {
                    var choice = new BarberChoice(row);
                    barber.addItem(choice);
                    if (id != null && id == row.id()) {
                        barber.setSelectedItem(choice);
                    }
                }
            } finally {
                populating = false;
            }
            slots.setRows(result.slots);
            filter();
        });
    }

    private void filter() {
        slots.filter(row -> Controls.matches(search, row.barberName() + " "
                + FormActions.timeText(row.availability.start()) + " "
                + FormActions.timeText(row.availability.end()) + " " + row.occupancy));
    }

    private Snapshot loadSlots(Integer id, DateRange range) {
        List<Barber> barbers = data.barbers.list();
        List<Slot> results = new ArrayList<>();
        for (Barber row : barbers) {
            if (id != null && id != row.id()) {
                continue;
            }
            var open = data.availability.byBarber(row.id(), range, true).stream()
                    .map(Availability::id).collect(Collectors.toSet());
            for (Availability slot : data.availability.byBarber(row.id(), range, false)) {
                Occupancy occupancy = open.contains(slot.id()) ? Occupancy.AVAILABLE : Occupancy.BOOKED;
                results.add(new Slot(row, slot, occupancy));
            }
        }
        results.sort(Comparator.comparing((Slot slot) -> slot.availability.start()).thenComparing(Slot::barberName));
        return new Snapshot(barbers, results);
    }
}
