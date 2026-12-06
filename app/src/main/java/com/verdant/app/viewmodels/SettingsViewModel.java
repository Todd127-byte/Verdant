package com.verdant.app.viewmodels;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.verdant.app.models.AppSettings;
import com.verdant.app.models.SimulatorState;
import com.verdant.app.repositories.MonitoringRepository;

/**
 * ViewModel for SettingsFragment managing threshold persistence, preferences, and data source state.
 */
public class SettingsViewModel extends AndroidViewModel {

    private final MonitoringRepository repository;

    public SettingsViewModel(@NonNull Application application) {
        super(application);
        this.repository = MonitoringRepository.getInstance(application);
    }

    public LiveData<AppSettings> getSettings() {
        return repository.getSettings();
    }

    public LiveData<SimulatorState> getSimulatorState() {
        return repository.getSimulatorState();
    }

    public void saveSettings(AppSettings updated) {
        repository.saveSettings(updated);
    }

    public boolean isFirebaseConfigured() {
        return repository.isFirebaseConfigured();
    }

    public boolean hasNotificationPermission() {
        return repository.hasNotificationPermission();
    }

    public void startSimulation() {
        repository.startSimulation();
    }

    public void pauseSimulation() {
        repository.pauseSimulation();
    }

    public void resumeSimulation() {
        repository.resumeSimulation();
    }

    public void resetSimulation() {
        repository.resetSimulation();
    }
}
