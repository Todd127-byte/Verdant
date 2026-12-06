package com.verdant.app.datasources;

import com.verdant.app.models.AppSettings;
import com.verdant.app.models.DataSourceMode;
import com.verdant.app.models.DeviceConnectionStatus;
import com.verdant.app.models.SimulationScenario;
import com.verdant.app.models.SimulatorState;
import com.verdant.app.models.TelemetryPayload;
import com.verdant.app.simulator.Esp32IoTSimulator;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Data source backed by the in-process Esp32IoTSimulator and a background scheduler.
 */
public class SimulatedDataSource implements TelemetryDataSource {

    private final Esp32IoTSimulator simulator = new Esp32IoTSimulator();
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

    private ScheduledFuture<?> scheduledTask;
    private TelemetryListener listener;
    private AppSettings currentSettings;

    @Override
    public DataSourceMode getMode() {
        return DataSourceMode.SIMULATION;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public String getUnavailableReason() {
        return null;
    }

    @Override
    public synchronized void start(AppSettings settings, TelemetryListener listener) {
        this.currentSettings = settings != null ? settings.copy() : AppSettings.createDefaults();
        this.listener = listener;
        simulator.start(this.currentSettings.getSamplingIntervalMs(), this.currentSettings.getSimulationSpeed());
        rescheduleLoop();
    }

    @Override
    public synchronized void stop() {
        if (scheduledTask != null) {
            scheduledTask.cancel(false);
            scheduledTask = null;
        }
        simulator.stop();
    }

    @Override
    public synchronized void refreshNow(AppSettings settings) {
        if (settings != null) {
            this.currentSettings = settings.copy();
        }
        emitOnce(true);
    }

    @Override
    public synchronized void updateSettings(AppSettings settings) {
        if (settings == null) {
            return;
        }
        boolean timingChanged = currentSettings == null
                || currentSettings.getSamplingIntervalMs() != settings.getSamplingIntervalMs()
                || Double.compare(currentSettings.getSimulationSpeed(), settings.getSimulationSpeed()) != 0;
        this.currentSettings = settings.copy();
        simulator.updateTiming(settings.getSamplingIntervalMs(), settings.getSimulationSpeed());
        if (timingChanged && simulator.getStateSnapshot().isRunning()) {
            rescheduleLoop();
        }
    }

    public synchronized void startSimulation() {
        long interval = currentSettings != null ? currentSettings.getSamplingIntervalMs() : 5000L;
        double speed = currentSettings != null ? currentSettings.getSimulationSpeed() : 1.0;
        simulator.start(interval, speed);
        rescheduleLoop();
        emitOnce(true);
    }

    public synchronized void pauseSimulation() {
        simulator.pause();
    }

    public synchronized void resumeSimulation() {
        simulator.resume();
        rescheduleLoop();
        emitOnce(true);
    }

    public synchronized void resetSimulation() {
        long interval = currentSettings != null ? currentSettings.getSamplingIntervalMs() : 5000L;
        double speed = currentSettings != null ? currentSettings.getSimulationSpeed() : 1.0;
        simulator.reset(interval, speed);
        rescheduleLoop();
        emitOnce(true);
    }

    public synchronized void selectScenario(SimulationScenario scenario) {
        simulator.applyScenario(scenario);
        if (scenario == SimulationScenario.NETWORK_DISCONNECTION) {
            if (listener != null) {
                listener.onConnectionStateChanged(
                        DeviceConnectionStatus.OFFLINE,
                        "Simulated device network disconnected. Telemetry updates paused; last known readings retained."
                );
            }
            return;
        }
        if (simulator.getStateSnapshot().isRunning() && !simulator.getStateSnapshot().isPaused()) {
            emitOnce(true);
        } else {
            emitOnce(true);
        }
    }

    public synchronized void setPumpKeepAliveOnBackup(boolean keepAlive) {
        simulator.setPumpKeepAliveOnBackup(keepAlive);
        emitOnce(false);
    }

    public synchronized void setBackupAvailableOnOutage(boolean available) {
        simulator.setBackupAvailableOnOutage(available);
        emitOnce(false);
    }

    public synchronized void triggerWaterTempSpike() {
        simulator.triggerWaterTemperatureSpike();
        emitOnce(true);
    }

    public synchronized void triggerPhOutOfRange() {
        simulator.triggerPhOutOfRange();
        emitOnce(true);
    }

    public synchronized void triggerLowWaterLevel() {
        simulator.triggerLowWaterLevel();
        emitOnce(true);
    }

    public synchronized void toggleFlowSensorFault() {
        simulator.toggleFlowSensorFault();
        emitOnce(true);
    }

    public synchronized void clearManualTriggers() {
        simulator.clearManualTriggers();
        emitOnce(true);
    }

    public SimulatorState getSimulatorState() {
        return simulator.getStateSnapshot();
    }

    private void rescheduleLoop() {
        if (scheduledTask != null) {
            scheduledTask.cancel(false);
        }
        long baseInterval = currentSettings != null ? currentSettings.getSamplingIntervalMs() : 5000L;
        double speed = currentSettings != null ? Math.max(0.25, currentSettings.getSimulationSpeed()) : 1.0;
        long effectiveMs = Math.max(800L, Math.round(baseInterval / speed));

        scheduledTask = executor.scheduleAtFixedRate(
                () -> emitOnce(false),
                effectiveMs,
                effectiveMs,
                TimeUnit.MILLISECONDS
        );
    }

    private void emitOnce(boolean forceEmit) {
        TelemetryPayload payload = simulator.generateNextPacket(currentSettings, forceEmit);
        if (payload != null && listener != null) {
            listener.onTelemetryReceived(payload);
        }
    }

    public void shutdown() {
        stop();
        executor.shutdownNow();
    }
}
