package com.kabarbershop.desktop;

import com.kabarbershop.database.ReportingDao.CalendarSlot;
import com.kabarbershop.model.Barber;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.KeyboardFocusManager;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Arrays;
import java.util.Comparator;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

final class AppointmentCalendar extends JPanel {
    private static final int COLUMN_WIDTH = 192;
    private static final int HOUR_HEIGHT = 94;
    private static final int DAY_HEIGHT = 24 * HOUR_HEIGHT;
    private static final Color AVAILABLE = new Color(0xDDEFD8);
    private static final Color BOOKED = new Color(0xD9EAF9);
    private static final Color UNAVAILABLE = new Color(0xF7DEDB);
    private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter WEEK_LABEL = DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

    private final AppointmentsScreen owner;
    private final JTextField search = Controls.input("Search barbers", 16);
    private final JLabel week = Theme.text("");
    private final JPanel weekdays = Theme.clear(new GridLayout(1, 7, 5, 0));
    private final JPanel content = Theme.clear(new BorderLayout());
    private LocalDate day;
    private List<CalendarSlot> rows = List.of();
    private boolean opened;
    private boolean loaded;
    private boolean resetScroll = true;
    private long selectionRequest;
    private JScrollPane scroll;

    AppointmentCalendar(AppointmentsScreen owner) {
        super(new BorderLayout(0, 9));
        this.owner = owner;
        setOpaque(false);
        day = owner.window.shopNow().toLocalDate();
        var top = Theme.clear(new BorderLayout(0, 7));
        top.add(Controls.toolbar(
                Theme.button("Previous week", null, false, () -> select(day.minusWeeks(1))),
                week, Theme.button("Next week", null, false, () -> select(day.plusWeeks(1))),
                Theme.button("Today", null, false, () -> select(owner.window.shopNow().toLocalDate())),
                Theme.button("Go to date", null, false, () ->
                        ShopInput.showCalendar(week, day, owner.window.shopNow().toLocalDate(), this::select)),
                Controls.search("Barber", search)), BorderLayout.NORTH);
        top.add(weekdays, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);
        add(content, BorderLayout.CENTER);
        add(Controls.toolbar(key("Available", AVAILABLE), key("Booked", BOOKED), key("Unavailable", UNAVAILABLE),
                Theme.muted("Asia/Hebron shop time")), BorderLayout.SOUTH);
        Controls.onText(search, this::render);
        updateWeek();
    }

    private static JLabel key(String text, Color color) {
        var label = Theme.text(text);
        label.setOpaque(true);
        label.setBackground(color);
        label.setBorder(Theme.inset(4, 8, 4, 8));
        return label;
    }

    private void select(LocalDate date) {
        Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        boolean retainDayFocus = focused != null && SwingUtilities.isDescendingFrom(focused, weekdays);
        day = date;
        resetScroll = true;
        updateWeek();
        if (retainDayFocus) {
            Component selected = weekdays.getComponent(day.getDayOfWeek().getValue() - 1);
            SwingUtilities.invokeLater(selected::requestFocusInWindow);
        }
        refresh();
    }

    private void updateWeek() {
        LocalDate monday = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        week.setText(WEEK_LABEL.format(monday) + " – " + WEEK_LABEL.format(monday.plusDays(6)));
        weekdays.removeAll();
        for (int i = 0; i < 7; i++) {
            LocalDate date = monday.plusDays(i);
            JButton button = Theme.button(DAY_LABEL.format(date), null, date.equals(day), () -> select(date));
            button.setHorizontalAlignment(JButton.CENTER);
            button.getAccessibleContext().setAccessibleDescription(date.equals(day) ? "Selected day" : "Show this day");
            weekdays.add(button);
        }
        weekdays.revalidate();
        weekdays.repaint();
    }

    void cancelPendingAction() {
        selectionRequest++;
    }

