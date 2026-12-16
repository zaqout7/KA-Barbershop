package com.kabarbershop.desktop;

import java.awt.GridLayout;
import java.text.ParseException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import javax.swing.AbstractSpinnerModel;
import javax.swing.JFormattedTextField;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.text.DefaultFormatterFactory;

/** Date and shop-time spinners use wall time directly, retaining PostgreSQL microseconds. */
final class AvailabilityDateTime extends JPanel {
    private final JSpinner date;
    private final JSpinner time;

    AvailabilityDateTime(String name, LocalDateTime initial) {
        super(new GridLayout(1, 2, 6, 0));
        setOpaque(false);
        date = dateSpinner(name + " date", initial.toLocalDate());
        time = spinner(name + " time", initial.toLocalTime(), LocalTime::parse, value -> value.plusMinutes(5),
                value -> value.minusMinutes(5));
        add(date);
        add(time);
    }

    static JSpinner dateSpinner(String name, LocalDate initial) {
        return spinner(name, initial, LocalDate::parse, value -> value.plusDays(1), value -> value.minusDays(1));
    }

    static LocalDate committedDate(JSpinner spinner) {
        try {
            spinner.commitEdit();
            return (LocalDate) spinner.getValue();
        } catch (ParseException error) {
            throw new IllegalArgumentException(error.getMessage());
        }
    }

    void dateVisible(boolean show) {
        if (show && date.getParent() == null) add(date, 0);
        if (!show && date.getParent() != null) remove(date);
        revalidate();
        repaint();
    }

    private static <T> JSpinner spinner(String name, T initial, Function<String, T> parse,
                                        UnaryOperator<T> next, UnaryOperator<T> previous) {
        var model = new StepModel<>(initial, next, previous);
        JSpinner spinner = new JSpinner(model);
        var editor = new JSpinner.DefaultEditor(spinner);
        var input = editor.getTextField();
        input.setName(name);
        input.getAccessibleContext().setAccessibleName(name);
        input.setColumns(12);
        input.setFormatterFactory(new DefaultFormatterFactory(new JFormattedTextField.AbstractFormatter() {
            @Override public Object stringToValue(String text) throws ParseException {
                try {
                    return parse.apply(text.strip());
                } catch (DateTimeParseException invalid) {
                    throw new ParseException("Enter a valid " + name.toLowerCase(java.util.Locale.ENGLISH) + ".", 0);
                }
            }

            @Override public String valueToString(Object value) {
                return value == null ? "" : value.toString();
            }
        }));
        input.setValue(initial);
        input.setFocusLostBehavior(JFormattedTextField.COMMIT);
        spinner.setEditor(editor);
        return spinner;
    }

    private static final class StepModel<T> extends AbstractSpinnerModel {
        private T value;
        private final Class<?> type;
        private final UnaryOperator<T> next;
        private final UnaryOperator<T> previous;

        StepModel(T initial, UnaryOperator<T> next, UnaryOperator<T> previous) {
            this.value = initial;
            this.type = initial.getClass();
            this.next = next;
            this.previous = previous;
        }

        @Override public T getValue() { return value; }
        @Override public T getNextValue() { return next.apply(value); }
        @Override public T getPreviousValue() { return previous.apply(value); }

        @Override @SuppressWarnings("unchecked")
        public void setValue(Object replacement) {
            if (!type.isInstance(replacement)) throw new IllegalArgumentException("Invalid date or time value.");
            if (!value.equals(replacement)) {
                value = (T) replacement;
                fireStateChanged();
            }
        }
    }

    void onChange(Runnable action) {
        date.addChangeListener(event -> action.run());
        time.addChangeListener(event -> action.run());
    }

    void set(LocalDateTime value) {
        date.setValue(value.toLocalDate());
        time.setValue(value.toLocalTime());
    }

    LocalDateTime value() {
        return LocalDateTime.of((LocalDate) date.getValue(), (LocalTime) time.getValue());
    }

    LocalDateTime committed() {
        try {
            date.commitEdit();
            time.commitEdit();
            return value();
        } catch (ParseException error) {
            throw new IllegalArgumentException(error.getMessage());
        }
    }
}
