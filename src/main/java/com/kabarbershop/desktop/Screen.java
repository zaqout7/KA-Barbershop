package com.kabarbershop.desktop;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

abstract class Screen extends JPanel {
    final DesktopWindow window;
    final ShopData data;
    final JPanel body = Theme.clear(new BorderLayout(0, 14));
    private final CardLayout layout = new CardLayout();
    private final JLabel messageTitle = Theme.label("", 20, Font.BOLD, Theme.CHARCOAL);
    private final JTextArea messageText = new JTextArea(3, 36);
    private final JButton connect;
    private final JButton retry;
    private final JLabel inlineError = Theme.label("", 13, Font.PLAIN, Theme.ALERT);
    private final JPanel controls = Theme.clear(new BorderLayout(0, 5));

    Screen(DesktopWindow window) {
        this.window = window;
        data = window.data;
        setLayout(layout);
        setOpaque(false);
        body.setBorder(Theme.inset(0, 0, 1, 0));
        add(body, "content");

        JPanel messageCard = new JPanel(new GridBagLayout());
        messageCard.setBackground(Theme.WHITE);
        messageCard.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        JPanel message = Theme.clear(new BorderLayout(0, 10));
        message.setBorder(Theme.inset(22, 22, 22, 22));
        messageText.setFont(Theme.font(14, Font.PLAIN));
        messageText.setName("Workspace feedback");
        messageText.setForeground(Theme.MUTED);
        messageText.setEditable(false);
        messageText.setOpaque(false);
        messageText.setLineWrap(true);
        messageText.setWrapStyleWord(true);
        messageText.setFocusable(false);
        message.add(messageTitle, BorderLayout.NORTH);
        message.add(messageText, BorderLayout.CENTER);
        connect = Theme.button("Database settings", Glyph.SETTINGS, true, window::openSettings);
        retry = Theme.button("Try again", Glyph.REFRESH, false, window::refresh);
        message.add(Controls.toolbar(connect, retry), BorderLayout.SOUTH);
        messageCard.add(message);
        add(messageCard, "message");
        addControls(Theme.clear(new BorderLayout()));
    }

    abstract void refresh();

    void addControls(JComponent toolbar) {
        controls.removeAll();
        controls.add(toolbar, BorderLayout.CENTER);
        inlineError.setVisible(!inlineError.getText().isEmpty());
        controls.add(inlineError, BorderLayout.SOUTH);
        body.add(controls, BorderLayout.NORTH);
    }

    void error(String message) {
        inlineError.setText(message);
        inlineError.setVisible(!message.isEmpty());
        controls.revalidate();
    }

    <T> void load(Supplier<T> work, Consumer<T> render) {
        window.load(this, work, render);
    }

    <T> void detail(Supplier<T> work, Consumer<T> render, Consumer<String> error) {
        window.detail(this, work, render, error);
    }

    void ready() {
        layout.show(this, "content");
    }

    void loading(String message) {
        showMessage("Loading", message, false, false);
    }

    void unavailable(String title, String message, boolean settings) {
        showMessage(title, message, settings, true);
    }

    private void showMessage(String title, String info, boolean settings, boolean retryable) {
        messageTitle.setText(title);
        messageText.setText(info);
        connect.setVisible(settings);
        retry.setVisible(retryable);
        layout.show(this, "message");
    }
}
