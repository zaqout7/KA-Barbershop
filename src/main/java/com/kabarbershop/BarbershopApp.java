package com.kabarbershop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Currency;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

public final class BarbershopApp {
    private static final Color SIDEBAR = new Color(0x222923);
    private static final Color ACCENT = new Color(0x405841);
    private static final Color BACKGROUND = new Color(0xF6F5F1);
    private static final Color BORDER = new Color(0xDDDFD8);
    private static final Color MUTED = new Color(0x535B52);
    private static final Currency SHOP_CURRENCY = Currency.getInstance("ILS");
    private static final ZoneId SHOP_ZONE = ZoneId.of("Asia/Hebron");

    private BarbershopApp() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> createWindow().setVisible(true));
    }

    static JFrame createWindow() {
        String fontFamily = selectFontFamily();
        JFrame window = new JFrame("KA Barbershop");
        window.setLocale(Locale.ENGLISH);
        window.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);

        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(SIDEBAR);
        sidebar.setPreferredSize(new Dimension(184, 0));
        sidebar.setBorder(BorderFactory.createEmptyBorder(25, 20, 24, 20));
        sidebar.add(label("KA Barbershop", fontFamily, Font.BOLD, 17, Color.WHITE), BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(0, 18));
        content.setBackground(BACKGROUND);
        content.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));
        content.add(label("Shop settings", fontFamily, Font.BOLD, 23, SIDEBAR), BorderLayout.NORTH);

        JPanel settings = new JPanel(new BorderLayout());
        settings.setBackground(Color.WHITE);
        settings.setBorder(BorderFactory.createLineBorder(BORDER));
        settings.add(settingsRow("Currency", SHOP_CURRENCY.getCurrencyCode(), fontFamily), BorderLayout.NORTH);
        settings.add(settingsRow("Time zone", SHOP_ZONE.getId(), fontFamily), BorderLayout.CENTER);

        JPanel settingsArea = new JPanel();
        settingsArea.setOpaque(false);
        settingsArea.setLayout(new BoxLayout(settingsArea, BoxLayout.Y_AXIS));
        settings.setMaximumSize(new Dimension(Integer.MAX_VALUE, settings.getPreferredSize().height));
        settingsArea.add(settings);
        content.add(settingsArea, BorderLayout.CENTER);

        window.add(sidebar, BorderLayout.WEST);
        window.add(content, BorderLayout.CENTER);
        window.setMinimumSize(new Dimension(560, 300));
        window.setSize(760, 420);
        window.setLocationRelativeTo(null);
        return window;
    }

    private static JPanel settingsRow(String name, String value, String family) {
        JPanel row = new JPanel(new BorderLayout(16, 0));
        row.setOpaque(false);
        row.setBorder(BorderFactory.createEmptyBorder(10, 15, 10, 15));
        row.add(label(name, family, Font.PLAIN, 14, MUTED), BorderLayout.LINE_START);
        row.add(label(value, family, Font.BOLD, 14, ACCENT), BorderLayout.LINE_END);
        return row;
    }

    private static JLabel label(String text, String family, int style, int size, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(new Font(family, style, size));
        label.setForeground(color);
        return label;
    }

    private static String selectFontFamily() {
        var availableFamilies = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getAvailableFontFamilyNames(Locale.ENGLISH));
        for (String family : new String[]{"Segoe UI", "Carlito", "Liberation Sans"}) {
            if (availableFamilies.contains(family)) {
                return family;
            }
        }
        return Font.SANS_SERIF;
    }
}
