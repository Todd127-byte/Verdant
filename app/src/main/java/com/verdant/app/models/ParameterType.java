package com.verdant.app.models;

/**
 * Monitored environmental and nutrient-reservoir parameters with default threshold limits
 * and physical validation bounds.
 */
public enum ParameterType {
    PH("pH Level", "pH", 5.5, 6.5, 0.0, 14.0,
            "Nutrient solution acidity/alkalinity balance (0.0 - 14.0 pH)"),
    WATER_TEMPERATURE("Water Temperature", "°C", 18.0, 25.0, -5.0, 60.0,
            "Nutrient reservoir solution temperature in Celsius"),
    WATER_LEVEL("Water Level", "%", 40.0, 95.0, 0.0, 100.0,
            "Nutrient reservoir fill capacity percentage"),
    AIR_TEMPERATURE("Air Temperature", "°C", 18.0, 30.0, -10.0, 70.0,
            "Growing area ambient air temperature in Celsius"),
    HUMIDITY("Relative Humidity", "%", 50.0, 80.0, 0.0, 100.0,
            "Growing area ambient relative humidity percentage");

    private final String displayName;
    private final String unit;
    private final double defaultMin;
    private final double defaultMax;
    private final double absoluteMin;
    private final double absoluteMax;
    private final String description;

    ParameterType(String displayName, String unit, double defaultMin, double defaultMax,
                  double absoluteMin, double absoluteMax, String description) {
        this.displayName = displayName;
        this.unit = unit;
        this.defaultMin = defaultMin;
        this.defaultMax = defaultMax;
        this.absoluteMin = absoluteMin;
        this.absoluteMax = absoluteMax;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getUnit() {
        return unit;
    }

    public double getDefaultMin() {
        return defaultMin;
    }

    public double getDefaultMax() {
        return defaultMax;
    }

    public double getAbsoluteMin() {
        return absoluteMin;
    }

    public double getAbsoluteMax() {
        return absoluteMax;
    }

    public String getDescription() {
        return description;
    }
}
