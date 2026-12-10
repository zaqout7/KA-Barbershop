package com.kabarbershop.desktop;

import com.kabarbershop.model.AppointmentStatus;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class Format {
    static final ZoneId SHOP_ZONE = ZoneId.of("Asia/Hebron");
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH);
    static final DateTimeFormatter COMPACT_DATE_TIME = DateTimeFormatter.ofPattern("dd MMM yy, HH:mm", Locale.ENGLISH);
    private static final NumberFormat AMOUNT = NumberFormat.getNumberInstance(Locale.US);

    static {
        AMOUNT.setMinimumFractionDigits(2);
        AMOUNT.setMaximumFractionDigits(2);
    }

    private Format() {}

    static String money(BigDecimal value) {
        return "ILS " + AMOUNT.format(value);
    }

    static String status(AppointmentStatus status) {
        return switch (status) {
            case UPCOMING -> "Upcoming";
            case COMPLETED -> "Completed";
            case CANCELED -> "Canceled";
            case NOT_ATTENDED -> "Not attended";
        };
    }

    static String channel(com.kabarbershop.model.BookingChannel channel) {
        return switch (channel) {
            case PHONE -> "Phone";
            case ONSITE -> "Onsite";
        };
    }

    static String timeWindow(LocalDateTime start, LocalDateTime end) {
        return TIME.format(start) + " – " + (start.toLocalDate().equals(end.toLocalDate())
                ? TIME.format(end) : DATE_TIME.format(end));
    }
}
