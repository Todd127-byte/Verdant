package com.verdant.app.models;

public enum TrendDirection {
    UP("Rising"),
    DOWN("Falling"),
    STEADY("Steady"),
    UNKNOWN("No trend");

    private final String label;

    TrendDirection(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
