package com.verdant.app.datasources;

import com.verdant.app.models.AppSettings;
import com.verdant.app.models.DataSourceMode;
import com.verdant.app.models.DeviceConnectionStatus;
import com.verdant.app.models.TelemetryPayload;

/**
 * Abstraction separating monitoring repositories and UI from the physical telemetry transport
 * (local IoT simulator now, Firebase Realtime Database + ESP32 in production).
 */
public interface TelemetryDataSource {

    interface TelemetryListener {
        void onTelemetryReceived(TelemetryPayload payload);

        void onConnectionStateChanged(DeviceConnectionStatus status, String detailMessage);

        default void onDataSourceAvailabilityChanged(
                DataSourceMode mode, boolean available, String detailMessage) {
        }
    }

    DataSourceMode getMode();

    boolean isAvailable();

    String getUnavailableReason();

    void start(AppSettings settings, TelemetryListener listener);

    void stop();

    void refreshNow(AppSettings settings);

    void updateSettings(AppSettings settings);
}
