package com.kabarbershop.desktop;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;

final class RecordDialog {
    record Field(String label, String value) {}
    record Action(String label, Runnable run) {}

    private RecordDialog() {}

    static void show(DesktopWindow owner, String title, List<Field> fields, String notes) {
        show(owner, title, fields, notes, List.of());
    }

    static void show(DesktopWindow owner, String title, List<Field> fields, String notes, List<Action> actions) {
        var dialog = new JDialog(owner, title, true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Theme.IVORY);
        root.setBorder(Theme.inset(18, 20, 14, 20));
        root.add(Theme.label(title, 22, Font.BOLD, Theme.CHARCOAL), BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridBagLayout());
        grid.setBackground(Theme.WHITE);
        grid.setBorder(javax.swing.BorderFactory.createLineBorder(Theme.BORDER));
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridy = 0;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(5, 10, 5, 12);
        for (Field field : fields) {
            constraints.gridx = 0;
            constraints.weightx = 0;
            grid.add(Theme.muted(field.label()), constraints);
            constraints.gridx = 1;
            constraints.weightx = 1;
            grid.add(Theme.text(field.value()), constraints);
            constraints.gridy++;
        }
        JPanel contents = Theme.clear(new BorderLayout(0, 8));
        contents.add(grid, BorderLayout.NORTH);
        if (notes != null) {
            var text = new JTextArea(notes, 4, 34);
            text.setEditable(false);
            text.setLineWrap(true);
            text.setWrapStyleWord(true);
            text.setFont(Theme.font(14, Font.PLAIN));
            text.setBorder(Theme.inset(8, 8, 8, 8));
            var scroll = new JScrollPane(text);
            scroll.setBorder(javax.swing.BorderFactory.createLineBorder(Theme.BORDER));
            contents.add(Controls.section("Comments", scroll), BorderLayout.CENTER);
        }
        root.add(contents, BorderLayout.CENTER);
        var close = Theme.button("Close", null, true, dialog::dispose);
        var controls = Controls.toolbar();
        for (Action action : actions) controls.add(Theme.button(action.label(), null, false, () -> {
            dialog.dispose();
            action.run().run();
        }));
        controls.add(close);
        root.add(controls, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(close);
        dialog.getRootPane().registerKeyboardAction(event -> dialog.dispose(), KeyStroke.getKeyStroke("ESCAPE"),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.pack();
        dialog.setMinimumSize(new Dimension(420, dialog.getHeight()));
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }
}
