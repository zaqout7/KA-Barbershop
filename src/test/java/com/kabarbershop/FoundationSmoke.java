package com.kabarbershop;

import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

public final class FoundationSmoke {
    private FoundationSmoke() {
    }

    public static void main(String[] args) throws Exception {
        verifyJdbc();
        verifySwing(Path.of(args[0]));
    }

    private static void verifyJdbc() throws Exception {
        DriverManager.setLoginTimeout(5);
        try (var connection = DriverManager.getConnection(System.getenv("KA_SMOKE_JDBC_URL"),
                "postgres", System.getenv("KA_SMOKE_DB_PASSWORD"));
             var query = connection.prepareStatement("""
                     SELECT count(*), sum(price), sum(commission_amount), current_setting('TimeZone')
                     FROM appointment WHERE status = ?
                     """)) {
            query.setString(1, "completed");
            try (var result = query.executeQuery()) {
                require(result.next(), "The JDBC query returned no rows");
                require(result.getInt(1) == 5, "Expected five completed appointments");
                require(result.getBigDecimal(2).compareTo(new BigDecimal("113.00")) == 0,
                        "Unexpected completed appointment total");
                require(result.getBigDecimal(3).compareTo(new BigDecimal("49.20")) == 0,
                        "Unexpected completed commission total");
                require(result.getString(4).equals("Asia/Hebron"), "Unexpected shop time zone");
            }
            var metadata = connection.getMetaData();
            require(metadata.getDatabaseProductName().equals("PostgreSQL"), "Expected a native PostgreSQL server");
            System.out.printf("JDBC %s connected to PostgreSQL %s with SCRAM authentication%n",
                    metadata.getDriverVersion(), metadata.getDatabaseProductVersion());
        }
    }

    private static void verifySwing(Path screenshot) throws Exception {
        require(!GraphicsEnvironment.isHeadless(), "Swing requires a display");
        AtomicReference<JFrame> frame = new AtomicReference<>();
        AtomicReference<Rectangle> bounds = new AtomicReference<>();
        BarbershopApp.main(new String[0]);
        try {
            SwingUtilities.invokeAndWait(() -> {
                JFrame window = Arrays.stream(Window.getWindows())
                        .filter(JFrame.class::isInstance).map(JFrame.class::cast)
                        .filter(JFrame::isShowing).findFirst().orElseThrow();
                frame.set(window);
                require(window.getTitle().equals("K&A Barbershop"), "Unexpected window title");
                var content = window.getContentPane();
                bounds.set(new Rectangle(content.getLocationOnScreen(), content.getSize()));
            });
            Robot robot = new Robot();
            robot.waitForIdle();
            BufferedImage image = robot.createScreenCapture(bounds.get());
            require(image.getWidth() >= 560 && image.getHeight() >= 300, "Window is unexpectedly small");
            require(pixelCount(image, 0x222923) > 1_000, "Charcoal sidebar did not render");
            require(pixelCount(image, 0xF6F5F1) > 1_000, "Ivory background did not render");
            require(pixelCount(image, 0xFFFFFF) > 1_000, "White settings surface did not render");
            require(pixelCount(image, 0x405841) > 10, "Olive navigation accent did not render");
            require(ImageIO.write(image, "png", screenshot.toFile()), "PNG writer is unavailable");
            System.out.println("Swing application launched and rendered under Xvfb: " + screenshot);
        } finally {
            if (frame.get() != null) {
                SwingUtilities.invokeAndWait(frame.get()::dispose);
            }
        }
    }

    private static long pixelCount(BufferedImage image, int rgb) {
        final int mask = 0xFFFFFF;
        long count = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) & mask) == rgb) {
                    count++;
                }
            }
        }
        return count;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
