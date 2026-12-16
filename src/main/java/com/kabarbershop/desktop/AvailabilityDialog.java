package com.kabarbershop.desktop;

import com.kabarbershop.database.SchedulingService.Window;
import com.kabarbershop.model.Availability;
import com.kabarbershop.model.Barber;
import java.awt.GridLayout;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import javax.swing.JCheckBox;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

final class AvailabilityDialog {
    private static final List<Integer> COMMON = List.of(15, 20, 25, 30, 45, 60, 90, 120);
    private static final int MAX_SLOTS = 500;
    private static final String SHOP_TIME = "Starts and Ends use Asia/Hebron shop time. Ends can be adjusted directly.";

    private enum WorkingDays {
        INTERVAL("Selected interval"), TODAY("Today"), THIS_WEEK("This week"),
        NEXT_WEEK("Next week"), CUSTOM("Custom range");

        final String label;
        WorkingDays(String label) { this.label = label; }
    }

    private record Batch(List<Window> windows, int days, Duration unused, boolean overnight) {
        String summary() {
            String slots = windows.size() == 1 ? "1 slot" : windows.size() + " slots";
            String dates = days == 1 ? "1 day" : days + " days";
            String remainder = unused.isZero() ? "No unused time." : "Unused time: " + unused.toMinutes()
                    + " min" + (unused.toSecondsPart() > 0 ? " " + unused.toSecondsPart() + " sec" : "") + ".";
            return slots + (days == 0 ? ". " : " across " + dates + ". ")
                    + remainder + (overnight ? " Ends the following day." : "");
        }
    }

    private AvailabilityDialog() {}

    static LocalDateTime nextMinute(LocalDateTime now) {
        LocalDateTime minute = now.truncatedTo(ChronoUnit.MINUTES);
        return now.equals(minute) ? minute : minute.plusMinutes(1);
    }

    static void open(DesktopWindow window, Availability current, Barber barber) {
        LocalDateTime initial = current == null ? nextMinute(window.shopNow()) : current.start();
        open(window, current, barber, initial, current == null ? initial.plusMinutes(30) : current.end());
    }

    static void open(DesktopWindow window, Availability current, Barber barber,
                     LocalDateTime initial, LocalDateTime initialEnd) {
        var dialog = new EditDialog(window, current == null ? "Add availability" : "Edit availability", "Save");
        var barbers = new SearchableChoice<>(dialog, "Barber", ShopData::barberName, "Choose a barber", true);
        if (barber != null) barbers.rows(List.of(barber), "Choose a barber", barber);
        barbers.enabled(current == null);
        if (current == null) {
            dialog.fetch(window.data.barbers::list, rows -> barbers.rows(rows, "Choose a barber",
                    rows.stream().filter(item -> barber != null && item.id() == barber.id()).findFirst().orElse(null)));
        }

        java.util.function.Supplier<LocalDate> shopDate = () -> window.shopNow().toLocalDate();
        var start = new AvailabilityDateTime("Starts", initial, shopDate);
        var end = new AvailabilityDateTime("Ends", initialEnd, shopDate);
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
        if (current == null) dialog.field("Mode", batch);
        var period = dialog.choice("Working days", List.of(WorkingDays.values()), day -> day.label, null);
        dialog.fieldVisible(period, false);
        var first = ShopInput.date("First working date", initial.toLocalDate(), shopDate, 10);
        var last = ShopInput.date("Last working date", initial.toLocalDate(), shopDate, 10);
        var dates = Theme.clear(new GridLayout(1, 2, 6, 0));
        dates.add(first);
        dates.add(last);
        dialog.field("From / through", dates);
        dialog.fieldVisible(dates, false);
        var weekdays = Theme.clear(new GridLayout(1, 7, 3, 0));
        var days = EnumSet.allOf(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            var name = day.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH);
            var toggle = new JCheckBox(name, true);
            toggle.setOpaque(false);
            toggle.setName("Working " + name);
            weekdays.add(toggle);
        }
        dialog.field("Days to include", weekdays);
        dialog.fieldVisible(weekdays, false);

        java.util.function.Function<Boolean, Batch> build = commit -> {
            int preset = EditDialog.selected(duration);
            int minuteCount = preset != 0 ? preset : commit ? customMinutes(custom) : (Integer) custom.getValue();
            LocalDateTime from = commit ? start.committed() : start.value();
            LocalDateTime to = commit ? end.committed() : end.value();
            WorkingDays selected = EditDialog.selected(period);
            if (selected == WorkingDays.INTERVAL) {
                var slots = buildBatch(from, to, minuteCount);
                return new Batch(slots, 0, Duration.between(slots.getLast().end(), to), false);
            }
            LocalDate today = window.shopNow().toLocalDate();
            LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            LocalDate firstDate = switch (selected) {
                case TODAY -> today;
                case THIS_WEEK -> monday;
                case NEXT_WEEK -> monday.plusWeeks(1);
                case CUSTOM -> commit ? first.normalize() : first.read();
                case INTERVAL -> throw new IllegalStateException();
            };
            LocalDate lastDate = switch (selected) {
                case TODAY -> today;
                case THIS_WEEK, NEXT_WEEK -> firstDate.plusDays(6);
                case CUSTOM -> commit ? last.normalize() : last.read();
                case INTERVAL -> throw new IllegalStateException();
            };
            var included = selected == WorkingDays.TODAY ? EnumSet.of(today.getDayOfWeek()) : days;
            return buildWorkingDays(firstDate, lastDate, included, from.toLocalTime(), to.toLocalTime(), minuteCount);
        };

