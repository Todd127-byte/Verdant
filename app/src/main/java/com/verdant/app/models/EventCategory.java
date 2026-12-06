package com.verdant.app.models;

public enum EventCategory {
    ELECTRICAL("Electrical Supply"),
    PUMP("NFT Pump"),
    CIRCULATION("Circulation"),
    BACKUP("Backup Power"),
    THRESHOLD("Threshold Alert"),
    SENSOR("Sensor Fault"),
    CONNECTION("Connection"),
    RECOVERY("Recovery");

    private final String label;

    EventCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
