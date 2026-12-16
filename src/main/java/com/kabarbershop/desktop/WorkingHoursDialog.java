package com.kabarbershop.desktop;

import com.kabarbershop.database.WorkingHoursService;
import com.kabarbershop.model.Barber;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.JCheckBox;
import javax.swing.JScrollPane;

final class WorkingHoursDialog {
    private enum Period {
        TODAY("Today", 0), WEEK("Next 7 days", 6), MONTH("Next 30 days", 29), CUSTOM("Custom date range", 0);
        final String text;
        final int offset;
        Period(String text, int offset) { this.text = text; this.offset = offset; }

        static Period remembered(String value) {
            try { return Period.valueOf(value); }
            catch (IllegalArgumentException ignored) { return WEEK; }
        }
    }

    private record Hours(String label, LocalTime opens, LocalTime closes) {
        Hours(String label, int opens, int closes) { this(label, LocalTime.of(opens, 0), LocalTime.of(closes, 0)); }
    }

    private static final Hours CUSTOM = new Hours("Custom hours", null, null);
    private static final List<Hours> PRESETS = List.of(new Hours("08:00–17:00", 8, 17),
            new Hours("09:00–18:00", 9, 18), new Hours("09:00–21:00", 9, 21),
            new Hours("10:00–22:00", 10, 22), CUSTOM);

    private WorkingHoursDialog() {}

