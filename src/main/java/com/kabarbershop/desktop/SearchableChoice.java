package com.kabarbershop.desktop;

import java.awt.BorderLayout;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTextField;

/** A filter beside a standard keyboard-accessible Swing choice. */
final class SearchableChoice<T> {
    private final JPanel panel = Theme.clear(new BorderLayout(5, 0));
    private final JComboBox<EditDialog.Option<T>> combo = new JComboBox<>();
    private final JTextField search;
    private final Function<T, String> label;
    private List<T> rows = List.of();
    private String prompt;
    private Runnable change = () -> {};
    private boolean updating;

    SearchableChoice(EditDialog dialog, String name, Function<T, String> label, String prompt) {
        this.label = label;
        this.prompt = prompt;
        combo.setName(name);
        combo.getAccessibleContext().setAccessibleName(name);
        Theme.combo(combo);
        combo.setPrototypeDisplayValue(new EditDialog.Option<>(null, "Choose a compatible selection"));
        search = Controls.input("Search " + name.toLowerCase(java.util.Locale.ROOT), 9);
        panel.add(combo, BorderLayout.CENTER);
        panel.add(Controls.search("Find", search), BorderLayout.EAST);
        Controls.onText(search, () -> refresh(selected()));
        combo.addActionListener(event -> { if (!updating) change.run(); });
        dialog.field(name, panel);
        refresh(null);
    }

    T selected() { return EditDialog.selected(combo); }

    void onChange(Runnable action) { change = action; }

    void rows(List<T> values, String placeholder, T selection) {
        rows = values;
        prompt = placeholder;
        refresh(selection);
    }

    void visible(EditDialog dialog, boolean visible) { dialog.fieldVisible(panel, visible); }

    void enabled(boolean enabled) {
        combo.setEnabled(enabled);
        search.setEnabled(enabled);
    }

    private void refresh(T selection) {
        T before = selected();
        List<T> visible = rows.stream().filter(item -> Controls.matches(search, label.apply(item))).toList();
        updating = true;
        try {
            EditDialog.choices(combo, visible, label, visible.isEmpty() && !rows.isEmpty() ? "No matches" : prompt);
            int index = selection == null ? -1 : visible.indexOf(selection);
            if (index >= 0) combo.setSelectedIndex(index + 1);
            combo.setToolTipText(visible.size() + " of " + rows.size() + " choices");
        } finally {
            updating = false;
        }
        if (!Objects.equals(before, selected())) change.run();
    }
}
