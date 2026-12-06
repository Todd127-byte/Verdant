package com.verdant.app.models;

public enum ElectricalStatus {
    AVAILABLE("Available"),
    INTERRUPTED("Interrupted"),
    UNKNOWN("Unknown");

    private final String label;

    ElectricalStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
