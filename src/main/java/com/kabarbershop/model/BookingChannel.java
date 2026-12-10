package com.kabarbershop.model;

public enum BookingChannel {
    PHONE("phone"),
    ONSITE("onsite");

    private final String databaseValue;

    BookingChannel(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    public String databaseValue() {
        return databaseValue;
    }

    public static BookingChannel fromDatabase(String value) {
        for (BookingChannel channel : values()) {
            if (channel.databaseValue.equals(value)) {
                return channel;
            }
        }
        throw new IllegalArgumentException("Unknown booking channel.");
    }
}
