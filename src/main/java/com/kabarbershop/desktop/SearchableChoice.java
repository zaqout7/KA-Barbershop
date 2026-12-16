package com.kabarbershop.desktop;

import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;
import javax.swing.JComboBox;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicComboBoxEditor;

/** An editable Swing choice whose text filters the dropdown by label. */
final class SearchableChoice<T> {
    private final JComboBox<EditDialog.Option<T>> combo = new JComboBox<>();
    private final JTextField input;
    private final Function<T, String> label;
    private final boolean selectOnlyOption;
    private java.util.function.BiPredicate<T, String> filter;
    private String query = "";
    private List<T> rows = List.of();
    private List<T> matches = List.of();
    private T selection;
    private String prompt;
    private Runnable change = () -> {};
    private boolean updating;
    private long revision;

    SearchableChoice(EditDialog dialog, String name, Function<T, String> label, String prompt) {
        this(dialog, name, label, prompt, false);
    }

    SearchableChoice(EditDialog dialog, String name, Function<T, String> label, String prompt, boolean selectOnlyOption) {
        this.label = label;
        this.prompt = prompt;
        this.selectOnlyOption = selectOnlyOption;
        filter = (item, text) -> contains(label.apply(item), text);
        combo.setName(name);
        combo.getAccessibleContext().setAccessibleName(name);
        Theme.combo(combo);
        combo.setPrototypeDisplayValue(new EditDialog.Option<>(null, "Choose a compatible selection"));
        combo.setEditable(true);
        combo.setEditor(new BasicComboBoxEditor() {
            @Override public void setItem(Object item) {
                if (updating) return;
                updating = true;
                try {
                    super.setItem(item);
                } finally {
                    updating = false;
                }
            }

            @Override public Object getItem() {
                return combo.getSelectedItem();
            }
        });
        input = (JTextField) combo.getEditor().getEditorComponent();
        input.setFont(Theme.font(14, java.awt.Font.PLAIN));
        input.setName("Search " + name.toLowerCase(Locale.ROOT));
        input.getAccessibleContext().setAccessibleName("Search " + name.toLowerCase(Locale.ROOT));
        input.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent event) {
                if (selection != null || combo.getSelectedIndex() == 0) input.selectAll();
            }
        });
        input.registerKeyboardAction(event -> moveHighlight(1), javax.swing.KeyStroke.getKeyStroke("DOWN"), JTextField.WHEN_FOCUSED);
        input.registerKeyboardAction(event -> moveHighlight(-1), javax.swing.KeyStroke.getKeyStroke("UP"), JTextField.WHEN_FOCUSED);
        input.registerKeyboardAction(event -> accept(), javax.swing.KeyStroke.getKeyStroke("ENTER"), JTextField.WHEN_FOCUSED);
        input.registerKeyboardAction(event -> {
            if (combo.isPopupVisible()) combo.hidePopup();
            else dialog.dispatchEvent(new java.awt.event.WindowEvent(dialog, java.awt.event.WindowEvent.WINDOW_CLOSING));
        }, javax.swing.KeyStroke.getKeyStroke("ESCAPE"), JTextField.WHEN_FOCUSED);
        Controls.onText(input, this::typing);
        combo.addActionListener(event -> choiceChanged());
        dialog.field(name, combo);
        rows(List.of(), prompt, null);
    }

    T selected() { return selection; }
    String query() { return query; }

    void matching(java.util.function.BiPredicate<T, String> lookup) { filter = lookup; }

    void choose(T item) { rows(rows, prompt, item); }

    private void moveHighlight(int by) {
        if (!combo.isPopupVisible()) combo.showPopup();
        if (combo.getUI().getAccessibleChild(combo, 0) instanceof javax.swing.plaf.basic.ComboPopup popup
                && popup.getList().getModel().getSize() > 1) {
            var list = popup.getList();
            int current = list.getSelectedIndex();
            int next = current < 1 && by < 0 ? list.getModel().getSize() - 1
                    : Math.clamp(current + by, 1, list.getModel().getSize() - 1);
            list.setSelectedIndex(next);
            list.ensureIndexIsVisible(next);
        }
    }

    private void accept() {
        T chosen = null;
        if (combo.isPopupVisible() && combo.getUI().getAccessibleChild(combo, 0) instanceof javax.swing.plaf.basic.ComboPopup popup) {
            Object pointed = popup.getList().getSelectedValue();
            if (pointed instanceof EditDialog.Option<?> option && option.item() != null) {
                chosen = matches.stream().filter(item -> item.equals(option.item())).findFirst().orElse(null);
            }
        }
        if (chosen == null) {
            var exact = matches.stream().filter(item -> label.apply(item).equalsIgnoreCase(query)).toList();
            if (exact.size() == 1) chosen = exact.getFirst();
            else if (matches.size() == 1 && !query.isBlank()) chosen = matches.getFirst();
        }
        if (chosen != null) {
            combo.hidePopup();
            choose(chosen);
        }
    }

    void onChange(Runnable action) { change = action; }

    void rows(List<T> values, String placeholder, T selected) {
        revision++;
        query = "";
        rows = List.copyOf(values);
        matches = rows;
        prompt = placeholder;
        T choice = selected != null && rows.contains(selected) ? selected
                : selectOnlyOption && rows.size() == 1 ? rows.getFirst() : null;
        updating = true;
        try {
            EditDialog.choices(combo, rows, label, prompt);
            combo.setSelectedIndex(choice == null ? 0 : rows.indexOf(choice) + 1);
            input.setText(choice == null ? prompt : label.apply(choice));
            resultsHint();
        } finally {
            updating = false;
        }
        select(choice);
    }

    void visible(EditDialog dialog, boolean visible) { dialog.fieldVisible(combo, visible); }

    void enabled(boolean enabled) {
        if (!enabled) combo.hidePopup();
        combo.setEnabled(enabled);
    }

    private void typing() {
        if (updating) return;
        long request = ++revision;
        SwingUtilities.invokeLater(() -> {
            if (request != revision || !combo.isEnabled()) return;
            query = input.getText().strip();
            matches = rows.stream().filter(item -> query.isEmpty() || filter.test(item, query)).toList();
            updating = true;
            try {
                EditDialog.choices(combo, matches, label, matches.isEmpty() ? "No matching choices" : prompt);
                combo.setSelectedIndex(-1);
                resultsHint();
            } finally {
                updating = false;
            }
            if (input.isFocusOwner() && combo.isShowing()) combo.showPopup();
            select(null);
        });
    }

    private void choiceChanged() {
        if (updating) return;
        int index = combo.getSelectedIndex();
        if (index < 0) return;
        T item = combo.getItemAt(index).item();
        if (matches == rows) {
            revision++;
            select(item);
        } else {
            rows(rows, prompt, item);
        }
    }

    private EditDialog.Option<T> option(T item) { return new EditDialog.Option<>(item, label.apply(item)); }

    private void select(T item) {
        T previous = selection;
        selection = item;
        if (!Objects.equals(previous, item)) change.run();
    }

    private void resultsHint() {
        String hint = matches.isEmpty() && !rows.isEmpty() ? "No matches. Clear or change the search."
                : matches.size() + " of " + rows.size() + " choices. Type to search.";
        combo.setToolTipText(hint);
        input.setToolTipText(hint);
    }

    private static boolean contains(String label, String text) {
        return label.toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT));
    }
}
