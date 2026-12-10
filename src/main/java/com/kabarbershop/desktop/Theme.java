package com.kabarbershop.desktop;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.FontUIResource;

final class Theme {
    static final Color CHARCOAL = new Color(0x222923);
    static final Color OLIVE = new Color(0x405841);
    static final Color IVORY = new Color(0xF6F5F1);
    static final Color WHITE = Color.WHITE;
    static final Color BORDER = new Color(0xDBDED6);
    static final Color MUTED = new Color(0x535B52);
    static final Color HOVER = new Color(0xF0F3ED);
    static final Color PALE = new Color(0xE7EDE3);
    static final Color STRIPE = new Color(0xFAFAF7);
    static final Color ON_DARK = new Color(0xDEE7DB);
    static final Color ALERT = new Color(0x8A342D);

    private static final String FAMILY = selectFamily();

    private Theme() {}

    static void install() {
        UIManager.getLookAndFeelDefaults().entrySet().stream()
                .filter(entry -> entry.getValue() instanceof FontUIResource)
                .map(entry -> entry.getKey()).toList()
                .forEach(key -> UIManager.put(key, new FontUIResource(font(14, Font.PLAIN))));
        UIManager.put("Panel.background", ui(IVORY));
        UIManager.put("Label.foreground", ui(CHARCOAL));
        UIManager.put("Button.foreground", ui(CHARCOAL));
        UIManager.put("TextField.caretForeground", ui(OLIVE));
        UIManager.put("TextField.selectionBackground", ui(PALE));
        UIManager.put("TextField.selectionForeground", ui(CHARCOAL));
        UIManager.put("ComboBox.disabledForeground", ui(MUTED));
        UIManager.put("ComboBox.disabledBackground", ui(IVORY));
        UIManager.put("List.selectionBackground", ui(PALE));
        UIManager.put("List.selectionForeground", ui(CHARCOAL));
        UIManager.put("TabbedPane.selected", ui(WHITE));
        UIManager.put("ToolTip.background", ui(WHITE));
    }

    static Font font(int size, int style) {
        return new Font(FAMILY, style, size);
    }

    static JLabel label(String text, int size, int style, Color color) {
        JLabel label = new JLabel();
        label.putClientProperty("html.disable", true);
        label.setText(text);
        label.setFont(font(size, style));
        label.setForeground(color);
        return label;
    }

    static JLabel text(String text) {
        return label(text, 14, Font.PLAIN, CHARCOAL);
    }

    static JLabel muted(String text) {
        return label(text, 13, Font.PLAIN, MUTED);
    }

