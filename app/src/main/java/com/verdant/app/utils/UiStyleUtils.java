package com.verdant.app.utils;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.verdant.app.R;
import com.verdant.app.models.AlertSeverity;
import com.verdant.app.models.BackupStatus;
import com.verdant.app.models.CirculationStatus;
import com.verdant.app.models.DeviceConnectionStatus;
import com.verdant.app.models.ElectricalStatus;
import com.verdant.app.models.EventStatus;
import com.verdant.app.models.ParameterStatus;
import com.verdant.app.models.PumpStatus;

/**
 * Shared semantic pill and icon-badge styling helpers keeping visual status cues
 * consistent across Dashboard, Notifications, History, and Event Details.
 */
public final class UiStyleUtils {

    private UiStyleUtils() {
    }

    public enum Tone {
        NORMAL,
        WARNING,
        CRITICAL,
        INFO,
        NEUTRAL
    }

    public static void styleStatusPill(TextView pill, String label, Tone tone) {
        if (pill == null) {
            return;
        }
        Context ctx = pill.getContext();
        pill.setText(label);

        int bgRes;
        int borderRes;
        int textRes;
        switch (tone) {
            case NORMAL:
                bgRes = R.color.status_normal_bg;
                borderRes = R.color.status_normal_border;
                textRes = R.color.status_normal_text;
                break;
            case WARNING:
                bgRes = R.color.status_warning_bg;
                borderRes = R.color.status_warning_border;
                textRes = R.color.status_warning_text;
                break;
            case CRITICAL:
                bgRes = R.color.status_critical_bg;
                borderRes = R.color.status_critical_border;
                textRes = R.color.status_critical_text;
                break;
            case INFO:
                bgRes = R.color.status_info_bg;
                borderRes = R.color.status_info_border;
                textRes = R.color.status_info_text;
                break;
            case NEUTRAL:
            default:
                bgRes = R.color.status_unknown_bg;
                borderRes = R.color.status_unknown_border;
                textRes = R.color.status_unknown_text;
                break;
        }

        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(ctx.getResources().getDisplayMetrics().density * 100f);
        drawable.setColor(ContextCompat.getColor(ctx, bgRes));
        drawable.setStroke(
                Math.max(1, Math.round(ctx.getResources().getDisplayMetrics().density)),
                ContextCompat.getColor(ctx, borderRes));
        pill.setBackground(drawable);
        pill.setTextColor(ContextCompat.getColor(ctx, textRes));
    }

    public static void styleIconBadge(ImageView iconView, Tone tone) {
        if (iconView == null) {
            return;
        }
        Context ctx = iconView.getContext();
        int bgRes;
        int fgRes;
        switch (tone) {
            case NORMAL:
                bgRes = R.color.status_normal_bg;
                fgRes = R.color.status_normal_dot;
                break;
            case WARNING:
                bgRes = R.color.status_warning_bg;
                fgRes = R.color.status_warning_dot;
                break;
            case CRITICAL:
                bgRes = R.color.status_critical_bg;
                fgRes = R.color.status_critical_dot;
                break;
            case INFO:
                bgRes = R.color.verdant_blue_soft;
                fgRes = R.color.verdant_blue;
                break;
            case NEUTRAL:
            default:
                bgRes = R.color.status_unknown_bg;
                fgRes = R.color.status_unknown_dot;
                break;
        }
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(ctx.getResources().getDisplayMetrics().density * 10f);
        bg.setColor(ContextCompat.getColor(ctx, bgRes));
        iconView.setBackground(bg);
        ImageViewCompat.setImageTintList(
                iconView, ColorStateList.valueOf(ContextCompat.getColor(ctx, fgRes)));
    }

    public static void styleCustomIconBadge(ImageView iconView, int bgColorRes, int fgColorRes) {
        if (iconView == null) {
            return;
        }
        Context ctx = iconView.getContext();
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(ctx.getResources().getDisplayMetrics().density * 10f);
        bg.setColor(ContextCompat.getColor(ctx, bgColorRes));
        iconView.setBackground(bg);
        ImageViewCompat.setImageTintList(
                iconView, ColorStateList.valueOf(ContextCompat.getColor(ctx, fgColorRes)));
    }

    public static Tone toneForParameter(ParameterStatus status) {
        if (status == null) {
            return Tone.NEUTRAL;
        }
        switch (status) {
            case NORMAL:
                return Tone.NORMAL;
            case WARNING:
                return Tone.WARNING;
            case CRITICAL:
                return Tone.CRITICAL;
            case DISABLED:
            case UNAVAILABLE:
            default:
                return Tone.NEUTRAL;
        }
    }

    public static Tone toneForElectrical(ElectricalStatus status) {
        if (status == ElectricalStatus.AVAILABLE) {
            return Tone.NORMAL;
        }
        if (status == ElectricalStatus.INTERRUPTED) {
            return Tone.CRITICAL;
        }
        return Tone.NEUTRAL;
    }

    public static Tone toneForPump(PumpStatus status) {
        if (status == PumpStatus.RUNNING) {
            return Tone.NORMAL;
        }
        if (status == PumpStatus.STOPPED) {
            return Tone.CRITICAL;
        }
        return Tone.NEUTRAL;
    }

    public static Tone toneForCirculation(CirculationStatus status) {
        if (status == CirculationStatus.NORMAL) {
            return Tone.NORMAL;
        }
        if (status == CirculationStatus.REDUCED) {
            return Tone.WARNING;
        }
        if (status == CirculationStatus.NO_FLOW) {
            return Tone.CRITICAL;
        }
        return Tone.NEUTRAL;
    }

    public static Tone toneForBackup(BackupStatus status) {
        if (status == BackupStatus.ACTIVE) {
            return Tone.WARNING;
        }
        if (status == BackupStatus.INACTIVE) {
            return Tone.NORMAL;
        }
        return Tone.CRITICAL;
    }

    public static Tone toneForConnection(DeviceConnectionStatus status) {
        if (status == DeviceConnectionStatus.ONLINE) {
            return Tone.NORMAL;
        }
        if (status == DeviceConnectionStatus.STALE) {
            return Tone.WARNING;
        }
        return Tone.CRITICAL;
    }

    public static Tone toneForSeverity(AlertSeverity severity) {
        if (severity == null) {
            return Tone.NEUTRAL;
        }
        switch (severity) {
            case CRITICAL:
                return Tone.CRITICAL;
            case WARNING:
                return Tone.WARNING;
            case RESOLVED:
                return Tone.NORMAL;
            case INFORMATION:
            default:
                return Tone.INFO;
        }
    }

    public static Tone toneForEventStatus(EventStatus status) {
        return status == EventStatus.RESOLVED ? Tone.NORMAL : Tone.CRITICAL;
    }
}
