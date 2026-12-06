package com.verdant.app.utils;

import com.verdant.app.models.ParameterType;
import com.verdant.app.models.ThresholdConfig;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Consistent display formatting for timestamps, sensor readings, and ranges.
 */
public final class FormatUtils {

    private FormatUtils() {
    }

    public static String formatTimestamp(long millis) {
        if (millis <= 0L) {
            return "Never";
        }
        SimpleDateFormat fmt = new SimpleDateFormat("MMM d, yyyy · HH:mm:ss", Locale.US);
        return fmt.format(new Date(millis));
    }

    public static String formatShortTime(long millis) {
        if (millis <= 0L) {
            return "--:--:--";
        }
        SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss", Locale.US);
        return fmt.format(new Date(millis));
    }

    public static String formatDateOnly(long millis) {
        if (millis <= 0L) {
            return "--";
        }
        SimpleDateFormat fmt = new SimpleDateFormat("MMM d, yyyy", Locale.US);
        return fmt.format(new Date(millis));
    }

    public static String formatRelativeTime(long millis, long nowMillis) {
        if (millis <= 0L) {
            return "No data yet";
        }
        long diffSec = Math.max(0L, (nowMillis - millis) / 1000L);
        if (diffSec < 3) {
            return "Just now";
        }
        if (diffSec < 60) {
            return diffSec + "s ago";
        }
        long diffMin = diffSec / 60;
        if (diffMin < 60) {
            return diffMin + "m ago";
        }
        long diffHr = diffMin / 60;
        if (diffHr < 24) {
            return diffHr + "h ago";
        }
        return formatDateOnly(millis);
    }

    public static String formatParameterNumber(ParameterType type, Double value, boolean valid) {
        if (!valid || value == null || Double.isNaN(value)) {
            return "--";
        }
        switch (type) {
            case PH:
                return String.format(Locale.US, "%.2f", value);
            case WATER_TEMPERATURE:
            case AIR_TEMPERATURE:
                return String.format(Locale.US, "%.1f", value);
            case WATER_LEVEL:
            case HUMIDITY:
                return String.format(Locale.US, "%.0f", value);
            default:
                return String.format(Locale.US, "%.1f", value);
        }
    }

    public static String formatParameterValue(ParameterType type, Double value, boolean valid) {
        if (!valid || value == null || Double.isNaN(value)) {
            return "Unavailable";
        }
        String num = formatParameterNumber(type, value, true);
        if (type == ParameterType.PH) {
            return num + " pH";
        }
        return num + " " + type.getUnit();
    }

    public static String formatFlow(Double flowLpm, boolean valid) {
        if (!valid || flowLpm == null || Double.isNaN(flowLpm)) {
            return "Unavailable";
        }
        return String.format(Locale.US, "%.2f L/min", flowLpm);
    }

    public static String formatRange(ThresholdConfig cfg) {
        if (cfg == null) {
            return "--";
        }
        ParameterType type = cfg.getParameterType();
        if (type == ParameterType.WATER_LEVEL || type == ParameterType.HUMIDITY) {
            return String.format(Locale.US, "%.0f – %.0f %s",
                    cfg.getMinValue(), cfg.getMaxValue(), type.getUnit());
        }
        return String.format(Locale.US, "%.1f – %.1f %s",
                cfg.getMinValue(), cfg.getMaxValue(), type.getUnit());
    }
}
