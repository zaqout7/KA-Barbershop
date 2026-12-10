package com.kabarbershop.desktop;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.Icon;

final class GlyphIcon implements Icon {
    private final Glyph glyph;
    private final Color ink;
    private final int size;

    GlyphIcon(Glyph glyph, Color ink) {
        this(glyph, ink, 17);
    }

    GlyphIcon(Glyph glyph, Color ink, int size) {
        this.glyph = glyph;
        this.ink = ink;
        this.size = size;
    }

    @Override public int getIconWidth() { return size; }
    @Override public int getIconHeight() { return size; }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(x, y);
        g.scale(size / 20.0, size / 20.0);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke(1.45f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(ink);
        switch (glyph) {
            case SCISSORS -> scissors(g);
            case OVERVIEW -> {
                g.drawRect(3, 3, 14, 14);
                g.drawLine(3, 8, 17, 8);
                g.drawLine(9, 8, 9, 17);
            }
            case CALENDAR -> {
                g.drawRect(3, 5, 14, 12);
                g.drawLine(3, 9, 17, 9);
                g.drawLine(7, 3, 7, 6);
                g.drawLine(13, 3, 13, 6);
            }
            case CUSTOMERS -> {
                g.drawOval(5, 3, 5, 5);
                g.drawArc(2, 10, 12, 8, 0, 180);
                g.drawArc(11, 4, 5, 5, -90, 190);
                g.drawArc(12, 10, 6, 7, 0, 90);
            }
            case BARBER -> {
                g.drawOval(7, 3, 6, 6);
                g.drawArc(3, 11, 14, 9, 0, 180);
                g.drawLine(8, 12, 10, 15);
                g.drawLine(12, 12, 10, 15);
            }
            case SERVICES -> {
                g.drawRect(3, 4, 14, 12);
                g.drawLine(7, 8, 14, 8);
                g.drawLine(7, 12, 12, 12);
            }
            case CLOCK -> {
                g.drawOval(3, 3, 14, 14);
                g.drawLine(10, 6, 10, 10);
                g.drawLine(10, 10, 13, 12);
            }
            case REPORTS -> {
                g.drawLine(3, 3, 3, 17);
                g.drawLine(3, 17, 17, 17);
                g.drawLine(7, 14, 7, 10);
                g.drawLine(11, 14, 11, 6);
                g.drawLine(15, 14, 15, 8);
            }
            case REVIEWS -> {
                g.drawPolygon(new int[]{3, 17, 17, 9, 5, 5, 3}, new int[]{4, 4, 14, 14, 17, 14, 14}, 7);
                g.drawLine(7, 8, 13, 8);
                g.drawLine(7, 11, 11, 11);
            }
            case SETTINGS -> {
                g.drawLine(3, 5, 17, 5);
                g.drawLine(3, 10, 17, 10);
                g.drawLine(3, 15, 17, 15);
                g.drawLine(7, 3, 7, 7);
                g.drawLine(13, 8, 13, 12);
                g.drawLine(8, 13, 8, 17);
            }
            case REFRESH -> {
                g.drawArc(4, 4, 12, 12, 40, 295);
                g.drawLine(15, 3, 15, 7);
                g.drawLine(15, 7, 11, 7);
            }
            case CHEVRON -> {
                g.drawLine(5, 8, 10, 13);
                g.drawLine(10, 13, 15, 8);
            }
        }
        g.dispose();
    }

    private static void scissors(Graphics2D g) {
        g.drawOval(2, 12, 5, 5);
        g.drawOval(13, 12, 5, 5);
        g.drawLine(6, 13, 15, 3);
        g.drawLine(14, 13, 5, 3);
    }
}
