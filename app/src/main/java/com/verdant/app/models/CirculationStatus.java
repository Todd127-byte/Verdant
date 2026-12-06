package com.verdant.app.models;

public enum CirculationStatus {
    NORMAL("Normal"),
    REDUCED("Reduced"),
    NO_FLOW("No Flow"),
    UNKNOWN("Unknown");

    private final String label;

    CirculationStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static CirculationStatus fromCode(String code) {
        if (code == null) {
            return UNKNOWN;
        }
        String normalized = code.trim().toUpperCase();
        switch (normalized) {
            case "NORMAL":
                return NORMAL;
            case "REDUCED":
                return REDUCED;
            case "NO_FLOW":
            case "NO FLOW":
            case "NONE":
                return NO_FLOW;
            default:
                return UNKNOWN;
        }
    }
}
