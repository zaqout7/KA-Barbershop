package com.kabarbershop.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record DateRange(LocalDate startInclusive, LocalDate endExclusive) {
    public DateRange {
        if ((startInclusive == null) != (endExclusive == null)
                || startInclusive != null && !startInclusive.isBefore(endExclusive)) {
            throw new IllegalArgumentException("Supply a start date before the exclusive end date, or use all time.");
        }
    }

    public static DateRange allTime() {
        return new DateRange(null, null);
    }

    public static DateRange day(LocalDate date) {
        return new DateRange(date, date.plusDays(1));
    }

    public LocalDateTime startTime() {
        return startInclusive == null ? null : startInclusive.atStartOfDay();
    }

    public LocalDateTime endTime() {
        return endExclusive == null ? null : endExclusive.atStartOfDay();
    }
}
