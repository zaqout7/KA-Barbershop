package com.kabarbershop;

import com.kabarbershop.desktop.DesktopWindow;
import javax.swing.SwingUtilities;

public final class BarbershopApp {
    private BarbershopApp() {}

    public static void main(String[] args) {
        SwingUtilities.invokeLater(DesktopWindow::open);
    }
}
