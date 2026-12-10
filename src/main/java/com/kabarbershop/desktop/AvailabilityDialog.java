package com.kabarbershop.desktop;

import com.kabarbershop.model.Availability;
import com.kabarbershop.model.Barber;
import java.util.List;

final class AvailabilityDialog {
    private AvailabilityDialog() {}

    static void open(DesktopWindow window, Availability current, Barber barber) {
        var dialog = new EditDialog(window, current == null ? "Add availability" : "Edit availability", "Save");
        var barbers = dialog.choice("Barber", barber == null ? List.<Barber>of() : List.of(barber),
                ShopData::barberName, barber == null ? "Choose a barber" : null);
        barbers.setEnabled(current == null);
        if (current == null) {
            dialog.fetch(window.data.barbers::list, rows -> {
                EditDialog.choices(barbers, rows, ShopData::barberName, "Choose a barber");
                if (barber != null) {
                    for (int i = 1; i < barbers.getItemCount(); i++) {
                        if (barbers.getItemAt(i).item().id() == barber.id()) {
                            barbers.setSelectedIndex(i);
                            break;
                        }
                    }
                }
            });
        }
        var start = dialog.text("Starts", current == null ? "" : FormActions.timeText(current.start()));
        var end = dialog.text("Ends", current == null ? "" : FormActions.timeText(current.end()));
        dialog.hint("Use YYYY-MM-DD HH:mm in Asia/Hebron shop time. Seconds are optional.");
        dialog.open(() -> {
            var from = FormActions.time(start.getText(), "Start time");
            var to = FormActions.time(end.getText(), "End time");
            if (!from.isBefore(to)) {
                throw new IllegalArgumentException("The window must start before it ends.");
            }
            if (current == null) {
                Barber selected = EditDialog.require(EditDialog.selected(barbers), "Choose a barber.");
                return () -> window.data.scheduler.createAvailability(selected.id(), from, to);
            }
            return () -> window.data.scheduler.updateAvailability(current.id(), from, to);
        });
    }
}
