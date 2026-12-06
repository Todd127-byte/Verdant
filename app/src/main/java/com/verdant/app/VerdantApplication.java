package com.verdant.app;

import android.app.Application;
import android.content.Intent;

import com.verdant.app.notifications.VerdantNotificationManager;
import com.verdant.app.repositories.MonitoringRepository;
import com.verdant.app.services.IoTSimulatorService;

/**
 * Application entry point initializing notification channels, repository persistence,
 * and the background monitoring service.
 */
public class VerdantApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        new VerdantNotificationManager(this).createChannels();
        MonitoringRepository.getInstance(this).ensureMonitoringStarted();
        try {
            startService(new Intent(this, IoTSimulatorService.class));
        } catch (IllegalStateException ignored) {
            // If started while backgrounded on Android 8+, MonitoringRepository already ticks cleanly.
        }
    }
}
