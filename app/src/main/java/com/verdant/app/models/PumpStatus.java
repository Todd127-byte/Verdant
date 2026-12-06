package com.verdant.app.models;

public enum PumpStatus {
    RUNNING("Running"),
    STOPPED("Stopped"),
    UNKNOWN("Unknown");

    private final String label;

    PumpStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
