package com.verdant.app.models;

public enum EventStatus {
    ACTIVE("Active"),
    RESOLVED("Resolved");

    private final String label;

    EventStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
