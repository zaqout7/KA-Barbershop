package com.kabarbershop.desktop;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.ParseException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.JFormattedTextField;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.DefaultFormatterFactory;

final class ShopInput {
    private static final Pattern CLOCK = Pattern.compile(
            "([0-9]{1,2})(?::([0-9]{2})(?::([0-9]{2})(?:\\.([0-9]{1,6}))?)?)?\\s*(AM|PM)?",
            Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.ENGLISH);

    private ShopInput() {}

    static LocalDate parseDate(String input) {
        String value = input.strip();
        if (!value.matches("[0-9]{4}-[0-9]{1,2}-[0-9]{1,2}")) throw new IllegalArgumentException();
        var parts = value.split("-");
        return LocalDate.of(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
    }

    static LocalTime parseTime(String input) {
        String value = input.strip();
        if (value.matches("[0-9]{3,4}")) {
            int split = value.length() - 2;
            return LocalTime.of(Integer.parseInt(value.substring(0, split)), Integer.parseInt(value.substring(split)));
        }
        var match = CLOCK.matcher(value);
        if (!match.matches()) throw new IllegalArgumentException();
        int hour = Integer.parseInt(match.group(1));
        int minute = match.group(2) == null ? 0 : Integer.parseInt(match.group(2));
        int second = match.group(3) == null ? 0 : Integer.parseInt(match.group(3));
        int nano = match.group(4) == null ? 0 : Integer.parseInt((match.group(4) + "000000000").substring(0, 9));
        String meridiem = match.group(5);
        if (meridiem != null) {
            if (hour < 1 || hour > 12) throw new IllegalArgumentException();
            hour = hour % 12 + (meridiem.equalsIgnoreCase("PM") ? 12 : 0);
        }
        return LocalTime.of(hour, minute, second, nano);
    }

    static Field<LocalDate> date(String name, LocalDate initial, Supplier<LocalDate> today, int columns) {
        var field = new Field<>(name, initial, columns, ShopInput::parseDate, Object::toString,
                name + " must be a valid date in YYYY-MM-DD format.");
        field.picker(Glyph.CALENDAR, "Open " + name.toLowerCase(Locale.ROOT) + " calendar", () ->
                showCalendar(field, field.optional(), today.get(), field::pick));
        return field;
    }

    static void showCalendar(javax.swing.JComponent anchor, LocalDate current, LocalDate today, Consumer<LocalDate> accept) {
        var popup = new JPopupMenu();
        LocalDate selected = current == null ? today : current;
        var calendar = new JPanel(new BorderLayout(0, 5));
        calendar.setBackground(Theme.IVORY);
        calendar.setBorder(Theme.inset(6, 6, 6, 6));
        popup.add(calendar);
        fillMonth(calendar, YearMonth.from(selected), selected, today, day -> {
            popup.setVisible(false);
            accept.accept(day);
        });
        popup.show(anchor, 0, anchor.getHeight());
    }

    static Field<LocalTime> time(String name, LocalTime initial) {
        var field = new Field<>(name, initial, 9, ShopInput::parseTime, LocalTime::toString,
                name + " must be a valid time, such as 09:00, 900, or 9 AM.");
        field.picker(Glyph.CHEVRON, "Choose " + name.toLowerCase(Locale.ROOT), () -> {
            var popup = new JPopupMenu();
            var options = new LocalTime[96];
            for (int i = 0; i < options.length; i++) options[i] = LocalTime.MIDNIGHT.plusMinutes(i * 15L);
            var list = new JList<>(options);
            list.setFont(Theme.font(14, java.awt.Font.PLAIN));
            list.setVisibleRowCount(8);
            list.setName(name + " choices");
            list.getAccessibleContext().setAccessibleName(name + " choices");
            LocalTime selected = field.optional();
            int index = selected == null ? 36 : selected.toSecondOfDay() / 900;
            list.setSelectedIndex(index);
            var scroll = new JScrollPane(list);
            scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
            popup.add(scroll);
            Runnable accept = () -> {
                if (list.getSelectedValue() != null) {
                    popup.setVisible(false);
                    field.pick(list.getSelectedValue());
                }
            };
            list.addMouseListener(new MouseAdapter() {
                @Override public void mouseReleased(MouseEvent event) {
                    int row = list.locationToIndex(event.getPoint());
                    if (row >= 0 && list.getCellBounds(row, row).contains(event.getPoint())) accept.run();
                }
            });
            list.registerKeyboardAction(event -> accept.run(), KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0),
                    JList.WHEN_FOCUSED);
            list.registerKeyboardAction(event -> {
                popup.setVisible(false);
                field.text.requestFocusInWindow();
            }, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JList.WHEN_FOCUSED);
            popup.show(field, 0, field.getHeight());
            list.ensureIndexIsVisible(index);
            SwingUtilities.invokeLater(list::requestFocusInWindow);
        });
        return field;
    }

