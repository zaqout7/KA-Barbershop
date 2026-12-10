package com.kabarbershop.desktop;

import com.kabarbershop.database.DatabaseException;
import com.kabarbershop.database.DatabaseSettings;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.Arrays;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;

final class SettingsDialog extends JDialog {
    private final DesktopWindow window;
    private final JTextField url = Controls.input("Database URL", 30);
    private final JTextField user = Controls.input("Database username", 24);
    private final JPasswordField password = new JPasswordField(24);
    private final JTextArea feedback = new JTextArea("Enter a PostgreSQL JDBC URL, username and password.", 3, 34);
    private final JButton connect;
    private final JButton environment;
    private final JButton cancel;

    SettingsDialog(DesktopWindow owner) {
        super(owner, "Database settings", true);
        window = owner;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        password.setName("Database password");
        password.getAccessibleContext().setAccessibleName("Database password");
        Theme.input(password);
        url.setToolTipText("For example jdbc:postgresql://localhost:5432/barbershop");
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Theme.IVORY);
        root.setBorder(Theme.inset(18, 22, 14, 22));
        var heading = Theme.clear(new BorderLayout(0, 4));
        heading.add(Theme.label("Database settings", 23, Font.BOLD, Theme.CHARCOAL), BorderLayout.NORTH);
        heading.add(Theme.muted("Connection settings are held for this session."), BorderLayout.SOUTH);
        root.add(heading, BorderLayout.NORTH);

        JPanel fields = Theme.clear(new GridLayout(0, 1, 0, 9));
        fields.add(field("PostgreSQL JDBC URL", url));
        fields.add(field("Username", user));
        fields.add(field("Password", password));
        root.add(fields, BorderLayout.CENTER);

        feedback.setEditable(false);
        feedback.setFocusable(false);
        feedback.setLineWrap(true);
        feedback.setWrapStyleWord(true);
        feedback.setOpaque(false);
        feedback.setFont(Theme.font(14, Font.PLAIN));
        feedback.setForeground(Theme.MUTED);
        feedback.setName("Connection feedback");

        connect = Theme.button("Connect", null, true, this::connect);
        environment = Theme.button("Use environment", null, false, this::useEnvironment);
        cancel = Theme.button("Cancel", null, false, this::dispose);
        JPanel actions = Theme.clear(new BorderLayout(0, 9));
        actions.add(feedback, BorderLayout.NORTH);
        actions.add(Controls.toolbar(connect, environment, cancel), BorderLayout.SOUTH);
        root.add(actions, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(connect);
        getRootPane().registerKeyboardAction(event -> {
            if (cancel.isEnabled()) {
                dispose();
            }
        }, KeyStroke.getKeyStroke("ESCAPE"), javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        pack();
        setMinimumSize(new Dimension(460, getHeight()));
        setLocationRelativeTo(owner);
    }

    private static JPanel field(String label, JTextField input) {
        var group = Theme.clear(new BorderLayout(0, 4));
        JLabel caption = Theme.text(label);
        caption.setLabelFor(input);
        group.add(caption, BorderLayout.NORTH);
        group.add(input, BorderLayout.CENTER);
        return group;
    }

    private void connect() {
        char[] secret = password.getPassword();
        try {
            DatabaseSettings settings = new DatabaseSettings(url.getText(), user.getText(), new String(secret));
            busy(true);
            window.saveConnection(settings, this::dispose, this::failed);
        } catch (DatabaseException error) {
            failed(error.getMessage());
        } finally {
            Arrays.fill(secret, '\0');
        }
    }

    private void useEnvironment() {
        busy(true);
        window.useEnvironment(this::dispose, this::failed);
    }

    private void failed(String message) {
        busy(false);
        feedback.setForeground(Theme.ALERT);
        feedback.setText(message);
    }

    private void busy(boolean active) {
        url.setEnabled(!active);
        user.setEnabled(!active);
        password.setEnabled(!active);
        connect.setEnabled(!active);
        environment.setEnabled(!active);
        cancel.setEnabled(!active);
        setDefaultCloseOperation(active ? DO_NOTHING_ON_CLOSE : DISPOSE_ON_CLOSE);
        if (active) {
            feedback.setForeground(Theme.MUTED);
            feedback.setText("Checking the connection…");
        }
    }

    @Override
    public void dispose() {
        password.setText("");
        super.dispose();
    }
}