    void refresh() {
        cancelPendingAction();
        if (!opened) {
            opened = true;
            LocalDate today = owner.window.shopNow().toLocalDate();
            if (!day.equals(today)) {
                day = today;
                updateWeek();
            }
        }
        loaded = false;
        message("Loading " + WEEK_LABEL.format(day) + "…");
        LocalDate requested = day;
        owner.window.load(owner, () -> owner.data.reports.calendar(requested), data -> {
            rows = data;
            loaded = true;
            render();
        }, true);
    }

    private void message(String text) {
        content.removeAll();
        var label = Theme.muted(text);
        label.setHorizontalAlignment(JLabel.CENTER);
        content.add(label, BorderLayout.CENTER);
        content.revalidate();
        content.repaint();
    }

    private void render() {
        if (!loaded) return;
        String filter = search.getText().strip().toLowerCase(Locale.ENGLISH);
        var barbers = new LinkedHashMap<Barber, List<CalendarSlot>>();
        for (CalendarSlot row : rows) {
            if (ShopData.barberName(row.barber()).toLowerCase(Locale.ENGLISH).contains(filter)) {
                barbers.computeIfAbsent(row.barber(), ignored -> new ArrayList<>()).add(row);
            }
        }
        if (barbers.isEmpty()) {
            message(rows.isEmpty() ? "No barbers yet. Add a barber on the Barbers screen." : "No barbers match your search.");
            return;
        }

        int y = scroll == null ? 8 * HOUR_HEIGHT : scroll.getVerticalScrollBar().getValue();
        int x = scroll == null ? 0 : scroll.getHorizontalScrollBar().getValue();
        if (resetScroll) {
            y = Math.min(8 * HOUR_HEIGHT, rows.stream().filter(row -> row.availability() != null)
                    .mapToInt(row -> position(row.availability().start())).min().orElse(8 * HOUR_HEIGHT));
            x = 0;
            resetScroll = false;
        }

        JPanel headers = Theme.clear(new GridLayout(1, 0, 3, 0));
        JPanel grid = Theme.clear(new GridLayout(1, 0, 3, 0));
        barbers.forEach((barber, slots) -> {
            JLabel heading = header(ShopData.barberName(barber));
            if (!slots.getFirst().hasServices()) heading.setToolTipText("No services assigned");
            else if (slots.getFirst().availability() == null) heading.setToolTipText("No availability on this date");
            headers.add(heading);
            grid.add(column(barber, slots));
        });
        int width = barbers.size() * (COLUMN_WIDTH + 3) - 3;
        grid.setPreferredSize(new Dimension(width, DAY_HEIGHT));
        headers.setPreferredSize(new Dimension(width, 38));
        scroll = new JScrollPane(grid);
        scroll.setName("Appointment calendar");
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        scroll.getViewport().setBackground(Theme.IVORY);
        scroll.setColumnHeaderView(headers);
        scroll.setRowHeaderView(timeAxis());
        scroll.setCorner(JScrollPane.UPPER_LEFT_CORNER, header("Time"));
        Theme.scrollBar(scroll.getVerticalScrollBar());
        Theme.scrollBar(scroll.getHorizontalScrollBar());
        scroll.getVerticalScrollBar().setUnitIncrement(HOUR_HEIGHT / 2);
        scroll.getHorizontalScrollBar().setUnitIncrement(36);
        content.removeAll();
        content.add(scroll, BorderLayout.CENTER);
        content.revalidate();
        content.repaint();
        int targetY = y, targetX = x;
        JScrollPane current = scroll;
        SwingUtilities.invokeLater(() -> {
            current.getVerticalScrollBar().setValue(targetY);
            current.getHorizontalScrollBar().setValue(targetX);
        });
    }

    private static JLabel header(String text) {
        JLabel label = Theme.label(text, 14, Font.BOLD, Theme.WHITE);
        label.setHorizontalAlignment(JLabel.CENTER);
        label.setBackground(Theme.OLIVE);
        label.setOpaque(true);
        label.setToolTipText(text);
        return label;
    }