    private static void fillMonth(JPanel panel, YearMonth month, LocalDate selected, LocalDate today,
                                  Consumer<LocalDate> pick) {
        panel.removeAll();
        var heading = Theme.clear(new BorderLayout(8, 0));
        heading.add(Theme.button("‹", null, false, () -> fillMonth(panel, month.minusMonths(1), selected, today, pick)),
                BorderLayout.WEST);
        var label = Theme.text(MONTH.format(month));
        label.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        heading.add(label, BorderLayout.CENTER);
        heading.add(Theme.button("›", null, false, () -> fillMonth(panel, month.plusMonths(1), selected, today, pick)),
                BorderLayout.EAST);
        panel.add(heading, BorderLayout.NORTH);
        var grid = Theme.clear(new GridLayout(7, 7, 2, 2));
        for (var day : java.time.DayOfWeek.values()) grid.add(Theme.muted(day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)));
        LocalDate first = month.atDay(1);
        LocalDate cursor = first.minusDays(first.getDayOfWeek().getValue() - 1L);
        for (int i = 0; i < 42; i++) {
            LocalDate date = cursor.plusDays(i);
            var button = Theme.button(Integer.toString(date.getDayOfMonth()), null, date.equals(selected), () -> pick.accept(date));
            button.setToolTipText(Format.DATE.format(date));
            button.getAccessibleContext().setAccessibleName(Format.DATE.format(date));
            button.setName("Pick " + date);
            if (!YearMonth.from(date).equals(month)) button.setForeground(Theme.MUTED);
            grid.add(button);
        }
        panel.add(grid, BorderLayout.CENTER);
        panel.add(Controls.toolbar(Theme.button("Today", null, false, () -> pick.accept(today)),
                Theme.button("Tomorrow", null, false, () -> pick.accept(today.plusDays(1))),
                Theme.button("In 7 days", null, false, () -> pick.accept(today.plusDays(7)))), BorderLayout.SOUTH);
        panel.revalidate();
        panel.repaint();
    }

    static final class Field<T> extends JPanel {
        final JFormattedTextField text = new JFormattedTextField();
        private final Function<String, T> parser;
        private final String error;
        private Runnable picked = () -> {};

        Field(String name, T initial, int columns, Function<String, T> parser, Function<T, String> formatter, String error) {
            super(new BorderLayout());
            this.parser = parser;
            this.error = error;
            setOpaque(false);
            text.setName(name);
            text.getAccessibleContext().setAccessibleName(name);
            text.setColumns(columns);
            text.setToolTipText(error);
            text.setFormatterFactory(new DefaultFormatterFactory(new JFormattedTextField.AbstractFormatter() {
                @Override public Object stringToValue(String value) throws ParseException {
                    try { return value.isBlank() ? null : value(value); }
                    catch (IllegalArgumentException invalid) { throw new ParseException(invalid.getMessage(), 0); }
                }

                @Override @SuppressWarnings("unchecked") public String valueToString(Object value) {
                    return value == null ? "" : formatter.apply((T) value);
                }
            }));
            text.setFocusLostBehavior(JFormattedTextField.COMMIT);
            Theme.input(text);
            set(initial);
            add(text, BorderLayout.CENTER);
        }

        T read() { return value(text.getText()); }

        T optional() {
            try { return read(); } catch (IllegalArgumentException invalid) { return null; }
        }

        private T value(String input) {
            try { return parser.apply(input); }
            catch (RuntimeException invalid) { throw new IllegalArgumentException(error); }
        }

        void set(T value) { text.setValue(value); }

        T normalize() {
            T value = read();
            set(value);
            return value;
        }

        void onPick(Runnable action) { picked = action; }

        void onEdit(Runnable action) {
            // Keep the listener outside document writes. Multiple changes coalesce on this event turn.
            boolean[] pending = {false};
            Controls.onText(text, () -> {
                if (pending[0]) return;
                pending[0] = true;
                SwingUtilities.invokeLater(() -> {
                    pending[0] = false;
                    action.run();
                });
            });
        }

        private void pick(T value) {
            set(value);
            text.requestFocusInWindow();
            picked.run();
        }

        private void picker(Glyph icon, String name, Runnable open) {
            var button = Theme.button("", icon, false, open);
            button.setName(name);
            button.setToolTipText(name);
            button.getAccessibleContext().setAccessibleName(name);
            add(button, BorderLayout.EAST);
            text.registerKeyboardAction(event -> open.run(), KeyStroke.getKeyStroke("alt DOWN"),
                    JFormattedTextField.WHEN_FOCUSED);
        }
    }
}
