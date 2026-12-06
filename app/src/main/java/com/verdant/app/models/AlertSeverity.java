package com.verdant.app.models;

public enum AlertSeverity {
    INFORMATION("Information"),
    WARNING("Warning"),
    CRITICAL("Critical"),
    RESOLVED("Resolved");

    private final String label;

    AlertSeverity(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
