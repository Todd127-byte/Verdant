package com.verdant.app.models;

public enum BackupStatus {
    ACTIVE("Active"),
    INACTIVE("Inactive"),
    UNAVAILABLE("Unavailable");

    private final String label;

    BackupStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
