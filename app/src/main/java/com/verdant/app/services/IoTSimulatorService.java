package com.verdant.app.services;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;

import androidx.annotation.Nullable;

import com.verdant.app.repositories.MonitoringRepository;

/**
 * Local Android service anchoring the active IoT monitoring and simulation session
 * cleanly outside UI Activities and Fragments.
 */
public class IoTSimulatorService extends Service {

    private final IBinder binder = new LocalBinder();

    public class LocalBinder extends Binder {
        public IoTSimulatorService getService() {
            return IoTSimulatorService.this;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        MonitoringRepository.getInstance(getApplicationContext()).ensureMonitoringStarted();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        MonitoringRepository.getInstance(getApplicationContext()).ensureMonitoringStarted();
        return START_NOT_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
    }
}
