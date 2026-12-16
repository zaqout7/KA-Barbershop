package com.kabarbershop.desktop;

import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.function.Supplier;
import javax.swing.JPanel;

/** Editable wall time with pickers. Historical seconds and microseconds remain available. */
final class AvailabilityDateTime extends JPanel {
    private final ShopInput.Field<LocalDate> date;
    private final ShopInput.Field<LocalTime> time;
    private LocalDate fallback;

    AvailabilityDateTime(String name, LocalDateTime initial, Supplier<LocalDate> today) {
        super(new GridLayout(1, 2, 6, 0));
        setOpaque(false);
        fallback = initial.toLocalDate();
        date = ShopInput.date(name + " date", initial.toLocalDate(), today, 10);
        time = ShopInput.time(name + " time", initial.toLocalTime());
        add(date);
        add(time);
    }

    void dateVisible(boolean show) {
        if (show && date.getParent() == null) add(date, 0);
        if (!show && date.getParent() != null) {
            if (date.optional() != null) fallback = date.optional();
            remove(date);
        }
        revalidate();
        repaint();
    }

    void onChange(Runnable action) {
        date.onEdit(action);
        time.onEdit(action);
    }

    void set(LocalDateTime value) {
        fallback = value.toLocalDate();
        date.set(fallback);
        time.set(value.toLocalTime());
    }

    LocalDateTime value() {
        return LocalDateTime.of(date.getParent() == null ? fallback : date.read(), time.read());
    }

    LocalDateTime committed() {
        return LocalDateTime.of(date.getParent() == null ? fallback : date.normalize(), time.normalize());
    }
}
