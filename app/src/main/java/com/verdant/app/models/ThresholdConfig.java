package com.verdant.app.models;

import java.util.Locale;

/**
 * Editable threshold limits and enabled state for a single monitored parameter.
 */
public class ThresholdConfig {
    private ParameterType parameterType;
    private double minValue;
    private double maxValue;
    private boolean enabled;

    public ThresholdConfig() {
    }

    public ThresholdConfig(ParameterType parameterType, double minValue, double maxValue, boolean enabled) {
        this.parameterType = parameterType;
        this.minValue = minValue;
        this.maxValue = maxValue;
        this.enabled = enabled;
    }

    public static ThresholdConfig createDefault(ParameterType type) {
        return new ThresholdConfig(type, type.getDefaultMin(), type.getDefaultMax(), true);
    }

    public ParameterType getParameterType() {
        return parameterType;
    }

    public void setParameterType(ParameterType parameterType) {
        this.parameterType = parameterType;
    }

    public double getMinValue() {
        return minValue;
    }

    public void setMinValue(double minValue) {
        this.minValue = minValue;
    }

    public double getMaxValue() {
        return maxValue;
    }

    public void setMaxValue(double maxValue) {
        this.maxValue = maxValue;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Validates that min < max and both fall within physical bounds for the parameter.
     * Returns null when valid, or a user-facing error message when invalid.
     */
    public String validate() {
        if (parameterType == null) {
            return "Unknown parameter type.";
        }
        if (Double.isNaN(minValue) || Double.isInfinite(minValue)
                || Double.isNaN(maxValue) || Double.isInfinite(maxValue)) {
            return parameterType.getDisplayName() + ": enter valid numbers.";
        }
        if (minValue < parameterType.getAbsoluteMin() || maxValue > parameterType.getAbsoluteMax()) {
            return String.format(Locale.US,
                    "%s must stay within %.1f to %.1f %s.",
                    parameterType.getDisplayName(),
                    parameterType.getAbsoluteMin(),
                    parameterType.getAbsoluteMax(),
                    parameterType.getUnit());
        }
        if (minValue >= maxValue) {
            return parameterType.getDisplayName() + ": minimum must be lower than maximum.";
        }
        return null;
    }

    public ThresholdConfig copy() {
        return new ThresholdConfig(parameterType, minValue, maxValue, enabled);
    }
}
