package com.kabarbershop.desktop;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.swing.JButton;

final class FormActions {
    static final DateTimeFormatter TIME_INPUT = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
            .withResolverStyle(java.time.format.ResolverStyle.STRICT);

    record Contact(String firstName, String lastName, String phone) {}

    private FormActions() {}

    static JButton selection(String label, DataTable<?> table, Runnable action) {
        return selection(label, table, row -> true, row -> action.run());
    }

    static <T> JButton selection(String label, DataTable<T> table, Predicate<T> allowed, Consumer<T> action) {
        JButton button = Theme.button(label, null, false, () -> {
            T current = table.selected();
            if (current != null && allowed.test(current)) {
                action.accept(current);
            }
        });
        button.setEnabled(false);
        table.onSelection(row -> button.setEnabled(row != null && allowed.test(row)));
        table.component().getModel().addTableModelListener(event -> button.setEnabled(false));
        return button;
    }

    static void contact(DesktopWindow window, String title, Contact initial, Consumer<Contact> write) {
        EditDialog dialog = new EditDialog(window, title, "Save");
        var first = dialog.text("First name", initial.firstName());
        var last = dialog.text("Last name", initial.lastName());
        var phone = dialog.text("Phone number", initial.phone());
        dialog.open(() -> {
            Contact details = new Contact(required(first.getText(), "First name"),
                    required(last.getText(), "Last name"), required(phone.getText(), "Phone number"));
            return () -> write.accept(details);
        });
    }

    static String required(String value, String label) {
        String cleaned = value.strip();
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException(label + " is required.");
        }
        return cleaned;
    }

    static int integer(String text, String label) {
        try {
            return Integer.parseInt(text.strip());
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException(label + " must be a whole number.");
        }
    }

    static BigDecimal decimal(String text, String label) {
        try {
            return new BigDecimal(text.strip());
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException(label + " must be a number.");
        }
    }

    static LocalDateTime time(String value, String label) {
        try {
            return LocalDateTime.parse(value.strip().replace('T', ' '), TIME_INPUT);
        } catch (DateTimeParseException error) {
            throw new IllegalArgumentException(label + " must use YYYY-MM-DD HH:mm in shop time.");
        }
    }
}
