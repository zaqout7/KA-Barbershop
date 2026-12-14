package com.kabarbershop.desktop;

import com.kabarbershop.database.SchedulingService.Window;
import com.kabarbershop.model.Availability;
import com.kabarbershop.model.Barber;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.JCheckBox;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;

final class AvailabilityDialog {
    private static final List<Integer> COMMON = List.of(15, 20, 25, 30, 45, 60, 90, 120);
    private record Preview(Barber barber, List<Window> slots) {}

    private AvailabilityDialog() {}

    static void open(DesktopWindow window, Availability current, Barber barber) {
        LocalDateTime initial = current == null ? window.shopNow().truncatedTo(ChronoUnit.SECONDS) : current.start();
        open(window, current, barber, initial, current == null ? initial.plusMinutes(30) : current.end());
    }

    static void open(DesktopWindow window, Availability current, Barber barber,
                     LocalDateTime initial, LocalDateTime initialEnd) {
        var dialog = new EditDialog(window, current == null ? "Add availability" : "Edit availability", "Save");
        var barbers = dialog.choice("Barber", barber == null ? List.<Barber>of() : List.of(barber),
                ShopData::barberName, barber == null ? "Choose a barber" : null);
        barbers.setEnabled(current == null);
        if (current == null) {
            dialog.fetch(window.data.barbers::list, rows -> {
                EditDialog.choices(barbers, rows, ShopData::barberName, "Choose a barber");
                if (barber != null) {
                    int index = rows.indexOf(barber);
                    if (index >= 0) barbers.setSelectedIndex(index + 1);
                }
            });
        }

        var start = new AvailabilityDateTime("Starts", initial);
        var end = new AvailabilityDateTime("Ends", initialEnd);
        dialog.field("Starts", start);
        dialog.field("Ends", end);

        var lengths = new ArrayList<>(COMMON);
        lengths.add(0);
        long initialMinutes = Duration.between(initial, initialEnd).toMinutes();
        int initialDuration = (int) Math.clamp(initialMinutes, 1, 1440);
        var duration = dialog.choice("Slot duration", lengths,
                minutes -> minutes == 0 ? "Custom" : minutes + " minutes", null);
        duration.setSelectedIndex(lengths.indexOf(COMMON.contains(initialDuration) ? initialDuration : 0));
        var custom = new JSpinner(new SpinnerNumberModel(initialDuration, 1, 1440, 1));
        ((JSpinner.DefaultEditor) custom.getEditor()).getTextField().setName("Custom minutes");
        dialog.field("Custom minutes", custom);
        dialog.fieldVisible(custom, EditDialog.selected(duration) == 0);

        var batch = new JCheckBox("Create a batch from working hours");
        batch.setOpaque(false);
        var preview = new JTextArea(6, 34);
        preview.setName("Batch preview");
        preview.setEditable(false);
        var previewScroll = new JScrollPane(preview);
        var reviewed = new Preview[1];
        var previewButton = Theme.button("Preview slots", null, false, () -> {
            try {
                Barber selected = selectedBarber(barbers);
                LocalDateTime from = start.committed();
                LocalDateTime to = end.committed();
                List<Window> slots = buildBatch(from, to, minutes(duration, custom));
                reviewed[0] = new Preview(selected, slots);
                preview.setText(slots.stream().map(slot -> FormActions.timeText(slot.start()) + " – "
                        + FormActions.timeText(slot.end())).collect(Collectors.joining("\n")));
                preview.setCaretPosition(0);
                Duration leftover = Duration.between(slots.getLast().end(), to);
                dialog.hint((slots.size() == 1 ? "1 slot. " : slots.size() + " slots. ")
                        + (leftover.isZero() ? "No leftover time."
                        : "Unused time from " + FormActions.timeText(slots.getLast().end()) + " to " + FormActions.timeText(to) + "."));
                dialog.valid(true);
            } catch (IllegalArgumentException error) {
                dialog.hint(error.getMessage());
                dialog.valid(false);
            }
        });

        if (current == null) {
            dialog.field("Mode", batch);
            dialog.field("Generated slots", previewScroll);
            dialog.fieldVisible(previewScroll, false);
            dialog.extra(previewButton);
            previewButton.setVisible(false);
        }

        Runnable invalidate = () -> {
            if (batch.isSelected()) {
                reviewed[0] = null;
                preview.setText("");
                dialog.valid(false);
            }
        };
        Runnable recalculate = () -> {
            invalidate.run();
            if (!batch.isSelected()) {
                int preset = EditDialog.selected(duration);
                end.set(start.value().plusMinutes(preset == 0 ? (Integer) custom.getValue() : preset));
            }
        };
        start.onChange(recalculate);
        end.onChange(invalidate);
        barbers.addActionListener(event -> invalidate.run());
        custom.addChangeListener(event -> recalculate.run());
        duration.addActionListener(event -> {
            dialog.fieldVisible(custom, EditDialog.selected(duration) == 0);
            recalculate.run();
            if (dialog.isShowing()) dialog.pack();
        });
        batch.addActionListener(event -> {
            dialog.fieldVisible(previewScroll, batch.isSelected());
            previewButton.setVisible(batch.isSelected());
            dialog.hint(batch.isSelected() ? "Set working hours, then preview the full slots. Leftover time stays unused."
                    : "Starts and Ends use Asia/Hebron shop time.");
            dialog.valid(!batch.isSelected());
            invalidate.run();
            dialog.pack();
        });

        dialog.hint("Starts and Ends use Asia/Hebron shop time. Ends can be adjusted directly.");
        dialog.open(() -> {
            LocalDateTime from = start.committed();
            LocalDateTime to = end.committed();
            if (!from.isBefore(to)) throw new IllegalArgumentException("The window must start before it ends.");
            if (current != null) return () -> window.data.scheduler.updateAvailability(current, from, to);
            Barber selected = selectedBarber(barbers);
            List<Window> slots = batch.isSelected() ? buildBatch(from, to, minutes(duration, custom))
                    : List.of(new Window(from, to));
            if (batch.isSelected() && !new Preview(selected, slots).equals(reviewed[0])) {
                throw new IllegalArgumentException("Preview the updated working hours before saving.");
            }
            return () -> window.data.scheduler.createAvailabilityBatch(selected, slots);
        });
    }

    private static Barber selectedBarber(javax.swing.JComboBox<EditDialog.Option<Barber>> choices) {
        return EditDialog.require(EditDialog.selected(choices), "Choose a barber.");
    }

    private static int minutes(javax.swing.JComboBox<EditDialog.Option<Integer>> choices, JSpinner custom) {
        int selected = EditDialog.selected(choices);
        if (selected != 0) return selected;
        try {
            custom.commitEdit();
        } catch (java.text.ParseException error) {
            throw new IllegalArgumentException("Enter a custom duration between 1 and 1,440 minutes.");
        }
        return (Integer) custom.getValue();
    }

    static List<Window> buildBatch(LocalDateTime from, LocalDateTime to, int minutes) {
        long count = Duration.between(from, to).toMinutes() / minutes;
        if (count < 1) throw new IllegalArgumentException("The working hours must fit at least one full slot.");
        if (count > 500) throw new IllegalArgumentException("Preview up to 500 slots per batch. Shorten the working hours.");
        List<Window> result = new ArrayList<>((int) count);
        for (int i = 0; i < count; i++) {
            LocalDateTime start = from.plusMinutes((long) i * minutes);
            result.add(new Window(start, start.plusMinutes(minutes)));
        }
        return List.copyOf(result);
    }
}
