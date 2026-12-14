package com.kabarbershop.desktop;

import com.kabarbershop.model.DateRange;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

final class Controls {
    private Controls() {}

    static JPanel toolbar(JComponent... components) {
        JPanel bar = Theme.clear(new FlowLayout(FlowLayout.LEADING, 8, 0));
        for (JComponent component : components) {
            bar.add(component);
        }
        return bar;
    }

    static JPanel rows(JComponent... components) {
        JPanel panel = Theme.clear(new GridLayout(0, 1, 0, 6));
        for (JComponent component : components) {
            panel.add(component);
        }
        return panel;
    }

    static JPanel field(String text, JComponent input) {
        JPanel group = Theme.clear(new BorderLayout(6, 0));
        JLabel label = Theme.muted(text);
        label.setLabelFor(input);
        group.add(label, BorderLayout.WEST);
        group.add(input, BorderLayout.CENTER);
        return group;
    }

    static JTextField input(String name, int columns) {
        JTextField field = new JTextField(columns);
        field.setName(name);
        field.getAccessibleContext().setAccessibleName(name);
        Theme.input(field);
        return field;
    }

    static JPanel search(String label, JTextField input) {
        var panel = Theme.clear(new BorderLayout(4, 0));
        panel.add(field(label, input), BorderLayout.CENTER);
        var clear = Theme.button("×", null, false, () -> {
            input.setText("");
            input.requestFocusInWindow();
        });
        String accessible = "Clear " + input.getName().toLowerCase(java.util.Locale.ROOT);
        clear.setName(accessible);
        clear.getAccessibleContext().setAccessibleName(accessible);
        clear.setToolTipText(accessible);
        clear.setEnabled(!input.getText().isEmpty() && input.isEnabled());
        onText(input, () -> clear.setEnabled(!input.getText().isEmpty() && input.isEnabled()));
        input.addPropertyChangeListener("enabled", event -> clear.setEnabled(!input.getText().isEmpty() && input.isEnabled()));
        panel.add(clear, BorderLayout.EAST);
        return panel;
    }

    static boolean matches(JTextField input, String value) {
        return value.toLowerCase(java.util.Locale.ROOT).contains(input.getText().strip().toLowerCase(java.util.Locale.ROOT));
    }

    static void onText(JTextField field, Runnable action) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { action.run(); }
            @Override public void removeUpdate(DocumentEvent event) { action.run(); }
            @Override public void changedUpdate(DocumentEvent event) { action.run(); }
        });
    }

    static JPanel section(String title, JComponent contents) {
        JPanel section = Theme.clear(new BorderLayout(0, 7));
        section.add(Theme.label(title, 16, Font.BOLD, Theme.CHARCOAL), BorderLayout.NORTH);
        section.add(contents, BorderLayout.CENTER);
        section.setMinimumSize(new Dimension(0, 100));
        return section;
    }

    static JPanel summary(JLabel... cells) {
        JPanel strip = new JPanel(new GridLayout(1, cells.length));
        strip.setBackground(Theme.WHITE);
        strip.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        for (JLabel cell : cells) {
            strip.add((JPanel) cell.getClientProperty("summaryPanel"));
        }
        return strip;
    }

    static JLabel metric(String description) {
        JPanel panel = new JPanel(new BorderLayout(0, 2));
        panel.setBackground(Theme.WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.BORDER), Theme.inset(9, 12, 8, 10)));
        JLabel label = Theme.muted(description);
        JLabel value = Theme.label("—", 21, Font.BOLD, Theme.OLIVE);
        label.setLabelFor(value);
        value.putClientProperty("summaryPanel", panel);
        panel.add(label, BorderLayout.NORTH);
        panel.add(value, BorderLayout.CENTER);
        return value;
    }

    static JPanel split(JComponent left, JComponent right, double leftWeight, int gap) {
        return divide(left, right, leftWeight, gap, true);
    }

    static JPanel stack(JComponent top, JComponent bottom, double topWeight, int gap) {
        return divide(top, bottom, topWeight, gap, false);
    }

    private static JPanel divide(JComponent first, JComponent second, double weight, int gap, boolean horizontal) {
        var panel = Theme.clear(new java.awt.GridBagLayout());
        var constraints = new java.awt.GridBagConstraints();
        constraints.fill = java.awt.GridBagConstraints.BOTH;
        constraints.gridx = 0;
        constraints.gridy = 0;
        constraints.weightx = horizontal ? weight : 1;
        constraints.weighty = horizontal ? 1 : weight;
        constraints.insets = new java.awt.Insets(0, 0, horizontal ? 0 : gap, horizontal ? gap : 0);
        panel.add(region(first), constraints);
        constraints.gridx = horizontal ? 1 : 0;
        constraints.gridy = horizontal ? 0 : 1;
        constraints.weightx = horizontal ? 1 - weight : 1;
        constraints.weighty = horizontal ? 1 : 1 - weight;
        constraints.insets = new java.awt.Insets(0, 0, 0, 0);
        panel.add(region(second), constraints);
        return panel;
    }

    private static JPanel region(JComponent content) {
        JPanel region = Theme.clear(new BorderLayout());
        region.add(content, BorderLayout.CENTER);
        region.setPreferredSize(new Dimension(1, 1));
        region.setMinimumSize(new Dimension(0, 0));
        return region;
    }

    static final class Range {
        private final JTextField from = input("From date", 9);
        private final JTextField through = input("Through date", 9);
        private DateRange active = DateRange.allTime();

        JPanel toolbar(java.util.function.Consumer<String> error, Runnable refresh, JComponent... prefix) {
            from.setToolTipText("YYYY-MM-DD");
            through.setToolTipText("YYYY-MM-DD, inclusive");
            Runnable apply = () -> {
                if (from.getText().isBlank() && through.getText().isBlank()) {
                    active = DateRange.allTime();
                    error.accept("");
                    refresh.run();
                    return;
                }
                try {
                    LocalDate first = day(from);
                    LocalDate last = day(through);
                    if (last.isBefore(first)) {
                        error.accept("Through date must be on or after From date.");
                        through.requestFocusInWindow();
                        return;
                    }
                    active = new DateRange(first, last.plusDays(1));
                } catch (IllegalArgumentException | java.time.DateTimeException failure) {
                    error.accept(failure.getMessage());
                    return;
                }
                error.accept("");
                refresh.run();
            };
            Controls.onText(from, () -> error.accept(""));
            Controls.onText(through, () -> error.accept(""));
            from.addActionListener(event -> apply.run());
            through.addActionListener(event -> apply.run());
            JPanel panel = Controls.toolbar(prefix);
            panel.add(field("From", from));
            panel.add(field("Through", through));
            panel.add(Theme.button("Apply dates", null, false, apply));
            panel.add(Theme.button("All time", null, false, () -> {
                from.setText("");
                through.setText("");
                active = DateRange.allTime();
                error.accept("");
                refresh.run();
            }));
            return panel;
        }

        DateRange active() {
            return active;
        }
    }

    static LocalDate day(JTextField input) {
        String message = input.getName() + " must be a valid date in YYYY-MM-DD format.";
        try {
            String text = input.getText().strip();
            if (!text.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
                throw new IllegalArgumentException(message);
            }
            return LocalDate.parse(text);
        } catch (DateTimeParseException error) {
            throw new IllegalArgumentException(message);
        }
    }
}