    static void open(DesktopWindow window, Barber active) {
        var prefs = WorkingHoursPreferences.load();
        var dialog = new EditDialog(window, "Working hours", "Save working hours");
        var scope = dialog.choice("Apply to", List.of("All barbers", "Selected barbers"), value -> value, null);
        scope.setSelectedIndex(active == null ? 0 : 1);
        var checks = new LinkedHashMap<Barber, JCheckBox>();
        var directory = Theme.clear(new GridLayout(0, 1, 0, 2));
        var scroll = new JScrollPane(directory);
        scroll.setPreferredSize(new Dimension(300, 110));
        dialog.field("Choose barbers", scroll);
        dialog.fieldVisible(scroll, active != null);
        var period = dialog.choice("Period", List.of(Period.values()), value -> value.text, null);
        period.setSelectedIndex(Period.remembered(prefs.period()).ordinal());
        var today = window.shopNow().toLocalDate();
        var weekStart = ShopInput.date("First working date", today, () -> window.shopNow().toLocalDate(), 9);
        var weekEnd = ShopInput.date("Last working date", today.plusDays(6), () -> window.shopNow().toLocalDate(), 9);
        var dates = Theme.clear(new GridLayout(1, 2, 5, 0));
        dates.add(weekStart);
        dates.add(weekEnd);
        dialog.field("From / through", dates);
        dialog.fieldVisible(dates, EditDialog.selected(period) == Period.CUSTOM);
        var preset = dialog.choice("Hours preset", PRESETS, Hours::label, null);
        int initialPreset = presetIndex(prefs.opens(), prefs.closes());
        preset.setSelectedIndex(initialPreset);
        var opening = ShopInput.time("Opening time", prefs.opens());
        var closing = ShopInput.time("Closing time", prefs.closes());
        dialog.field("Opening time", opening);
        dialog.field("Closing time", closing);

        var weekdays = Theme.clear(new GridLayout(1, 7, 2, 0));
        var days = EnumSet.noneOf(DayOfWeek.class);
        days.addAll(prefs.days());
        for (var day : DayOfWeek.values()) {
            var label = day.getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH);
            var toggle = check(label, days.contains(day));
            toggle.setName("Working " + label);
            weekdays.add(toggle);
        }
        dialog.field("Working days", weekdays);
        var missing = check("Only barbers with no saved availability", false);
        var automatic = check("Generate 30 days when adding a new barber", prefs.automatic());
        dialog.field("Existing schedules", missing);
        dialog.field("New barbers", automatic);
        dialog.fieldVisible(missing, false);
        dialog.fieldVisible(automatic, false);
        var preference = Theme.button("Save schedule preference", null, false, () -> {
            boolean enabled = automatic.isSelected();
            dialog.fetch(() -> {
                var prior = WorkingHoursPreferences.load();
                WorkingHoursPreferences.save(new WorkingHoursPreferences.Values(prior.opens(), prior.closes(),
                        prior.days(), prior.period(), enabled));
                return enabled;
            }, saved -> dialog.hint(saved ? "New barbers will receive default working hours."
                    : "Automatic working hours for new barbers are turned off."));
        });
        preference.setVisible(false);
        var advanced = Theme.button("Advanced options", null, false, () -> {});
        advanced.addActionListener(event -> {
            boolean show = !missing.isVisible();
            dialog.fieldVisible(missing, show);
            dialog.fieldVisible(automatic, show);
            preference.setVisible(show);
            advanced.setText(show ? "Hide advanced options" : "Advanced options");
            dialog.pack();
        });
        dialog.extra(advanced);
        dialog.extra(preference);
        java.util.function.Supplier<List<Barber>> selected = () -> checks.entrySet().stream()
                .filter(entry -> scope.getSelectedIndex() == 0 || entry.getValue().isSelected()).map(Map.Entry::getKey).toList();
        java.util.function.Function<Boolean, WorkingHoursService.Plan> plan = normalize -> {
            Period choice = EditDialog.selected(period);
            LocalDate first = choice == Period.CUSTOM ? (normalize ? weekStart.normalize() : weekStart.read()) : today;
            LocalDate last = choice == Period.CUSTOM ? (normalize ? weekEnd.normalize() : weekEnd.read()) : today.plusDays(choice.offset);
            return new WorkingHoursService.Plan(first, last, normalize ? opening.normalize() : opening.read(),
                    normalize ? closing.normalize() : closing.read(), days);
        };
        Runnable summarize = () -> {
            try {
                var hours = plan.apply(false);
                long datesIncluded = countDays(hours);
                int count = selected.get().size();
                dialog.valid(count > 0 && datesIncluded > 0);
                if (count == 0) {
                    dialog.hint("Choose at least one barber. Existing slots and bookings are kept.");
                } else if (datesIncluded == 0) {
                    dialog.hint("This period has no selected working days. Change the period or tick a day to include it.");
                } else {
                    long minutes = java.time.Duration.between(hours.opens(), hours.closes()).toMinutes();
                    if (minutes < 0) minutes += 1440;
                    long planned = count * datesIncluded * ((minutes + 29) / 30);
                    dialog.hint(count + (count == 1 ? " barber" : " barbers") + " · "
                            + datesIncluded + (datesIncluded == 1 ? " day" : " days")
                            + (hours.closes().isBefore(hours.opens()) ? " · closes next day" : "")
                            + " · " + planned + " planned slots. Existing slots stay in place.");
                }
            } catch (IllegalArgumentException error) {
                dialog.valid(false);
                dialog.hint(error.getMessage());
            }
        };
        for (DayOfWeek day : DayOfWeek.values()) {
            var toggle = (JCheckBox) weekdays.getComponent(day.getValue() - 1);
            toggle.addActionListener(event -> {
                if (toggle.isSelected()) days.add(day);
                else days.remove(day);
                summarize.run();
            });
        }
        scope.addActionListener(event -> {
            dialog.fieldVisible(scroll, scope.getSelectedIndex() == 1);
            summarize.run();
            dialog.pack();
        });
        period.addActionListener(event -> {
            dialog.fieldVisible(dates, EditDialog.selected(period) == Period.CUSTOM);
            summarize.run();
            dialog.pack();
        });
        preset.addActionListener(event -> {
            var choice = EditDialog.selected(preset);
            if (choice != CUSTOM) {
                opening.set(choice.opens());
                closing.set(choice.closes());
            }
            summarize.run();
        });
        Runnable scheduleChanged = () -> {
            if (preset.getSelectedIndex() != presetIndex(opening.optional(), closing.optional())) {
                // When editing a time, expose Custom without applying a different preset.
                preset.setSelectedIndex(PRESETS.indexOf(CUSTOM));
            }
            summarize.run();
        };
        opening.onEdit(scheduleChanged);
        closing.onEdit(scheduleChanged);
        weekStart.onEdit(summarize);
        weekEnd.onEdit(summarize);
        dialog.fetch(window.data.barbers::list, rows -> {
            for (Barber barber : rows) {
                var toggle = check(ShopData.barberName(barber), active != null && active.id() == barber.id());
                toggle.setToolTipText(barber.phoneNumber());
                toggle.addActionListener(event -> summarize.run());
                checks.put(barber, toggle);
                directory.add(toggle);
            }
            directory.revalidate();
            summarize.run();
        });
        summarize.run();
        dialog.openWithNotice(() -> {
            var barbers = selected.get();
            var hours = plan.apply(true);
            boolean skipConfigured = missing.isSelected();
            var next = new WorkingHoursPreferences.Values(hours.opens(), hours.closes(), hours.days(),
                    EditDialog.selected(period).name(), automatic.isSelected());
            return () -> {
                var result = window.data.workingHours.save(barbers, hours, skipConfigured);
                WorkingHoursPreferences.save(next);
                return "Added " + result.added() + " slots. Kept existing availability on "
                        + result.daysKept() + " barber-days.";
            };
        });
    }

    private static int presetIndex(LocalTime opens, LocalTime closes) {
        for (int i = 0; i < PRESETS.size() - 1; i++) {
            if (PRESETS.get(i).opens().equals(opens) && PRESETS.get(i).closes().equals(closes)) return i;
        }
        return PRESETS.size() - 1;
    }

    private static long countDays(WorkingHoursService.Plan plan) {
        long days = ChronoUnit.DAYS.between(plan.first(), plan.last()) + 1;
        long total = (days / 7) * plan.days().size();
        for (int i = 0; i < days % 7; i++) if (plan.days().contains(plan.first().plusDays(i).getDayOfWeek())) total++;
        return total;
    }

    private static JCheckBox check(String label, boolean selected) {
        var check = new JCheckBox(label, selected);
        check.setOpaque(false);
        return check;
    }
}