    private JPanel timeAxis() {
        JPanel axis = Theme.clear(new GridLayout(48, 1));
        axis.setPreferredSize(new Dimension(107, DAY_HEIGHT));
        for (int i = 0; i < 48; i++) {
            LocalDateTime from = day.atStartOfDay().plusMinutes(i * 30L);
            JLabel label = Theme.muted(range(from, from.plusMinutes(30)));
            label.setHorizontalAlignment(JLabel.CENTER);
            label.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER));
            axis.add(label);
        }
        return axis;
    }

    private JPanel column(Barber barber, List<CalendarSlot> slots) {
        JPanel column = new JPanel(null) {
            @Override public void doLayout() {
                for (Component block : getComponents())
                    block.setBounds(0, block.getY(), getWidth(), block.getHeight());
            }
        };
        column.setOpaque(false);
        column.setName(ShopData.barberName(barber));
        LocalDateTime cursor = day.atStartOfDay();
        LocalDateTime nextDay = day.plusDays(1).atStartOfDay();

        // Booked intervals take precedence if the database includes overlapping legacy windows.
        List<CalendarSlot> occupied = slots.stream().filter(row -> row.booking() != null).toList();
        for (CalendarSlot row : slots) {
            if (row.availability() == null) continue;
            var slot = row.availability();
            LocalDateTime start = slot.start().isBefore(day.atStartOfDay()) ? day.atStartOfDay() : slot.start();
            LocalDateTime end = slot.end().isAfter(nextDay) ? nextDay : slot.end();
            if (cursor.isBefore(start)) gap(column, barber, cursor, start);
            boolean overlapsBooking = row.booking() == null && occupied.stream().anyMatch(other ->
                    other.availability().start().isBefore(slot.end()) && other.availability().end().isAfter(slot.start()));
            if (row.booking() != null) {
                String customer = escape(row.booking().customer());
                String service = escape(row.booking().service());
                JButton button = interval(column, "<html><center><b>" + customer + "</b><br>" + service + "</center></html>",
                        "Booked · " + row.booking().customer() + " · " + row.booking().service() + " · "
                                + Format.timeWindow(slot.start(), slot.end()),
                        BOOKED, start, end, () -> open(barber, row, start, end));
                column.setComponentZOrder(button, 0);
            } else if (!overlapsBooking && row.hasServices()) {
                interval(column, "+ Available", "Available · " + Format.timeWindow(slot.start(), slot.end()),
                        AVAILABLE, start, end, () -> open(barber, row, start, end));
            } else if (!overlapsBooking) {
                interval(column, "No services assigned", "Assign a service in Barbers or Services.",
                        UNAVAILABLE, start, end, null);
            } else {
                // Exposed portions of an overlapping legacy window remain occupied by that window.
                interval(column, "Unavailable", "Overlaps an existing booking", UNAVAILABLE, start, end, null);
            }
            if (end.isAfter(cursor)) cursor = end;
        }
        if (cursor.isBefore(nextDay)) gap(column, barber, cursor, nextDay);
        return column;
    }

    private void gap(JPanel column, Barber barber, LocalDateTime start, LocalDateTime end) {
        while (start.isBefore(end)) {
            LocalDateTime from = start;
            LocalDateTime boundary = from.withSecond(0).withNano(0).plusMinutes(30 - from.getMinute() % 30);
            LocalDateTime to = boundary.isBefore(end) ? boundary : end;
            interval(column, "Unavailable", "Unavailable · " + range(from, to) + " · Add availability",
                    UNAVAILABLE, from, to, Duration.between(from, to).toMinutes() < 1
                            ? null : () -> open(barber, null, from, to));
            start = to;
        }
    }

    private JButton interval(JPanel column, String text, String description, Color color,
                             LocalDateTime start, LocalDateTime end, Runnable action) {
        int y = position(start);
        int height = Math.max(1, position(end) - y - 2);
        int readableHeight = text.startsWith("<html>") ? 29 : 16;
        JButton button = new JButton(height >= readableHeight ? text : "");
        button.setBackground(color);
        button.setForeground(Theme.CHARCOAL);
        button.setFont(Theme.font(12, Font.PLAIN));
        button.setMargin(new java.awt.Insets(0, 2, 0, 2));
        button.setBorder(BorderFactory.createLineBorder(color.darker()));
        button.setToolTipText(description);
        button.setName(column.getName() + " · " + description);
        button.getAccessibleContext().setAccessibleName(button.getName());
        button.setEnabled(action != null);
        if (action != null) {
            button.addActionListener(event -> action.run());
            bindFocus(button, "UP", 0, -1);
            bindFocus(button, "DOWN", 0, 1);
            bindFocus(button, "LEFT", -1, 0);
            bindFocus(button, "RIGHT", 1, 0);
        }
        button.setBounds(0, y, COLUMN_WIDTH, height);
        button.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent event) {
                button.setBorder(BorderFactory.createLineBorder(Theme.OLIVE, 2));
                column.scrollRectToVisible(button.getBounds());
            }
            @Override public void focusLost(FocusEvent event) {
                button.setBorder(BorderFactory.createLineBorder(color.darker()));
            }
        });
        column.add(button);
        return button;
    }

    private static void bindFocus(JButton button, String key, int columns, int vertical) {
        button.getInputMap().put(KeyStroke.getKeyStroke(key), key);
        button.getActionMap().put(key, new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) {
                var column = button.getParent();
                var grid = column.getParent();
                int index = grid.getComponentZOrder(column) + columns;
                if (index < 0 || index >= grid.getComponentCount()) return;
                JPanel target = (JPanel) grid.getComponent(index);
                int y = button.getY();
                Arrays.stream(target.getComponents()).filter(component -> component != button && component.isEnabled())
                        .filter(component -> vertical == 0 || Integer.signum(component.getY() - y) == vertical)
                        .min(Comparator.comparingInt(component -> vertical == 0
                                ? Math.max(0, Math.max(component.getY() - y, y - component.getY() - component.getHeight()))
                                : Math.abs(component.getY() - y)))
                        .ifPresent(Component::requestFocusInWindow);
            }
        });
    }

    private void open(Barber barber, CalendarSlot shown, LocalDateTime start, LocalDateTime end) {
        LocalDate requested = day;
        long selection = ++selectionRequest;
        owner.detail(() -> owner.data.reports.calendar(requested), fresh -> {
            if (selection != selectionRequest) return;
            boolean valid = shown == null
                    ? fresh.stream().anyMatch(row -> row.barber().equals(barber))
                        && fresh.stream().filter(row -> row.barber().id() == barber.id() && row.availability() != null)
                             .noneMatch(row -> row.availability().start().isBefore(end) && row.availability().end().isAfter(start))
                    : fresh.contains(shown);
            if (!valid) {
                owner.error("This calendar interval changed. Review the refreshed schedule.");
                refresh();
            } else if (shown == null) {
                AvailabilityDialog.open(owner.window, null, barber, start, end);
            } else if (shown.booking() != null) {
                AppointmentsScreen.showDetails(owner.window, shown.booking());
            } else {
                new BookingDialog(owner.window, shown.availability()).open();
            }
        }, owner::error);
    }

    private int position(LocalDateTime time) {
        long seconds = Duration.between(day.atStartOfDay(), time).toMillis();
        return (int) Math.clamp(seconds * HOUR_HEIGHT / 3_600_000L, 0, DAY_HEIGHT);
    }

    private String range(LocalDateTime start, LocalDateTime end) {
        return TIME.format(start) + " – " + (end.toLocalDate().isAfter(day) ? "24:00" : TIME.format(end));
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