        Runnable summarize = () -> {
            if (!batch.isSelected()) {
                dialog.hint(SHOP_TIME);
                dialog.valid(current != null || barbers.selected() != null);
                return;
            }
            try {
                dialog.hint(build.apply(false).summary());
                dialog.valid(barbers.selected() != null);
            } catch (IllegalArgumentException error) {
                dialog.hint(error.getMessage());
                dialog.valid(false);
            }
        };
        for (int i = 0; i < weekdays.getComponentCount(); i++) {
            DayOfWeek day = DayOfWeek.of(i + 1);
            var toggle = (JCheckBox) weekdays.getComponent(i);
            toggle.addActionListener(event -> {
                if (toggle.isSelected()) days.add(day);
                else days.remove(day);
                summarize.run();
            });
        }

        Runnable updateMode = () -> {
            WorkingDays selected = EditDialog.selected(period);
            boolean repeating = batch.isSelected() && selected != WorkingDays.INTERVAL;
            start.dateVisible(!repeating);
            end.dateVisible(!repeating);
            dialog.fieldVisible(period, batch.isSelected());
            dialog.fieldVisible(dates, repeating && selected == WorkingDays.CUSTOM);
            dialog.fieldVisible(weekdays, repeating && selected != WorkingDays.TODAY);
            summarize.run();
            if (dialog.isShowing()) dialog.pack();
        };
        var lastStart = new LocalDateTime[]{initial};
        Runnable recalculate = () -> {
            try {
                var from = start.value();
                if (!batch.isSelected()) {
                    int preset = EditDialog.selected(duration);
                    end.set(from.plusMinutes(preset == 0 ? (Integer) custom.getValue() : preset));
                }
                lastStart[0] = from;
                summarize.run();
            } catch (IllegalArgumentException invalid) {
                dialog.hint(invalid.getMessage());
            }
        };
        start.onChange(() -> {
            try {
                if (!start.value().equals(lastStart[0])) recalculate.run();
            } catch (IllegalArgumentException invalid) {
                dialog.hint(invalid.getMessage());
            }
        });
        end.onChange(summarize);
        barbers.onChange(summarize);
        first.onEdit(summarize);
        last.onEdit(summarize);
        custom.addChangeListener(event -> recalculate.run());
        duration.addActionListener(event -> {
            dialog.fieldVisible(custom, EditDialog.selected(duration) == 0);
            recalculate.run();
            if (dialog.isShowing()) dialog.pack();
        });
        batch.addActionListener(event -> updateMode.run());
        period.addActionListener(event -> updateMode.run());

        summarize.run();
        dialog.open(() -> {
            if (batch.isSelected()) {
                Barber selected = EditDialog.require(barbers.selected(), "Choose a barber.");
                List<Window> slots = build.apply(true).windows();
                return () -> window.data.scheduler.createAvailabilityBatch(selected, slots);
            }

            LocalDateTime from = start.committed();
            LocalDateTime to = end.committed();
            if (!from.isBefore(to)) throw new IllegalArgumentException("The window must start before it ends.");
            if (current != null) return () -> window.data.scheduler.updateAvailability(current, from, to);
            Barber selected = EditDialog.require(barbers.selected(), "Choose a barber.");
            return () -> window.data.scheduler.createAvailabilityBatch(selected, List.of(new Window(from, to)));
        });
    }

    private static int customMinutes(JSpinner custom) {
        try {
            custom.commitEdit();
        } catch (java.text.ParseException error) {
            throw new IllegalArgumentException("Enter a custom duration between 1 and 1,440 minutes.");
        }
        return (Integer) custom.getValue();
    }

    private static Batch buildWorkingDays(LocalDate first, LocalDate last, EnumSet<DayOfWeek> days,
                                          LocalTime start, LocalTime end, int minutes) {
        if (first.isAfter(last)) throw new IllegalArgumentException("The last working date must be on or after the first.");
        if (days.isEmpty()) throw new IllegalArgumentException("Choose at least one day to include.");
        if (start.equals(end)) throw new IllegalArgumentException("Working hours must have different start and end times.");
        boolean overnight = end.isBefore(start);
        List<Window> slots = new ArrayList<>();
        int count = 0;
        Duration unused = Duration.ZERO;
        for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
            if (!days.contains(day.getDayOfWeek())) continue;
            var to = (overnight ? day.plusDays(1) : day).atTime(end);
            var daily = buildBatch(day.atTime(start), to, minutes);
            if (slots.size() + daily.size() > MAX_SLOTS) throw tooManySlots();
            slots.addAll(daily);
            unused = unused.plus(Duration.between(daily.getLast().end(), to));
            count++;
        }
        if (count == 0) throw new IllegalArgumentException("No selected weekdays fall in this date range.");
        return new Batch(List.copyOf(slots), count, unused, overnight);
    }

    static List<Window> buildBatch(LocalDateTime from, LocalDateTime to, int minutes) {
        long count = Duration.between(from, to).toMinutes() / minutes;
        if (count < 1) throw new IllegalArgumentException("The working hours must fit at least one full slot.");
        if (count > MAX_SLOTS) throw tooManySlots();
        List<Window> result = new ArrayList<>((int) count);
        for (int i = 0; i < count; i++) {
            LocalDateTime start = from.plusMinutes((long) i * minutes);
            result.add(new Window(start, start.plusMinutes(minutes)));
        }
        return List.copyOf(result);
    }

    private static IllegalArgumentException tooManySlots() {
        return new IllegalArgumentException("Up to 500 slots can be saved at once. Shorten the date range or working hours.");
    }
}
