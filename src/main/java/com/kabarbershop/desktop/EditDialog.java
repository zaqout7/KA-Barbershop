package com.kabarbershop.desktop;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;

final class EditDialog extends JDialog {
    record Option<T>(T item, String label) {
        @Override public String toString() { return label; }
    }

    private final DesktopWindow window;
    private final JPanel fields = Theme.clear(new GridBagLayout());
    private final JPanel extras = Controls.toolbar();
    private final JTextArea feedback = new JTextArea(2, 36);
    private final JButton submit;
    private final JButton close;
    private int row;
    private int loading;
    private boolean saving;
    private boolean valid = true;
    private boolean showingError;
    private String guidance = "";
    private Supplier<Supplier<String>> operation;

    EditDialog(DesktopWindow window, String title, String action) {
        super(window, title, true);
        this.window = window;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Theme.IVORY);
        root.setBorder(Theme.inset(16, 22, 14, 22));
        root.add(Theme.label(title, 22, Font.BOLD, Theme.CHARCOAL), BorderLayout.NORTH);
        root.add(fields, BorderLayout.CENTER);
        feedback.setBackground(Theme.IVORY);
        feedback.setFont(Theme.font(14, Font.PLAIN));
        feedback.setEditable(false);
        feedback.setLineWrap(true);
        feedback.setWrapStyleWord(true);
        feedback.setName("Form feedback");
        submit = Theme.button(action, null, true, this::submit);
        close = Theme.button("Cancel", null, false, this::dispose);
        JPanel footer = Theme.clear(new BorderLayout(0, 6));
        footer.add(extras, BorderLayout.NORTH);
        footer.add(feedback, BorderLayout.CENTER);
        footer.add(Controls.toolbar(submit, close), BorderLayout.SOUTH);
        root.add(footer, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(submit);
        getRootPane().registerKeyboardAction(event -> {
            var menus = javax.swing.MenuSelectionManager.defaultManager();
            if (menus.getSelectedPath().length > 0) menus.clearSelectedPath();
            else if (!saving) dispose();
        }, KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    JTextField text(String label, String value) {
        JTextField input = Controls.input(label, 29);
        input.setText(value);
        field(label, input);
        return input;
    }

    <T> JComboBox<Option<T>> choice(String label, List<T> values, Function<T, String> caption, String placeholder) {
        JComboBox<Option<T>> combo = new JComboBox<>();
        combo.setName(label);
        combo.getAccessibleContext().setAccessibleName(label);
        Theme.combo(combo);
        choices(combo, values, caption, placeholder);
        field(label, combo);
        return combo;
    }

    static <T> void choices(JComboBox<Option<T>> combo, List<T> values, Function<T, String> caption, String placeholder) {
        var model = new javax.swing.DefaultComboBoxModel<Option<T>>();
        if (placeholder != null) {
            model.addElement(new Option<>(null, placeholder));
        }
        values.forEach(item -> model.addElement(new Option<>(item, caption.apply(item))));
        combo.setModel(model);
    }

    static <T> T selected(JComboBox<Option<T>> combo) {
        int index = combo.getSelectedIndex();
        return index < 0 ? null : combo.getItemAt(index).item();
    }

    static <T> T require(T item, String message) {
        if (item == null) {
            throw new IllegalArgumentException(message);
        }
        return item;
    }

    void field(String label, JComponent component) {
        var caption = Theme.text(label);
        caption.setLabelFor(component);
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridy = row++;
        constraints.gridx = 0;
        constraints.anchor = GridBagConstraints.LINE_START;
        constraints.insets = new Insets(4, 0, 4, 14);
        fields.add(caption, constraints);
        constraints.gridx = 1;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(4, 0, 4, 0);
        fields.add(component, constraints);
        if (component instanceof javax.swing.text.JTextComponent input) {
            watch(input);
        } else if (component instanceof javax.swing.JScrollPane scroll
                && scroll.getViewport().getView() instanceof javax.swing.text.JTextComponent input) {
            watch(input);
        } else if (component instanceof JComboBox<?> combo) {
            combo.addActionListener(event -> clearError());
        }
    }

    void fieldVisible(JComponent input, boolean visible) {
        input.setVisible(visible);
        for (Component component : fields.getComponents()) {
            if (component instanceof javax.swing.JLabel label && label.getLabelFor() == input) {
                label.setVisible(visible);
            }
        }
    }

    private void watch(javax.swing.text.JTextComponent input) {
        input.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent event) { clearError(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent event) { clearError(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent event) { clearError(); }
        });
    }

    private void clearError() {
        if (showingError) {
            hint(guidance);
        }
    }

    void extra(JButton button) {
        extras.add(button);
    }

    void hint(String message) {
        guidance = message;
        showingError = false;
        feedback.setForeground(Theme.MUTED);
        feedback.setText(message);
    }

    private void failure(String message) {
        showingError = true;
        feedback.setForeground(Theme.ALERT);
        feedback.setText(message);
    }

    void valid(boolean ready) {
        valid = ready;
        updateSubmit();
    }

    <T> void fetch(Supplier<T> work, Consumer<T> complete) {
        loading++;
        updateSubmit();
        window.dialogQuery(work, value -> {
            loading--;
            if (isDisplayable()) {
                complete.accept(value);
                updateSubmit();
            }
        }, error -> {
            loading--;
            if (isDisplayable()) {
                failure(error);
                updateSubmit();
            }
        });
    }

    <T> void fetchWhenCurrent(Supplier<T> work, java.util.function.BooleanSupplier current, Consumer<T> complete) {
        window.dialogQuery(work, value -> {
            if (isDisplayable() && current.getAsBoolean()) complete.accept(value);
        }, error -> {
            if (isDisplayable() && current.getAsBoolean()) failure(error);
        });
    }

    void open(Supplier<Runnable> action) {
        openWithNotice(() -> {
            Runnable write = action.get();
            return () -> {
                write.run();
                return "Changes saved";
            };
        });
    }

    void openWithNotice(Supplier<Supplier<String>> action) {
        operation = action;
        updateSubmit();
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(window);
        setVisible(true);
    }

    private void updateSubmit() {
        submit.setEnabled(valid && !saving && loading == 0 && operation != null);
    }

    private void submit() {
        if (!submit.isEnabled() || saving) {
            return;
        }
        Supplier<String> work;
        try {
            work = operation.get();
        } catch (IllegalArgumentException error) {
            failure(error.getMessage());
            return;
        }
        saving = true;
        updateSubmit();
        close.setEnabled(false);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        Map<Component, Boolean> enabled = new IdentityHashMap<>();
        disable(fields, enabled);
        disable(extras, enabled);
        showingError = false;
        feedback.setForeground(Theme.MUTED);
        feedback.setText("Saving to PostgreSQL…");
        window.save(work, this::dispose, error -> {
            saving = false;
            enabled.forEach(Component::setEnabled);
            close.setEnabled(true);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            failure(error);
            updateSubmit();
        });
    }

    private static void disable(Container parent, Map<Component, Boolean> enabled) {
        for (Component child : parent.getComponents()) {
            enabled.put(child, child.isEnabled());
            child.setEnabled(false);
            if (child instanceof Container container) {
                disable(container, enabled);
            }
        }
    }

    static void confirm(DesktopWindow window, String title, String explanation, String action, Runnable work) {
        EditDialog dialog = new EditDialog(window, title, action);
        dialog.hint(explanation);
        dialog.getRootPane().setDefaultButton(dialog.close);
        dialog.open(() -> work);
    }
}
