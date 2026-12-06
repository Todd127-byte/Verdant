package com.verdant.app.models;

public enum ParameterStatus {
    NORMAL("Normal"),
    WARNING("Warning"),
    CRITICAL("Critical"),
    UNAVAILABLE("Unavailable"),
    DISABLED("Disabled");

    private final String label;

    ParameterStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
