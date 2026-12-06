package com.verdant.app.notifications;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.verdant.app.R;
import com.verdant.app.activities.EventDetailsActivity;
import com.verdant.app.activities.MainActivity;
import com.verdant.app.models.AlertSeverity;
import com.verdant.app.models.AppSettings;
import com.verdant.app.models.VerdantNotification;

/**
 * Posts native Android notifications using NotificationManager and severity-grouped channels
 * while respecting user preferences and Android 13+ runtime permission checks.
 */
public class VerdantNotificationManager {

    public static final String CHANNEL_CRITICAL = "verdant_critical";
    public static final String CHANNEL_WARNING = "verdant_warning";
    public static final String CHANNEL_INFO = "verdant_info";
    public static final String PERMISSION_POST_NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS";

    private final Context appContext;

    public VerdantNotificationManager(Context context) {
        this.appContext = context.getApplicationContext();
        createChannels();
    }

    public void createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager = appContext.getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }

        NotificationChannel critical = new NotificationChannel(
                CHANNEL_CRITICAL,
                "Critical Hydroponic Alerts",
                NotificationManager.IMPORTANCE_HIGH
        );
        critical.setDescription("Electrical outages, pump stops, zero circulation, and critical thresholds.");

        NotificationChannel warning = new NotificationChannel(
                CHANNEL_WARNING,
                "System Warnings",
                NotificationManager.IMPORTANCE_DEFAULT
        );
        warning.setDescription("Reduced circulation, backup activation, stale data, and sensor warnings.");

        NotificationChannel info = new NotificationChannel(
                CHANNEL_INFO,
                "Recovery & Status Updates",
                NotificationManager.IMPORTANCE_LOW
        );
        info.setDescription("System restoration and informational updates.");

        manager.createNotificationChannel(critical);
        manager.createNotificationChannel(warning);
        manager.createNotificationChannel(info);
    }

    public boolean hasNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            return ContextCompat.checkSelfPermission(appContext, PERMISSION_POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return NotificationManagerCompat.from(appContext).areNotificationsEnabled();
    }

    public void postSystemNotification(VerdantNotification item, AppSettings settings) {
        if (item == null || settings == null) {
            return;
        }
        if (!settings.isNotificationsEnabled() || !settings.isSystemNotificationsEnabled()) {
            return;
        }
        if (settings.isCriticalOnlyNotifications() && item.getSeverity() != AlertSeverity.CRITICAL) {
            return;
        }
        if (!hasNotificationPermission()) {
            return;
        }

        String channelId = channelForSeverity(item.getSeverity());
        Intent tapIntent;
        if (item.getRelatedEventId() != null && !item.getRelatedEventId().isEmpty()) {
            tapIntent = new Intent(appContext, EventDetailsActivity.class);
            tapIntent.putExtra(EventDetailsActivity.EXTRA_EVENT_ID, item.getRelatedEventId());
        } else {
            tapIntent = new Intent(appContext, MainActivity.class);
            tapIntent.putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_NOTIFICATIONS);
        }
        tapIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pendingIntent = PendingIntent.getActivity(
                appContext,
                item.getNotificationId().hashCode(),
                tapIntent,
                flags
        );

        int priority = item.getSeverity() == AlertSeverity.CRITICAL
                ? NotificationCompat.PRIORITY_HIGH
                : (item.getSeverity() == AlertSeverity.WARNING
                ? NotificationCompat.PRIORITY_DEFAULT
                : NotificationCompat.PRIORITY_LOW);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(appContext, channelId)
                .setSmallIcon(R.drawable.ic_verdant_leaf)
                .setContentTitle(item.getTitle())
                .setContentText(item.getDescription())
                .setStyle(new NotificationCompat.BigTextStyle().bigText(item.getDescription()))
                .setPriority(priority)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        try {
            NotificationManagerCompat.from(appContext)
                    .notify(item.getNotificationId().hashCode(), builder.build());
        } catch (SecurityException ignored) {
        }
    }

    private String channelForSeverity(AlertSeverity severity) {
        if (severity == AlertSeverity.CRITICAL) {
            return CHANNEL_CRITICAL;
        }
        if (severity == AlertSeverity.WARNING) {
            return CHANNEL_WARNING;
        }
        return CHANNEL_INFO;
    }
}
