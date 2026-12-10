package com.kabarbershop.model;

public enum AppointmentStatus {
    UPCOMING("upcoming"),
    COMPLETED("completed"),
    CANCELED("canceled"),
    NOT_ATTENDED("not attended");

    private final String databaseValue;

    AppointmentStatus(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    public String databaseValue() {
        return databaseValue;
    }

    public static AppointmentStatus fromDatabase(String value) {
        for (AppointmentStatus status : values()) {
            if (status.databaseValue.equals(value)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown appointment status.");
    }
}
