package com.verdant.app.viewmodels;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.verdant.app.models.DashboardSnapshot;
import com.verdant.app.models.SimulationScenario;
import com.verdant.app.repositories.MonitoringRepository;

/**
 * ViewModel backing DashboardFragment with reactive telemetry snapshots and refresh actions.
 */
public class DashboardViewModel extends AndroidViewModel {

    private final MonitoringRepository repository;

    public DashboardViewModel(@NonNull Application application) {
        super(application);
        this.repository = MonitoringRepository.getInstance(application);
    }

    public LiveData<DashboardSnapshot> getDashboardSnapshot() {
        return repository.getDashboardSnapshot();
    }

    public LiveData<String> getStatusMessage() {
        return repository.getStatusMessage();
    }

    public void refreshNow() {
        repository.refreshNow();
    }

    public void togglePauseResume(boolean currentlyPaused, boolean currentlyRunning) {
        if (!currentlyRunning) {
            repository.startSimulation();
        } else if (currentlyPaused) {
            repository.resumeSimulation();
        } else {
            repository.pauseSimulation();
        }
    }

    public void selectScenario(SimulationScenario scenario) {
        repository.selectScenario(scenario);
    }
}