    static JPanel clear(java.awt.LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    static Border inset(int top, int left, int bottom, int right) {
        return BorderFactory.createEmptyBorder(top, left, bottom, right);
    }

    static void input(JComponent input) {
        input.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER), inset(5, 8, 5, 8)));
        input.setBackground(WHITE);
        input.setForeground(CHARCOAL);
        input.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent event) {
                input.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(OLIVE), inset(5, 8, 5, 8)));
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent event) {
                input.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(BORDER), inset(5, 8, 5, 8)));
            }
        });
    }

    static JButton button(String label, Glyph glyph, boolean primary, Runnable action) {
        JButton button = new FlatButton(label, glyph == null ? null : new GlyphIcon(glyph, primary ? WHITE : OLIVE),
                primary ? OLIVE : WHITE, primary ? WHITE : CHARCOAL, primary ? OLIVE : BORDER);
        button.addActionListener(event -> action.run());
        return button;
    }

    static void combo(JComboBox<?> combo) {
        combo.setUI(new javax.swing.plaf.basic.BasicComboBoxUI() {
            @Override
            public void paintCurrentValue(java.awt.Graphics graphics, java.awt.Rectangle bounds, boolean focused) {
                @SuppressWarnings("unchecked")
                var renderer = (javax.swing.ListCellRenderer<Object>) comboBox.getRenderer();
                Component value = renderer.getListCellRendererComponent(listBox, comboBox.getSelectedItem(), -1, false, false);
                value.setFont(font(14, Font.PLAIN));
                value.setForeground(comboBox.isEnabled() ? CHARCOAL : MUTED);
                value.setBackground(!comboBox.isEnabled() ? IVORY : focused ? PALE : WHITE);
                currentValuePane.paintComponent(graphics, value, comboBox, bounds.x, bounds.y, bounds.width, bounds.height);
            }

            @Override protected JButton createArrowButton() {
                JButton button = new FlatButton("", new GlyphIcon(Glyph.CHEVRON, OLIVE, 14), WHITE, OLIVE, null);
                button.setBorder(inset(0, 4, 0, 4));
                button.setFocusable(false);
                return button;
            }
        });
        combo.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list,
                    Object value, int index, boolean selected, boolean focused) {
                putClientProperty("html.disable", true);
                var component = super.getListCellRendererComponent(list, value, index, selected, focused);
                setFont(font(14, Font.PLAIN));
                setForeground(CHARCOAL);
                setBackground(selected && index >= 0 ? PALE : WHITE);
                setBorder(inset(4, 6, 4, 5));
                return component;
            }
        });
        combo.setBackground(WHITE);
        combo.setForeground(CHARCOAL);
        combo.setBorder(BorderFactory.createLineBorder(BORDER));
        combo.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusGained(java.awt.event.FocusEvent event) {
                combo.setBorder(BorderFactory.createLineBorder(OLIVE));
            }

            @Override public void focusLost(java.awt.event.FocusEvent event) {
                combo.setBorder(BorderFactory.createLineBorder(BORDER));
            }
        });
    }

    static void scrollBar(JScrollBar bar) {
        bar.setUI(new javax.swing.plaf.basic.BasicScrollBarUI() {
            @Override protected JButton createDecreaseButton(int direction) { return spacer(); }
            @Override protected JButton createIncreaseButton(int direction) { return spacer(); }

            @Override protected void paintTrack(java.awt.Graphics graphics, JComponent component,
                                                java.awt.Rectangle bounds) {
                graphics.setColor(STRIPE);
                graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
            }

            @Override protected void paintThumb(java.awt.Graphics graphics, JComponent component,
                                                java.awt.Rectangle bounds) {
                if (bounds.isEmpty() || !component.isEnabled()) {
                    return;
                }
                graphics.setColor(component.hasFocus() || isThumbRollover() ? OLIVE : new Color(0xA1AB9E));
                graphics.fillRect(bounds.x + 2, bounds.y + 2, bounds.width - 4, bounds.height - 4);
            }

            private JButton spacer() {
                JButton button = new JButton();
                button.setMinimumSize(new Dimension(0, 0));
                button.setPreferredSize(new Dimension(0, 0));
                button.setMaximumSize(new Dimension(0, 0));
                button.setFocusable(false);
                return button;
            }
        });
        bar.setPreferredSize(new Dimension(11, 11));
    }

    static class FlatButton extends JButton {
        private final Color base;
        private final Color outline;

        FlatButton(String text, javax.swing.Icon icon, Color base, Color foreground, Color outline) {
            super(text, icon);
            this.base = base;
            this.outline = outline;
            setForeground(foreground);
            setFont(font(14, Font.BOLD));
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorder(inset(7, 12, 7, 12));
            setMargin(new Insets(0, 0, 0, 0));
            setIconTextGap(9);
            setHorizontalAlignment(SwingConstants.LEADING);
            setRolloverEnabled(true);
            setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        }

        Color fill() {
            if (getModel().isPressed()) {
                return base.darker();
            }
            return getModel().isRollover() ? blend(base, base.equals(WHITE) ? OLIVE : WHITE, 0.09) : base;
        }

        Color outline() {
            return outline;
        }

        @Override
        protected void paintComponent(java.awt.Graphics graphics) {
            graphics.setColor(fill());
            graphics.fillRect(0, 0, getWidth(), getHeight());
            if (outline() != null) {
                graphics.setColor(outline());
                graphics.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
            }
            super.paintComponent(graphics);
            if (isFocusOwner()) {
                graphics.setColor(getForeground());
                graphics.drawRect(2, 2, getWidth() - 5, getHeight() - 5);
            }
        }
    }

    private static Color blend(Color a, Color b, double fraction) {
        return new Color((int) (a.getRed() * (1 - fraction) + b.getRed() * fraction),
                (int) (a.getGreen() * (1 - fraction) + b.getGreen() * fraction),
                (int) (a.getBlue() * (1 - fraction) + b.getBlue() * fraction));
    }

    private static ColorUIResource ui(Color color) {
        return new ColorUIResource(color);
    }

    private static String selectFamily() {
        List<String> available = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getAvailableFontFamilyNames(Locale.ENGLISH));
        return List.of("Segoe UI", "Carlito", "Liberation Sans", Font.SANS_SERIF).stream()
                .filter(available::contains).findFirst().orElse(Font.SANS_SERIF);
    }
}
