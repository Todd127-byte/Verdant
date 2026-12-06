package com.verdant.app.models;

/**
 * Snapshot of the IoT simulator runtime state displayed in Simulation Controls and Dashboard.
 */
public class SimulatorState {
    private boolean running;
    private boolean paused;
    private SimulationScenario currentScenario;
    private double speedMultiplier;
    private long samplingIntervalMs;
    private long sequenceNumber;
    private String bootSessionId;
    private boolean networkConnected;
    private boolean sensorFaultActive;
    private boolean pumpKeepAliveOnBackup;
    private boolean backupAvailableOnOutage;
    private long lastPacketTimestamp;

    public SimulatorState() {
        this.running = false;
        this.paused = false;
        this.currentScenario = SimulationScenario.NORMAL_OPERATION;
        this.speedMultiplier = 1.0;
        this.samplingIntervalMs = 5000L;
        this.sequenceNumber = 0L;
        this.bootSessionId = "sim-boot-001";
        this.networkConnected = true;
        this.sensorFaultActive = false;
        this.pumpKeepAliveOnBackup = true;
        this.backupAvailableOnOutage = true;
        this.lastPacketTimestamp = 0L;
    }

    public boolean isRunning() {
        return running;
    }

    public void setRunning(boolean running) {
        this.running = running;
    }

    public boolean isPaused() {
        return paused;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    public SimulationScenario getCurrentScenario() {
        return currentScenario == null ? SimulationScenario.NORMAL_OPERATION : currentScenario;
    }

    public void setCurrentScenario(SimulationScenario currentScenario) {
        this.currentScenario = currentScenario;
    }

    public double getSpeedMultiplier() {
        return speedMultiplier;
    }

    public void setSpeedMultiplier(double speedMultiplier) {
        this.speedMultiplier = speedMultiplier;
    }

    public long getSamplingIntervalMs() {
        return samplingIntervalMs;
    }

    public void setSamplingIntervalMs(long samplingIntervalMs) {
        this.samplingIntervalMs = samplingIntervalMs;
    }

    public long getSequenceNumber() {
        return sequenceNumber;
    }

    public void setSequenceNumber(long sequenceNumber) {
        this.sequenceNumber = sequenceNumber;
    }

    public String getBootSessionId() {
        return bootSessionId;
    }

    public void setBootSessionId(String bootSessionId) {
        this.bootSessionId = bootSessionId;
    }

    public boolean isNetworkConnected() {
        return networkConnected;
    }

    public void setNetworkConnected(boolean networkConnected) {
        this.networkConnected = networkConnected;
    }

    public boolean isSensorFaultActive() {
        return sensorFaultActive;
    }

    public void setSensorFaultActive(boolean sensorFaultActive) {
        this.sensorFaultActive = sensorFaultActive;
    }

    public boolean isPumpKeepAliveOnBackup() {
        return pumpKeepAliveOnBackup;
    }

    public void setPumpKeepAliveOnBackup(boolean pumpKeepAliveOnBackup) {
        this.pumpKeepAliveOnBackup = pumpKeepAliveOnBackup;
    }

    public boolean isBackupAvailableOnOutage() {
        return backupAvailableOnOutage;
    }

    public void setBackupAvailableOnOutage(boolean backupAvailableOnOutage) {
        this.backupAvailableOnOutage = backupAvailableOnOutage;
    }

    public long getLastPacketTimestamp() {
        return lastPacketTimestamp;
    }

    public void setLastPacketTimestamp(long lastPacketTimestamp) {
        this.lastPacketTimestamp = lastPacketTimestamp;
    }

    public String getStatusLabel() {
        if (!running) {
            return "Stopped";
        }
        if (paused) {
            return "Paused";
        }
        if (!networkConnected) {
            return "Disconnected";
        }
        return "Running";
    }
}
