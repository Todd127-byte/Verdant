package com.verdant.app.models;

public enum DeviceConnectionStatus {
    ONLINE("Online"),
    OFFLINE("Offline"),
    STALE("Stale");

    private final String label;

    DeviceConnectionStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
