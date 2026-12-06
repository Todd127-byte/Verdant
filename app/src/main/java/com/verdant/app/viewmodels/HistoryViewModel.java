package com.verdant.app.viewmodels;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.verdant.app.models.AlertSeverity;
import com.verdant.app.models.EventCategory;
import com.verdant.app.models.EventStatus;
import com.verdant.app.models.SystemEvent;
import com.verdant.app.models.TelemetryPayload;
import com.verdant.app.repositories.MonitoringRepository;

import java.util.List;

/**
 * ViewModel for HistoryFragment supplying filtered events and historical sensor readings.
 */
public class HistoryViewModel extends AndroidViewModel {

    private final MonitoringRepository repository;

    public HistoryViewModel(@NonNull Application application) {
        super(application);
        this.repository = MonitoringRepository.getInstance(application);
    }

    public LiveData<List<SystemEvent>> getEvents() {
        return repository.getEvents();
    }

    public LiveData<List<TelemetryPayload>> getTelemetryHistory() {
        return repository.getTelemetryHistory();
    }

    public List<SystemEvent> queryEvents(
            EventCategory category, AlertSeverity severity, EventStatus status, long startMs, long endMs) {
        return repository.queryEvents(category, severity, status, startMs, endMs);
    }

    public List<TelemetryPayload> queryHistory(int limit, long startMs, long endMs) {
        return repository.queryHistory(limit, startMs, endMs);
    }
}
