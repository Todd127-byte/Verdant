package com.verdant.app.models;

public enum DataSourceMode {
    SIMULATION("simulation", "IoT Simulator (Local)"),
    FIREBASE("firebase", "Firebase Realtime Database");

    private final String code;
    private final String label;

    DataSourceMode(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static DataSourceMode fromCode(String code) {
        if ("firebase".equalsIgnoreCase(code)) {
            return FIREBASE;
        }
        return SIMULATION;
    }
}
