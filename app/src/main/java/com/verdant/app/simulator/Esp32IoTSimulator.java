package com.verdant.app.simulator;

import com.verdant.app.models.AppSettings;
import com.verdant.app.models.BackupStatus;
import com.verdant.app.models.CirculationStatus;
import com.verdant.app.models.DeviceConnectionStatus;
import com.verdant.app.models.ElectricalStatus;
import com.verdant.app.models.ParameterType;
import com.verdant.app.models.PumpStatus;
import com.verdant.app.models.SimulationScenario;
import com.verdant.app.models.SimulatorState;
import com.verdant.app.models.TelemetryPayload;
import com.verdant.app.utils.TelemetryEvaluator;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Stateful ESP32 IoT device simulator that generates realistic, gradually changing
 * hydroponic telemetry following the same telemetry contract intended for real hardware.
 */
public class Esp32IoTSimulator {

    private final Random random = new Random();
    private final SimulatorState state = new SimulatorState();

    // Smooth internal physical state variables
    private double ph = 6.15;
    private double waterTemp = 23.4;
    private double waterLevel = 72.0;
    private double airTemp = 26.8;
    private double humidity = 67.0;
    private double flowRateLpm = 1.72;

    private ElectricalStatus electricalSupply = ElectricalStatus.AVAILABLE;
    private PumpStatus pumpStatus = PumpStatus.RUNNING;
    private BackupStatus backupStatus = BackupStatus.INACTIVE;

    private final Set<ParameterType> faultedParameters = EnumSet.noneOf(ParameterType.class);
    private boolean flowSensorFault = false;

    // Optional manual threshold override triggers for demonstration
    private boolean forceHighWaterTemp = false;
    private boolean forceLowPh = false;
    private boolean forceLowWaterLevel = false;

    public Esp32IoTSimulator() {
        state.setBootSessionId("sim_" + UUID.randomUUID().toString().substring(0, 8));
        state.setCurrentScenario(SimulationScenario.NORMAL_OPERATION);
    }

    public synchronized SimulatorState getStateSnapshot() {
        SimulatorState copy = new SimulatorState();
        copy.setRunning(state.isRunning());
        copy.setPaused(state.isPaused());
        copy.setCurrentScenario(state.getCurrentScenario());
        copy.setSpeedMultiplier(state.getSpeedMultiplier());
        copy.setSamplingIntervalMs(state.getSamplingIntervalMs());
        copy.setSequenceNumber(state.getSequenceNumber());
        copy.setBootSessionId(state.getBootSessionId());
        copy.setNetworkConnected(state.isNetworkConnected());
        copy.setSensorFaultActive(state.isSensorFaultActive());
        copy.setPumpKeepAliveOnBackup(state.isPumpKeepAliveOnBackup());
        copy.setBackupAvailableOnOutage(state.isBackupAvailableOnOutage());
        copy.setLastPacketTimestamp(state.getLastPacketTimestamp());
        return copy;
    }

    public synchronized void start(long samplingIntervalMs, double speedMultiplier) {
        state.setRunning(true);
        state.setPaused(false);
        state.setSamplingIntervalMs(Math.max(1000L, samplingIntervalMs));
        state.setSpeedMultiplier(Math.max(0.25, speedMultiplier));
    }

    public synchronized void pause() {
        state.setPaused(true);
    }

    public synchronized void resume() {
        state.setRunning(true);
        state.setPaused(false);
    }

    public synchronized void stop() {
        state.setRunning(false);
        state.setPaused(false);
    }

    public synchronized void reset(long samplingIntervalMs, double speedMultiplier) {
        ph = 6.15;
        waterTemp = 23.4;
        waterLevel = 72.0;
        airTemp = 26.8;
        humidity = 67.0;
        flowRateLpm = 1.72;
        electricalSupply = ElectricalStatus.AVAILABLE;
        pumpStatus = PumpStatus.RUNNING;
        backupStatus = BackupStatus.INACTIVE;
        faultedParameters.clear();
        flowSensorFault = false;
        forceHighWaterTemp = false;
        forceLowPh = false;
        forceLowWaterLevel = false;

        state.setBootSessionId("sim_" + UUID.randomUUID().toString().substring(0, 8));
        state.setSequenceNumber(0L);
        state.setCurrentScenario(SimulationScenario.NORMAL_OPERATION);
        state.setNetworkConnected(true);
        state.setSensorFaultActive(false);
        state.setLastPacketTimestamp(0L);
        state.setSamplingIntervalMs(Math.max(1000L, samplingIntervalMs));
        state.setSpeedMultiplier(Math.max(0.25, speedMultiplier));
        state.setRunning(true);
        state.setPaused(false);
    }

    public synchronized void updateTiming(long samplingIntervalMs, double speedMultiplier) {
        state.setSamplingIntervalMs(Math.max(1000L, samplingIntervalMs));
        state.setSpeedMultiplier(Math.max(0.25, speedMultiplier));
    }

    public synchronized void setPumpKeepAliveOnBackup(boolean keepAlive) {
        state.setPumpKeepAliveOnBackup(keepAlive);
        if (state.getCurrentScenario() == SimulationScenario.BACKUP_ACTIVATION) {
            pumpStatus = keepAlive ? PumpStatus.RUNNING : PumpStatus.STOPPED;
        }
    }

    public synchronized void setBackupAvailableOnOutage(boolean available) {
        state.setBackupAvailableOnOutage(available);
        if (state.getCurrentScenario() == SimulationScenario.POWER_INTERRUPTION) {
            backupStatus = available ? BackupStatus.INACTIVE : BackupStatus.UNAVAILABLE;
        }
    }

    public synchronized void applyScenario(SimulationScenario scenario) {
        if (scenario == null) {
            return;
        }
        state.setCurrentScenario(scenario);
        switch (scenario) {
            case NORMAL_OPERATION:
                electricalSupply = ElectricalStatus.AVAILABLE;
                pumpStatus = PumpStatus.RUNNING;
                backupStatus = BackupStatus.INACTIVE;
                state.setNetworkConnected(true);
                clearFaults();
                break;

            case POWER_INTERRUPTION:
                electricalSupply = ElectricalStatus.INTERRUPTED;
                pumpStatus = PumpStatus.STOPPED;
                backupStatus = state.isBackupAvailableOnOutage()
                        ? BackupStatus.INACTIVE : BackupStatus.UNAVAILABLE;
                state.setNetworkConnected(true);
                clearFaults();
                break;

            case BACKUP_ACTIVATION:
                electricalSupply = ElectricalStatus.INTERRUPTED;
                backupStatus = BackupStatus.ACTIVE;
                pumpStatus = state.isPumpKeepAliveOnBackup()
                        ? PumpStatus.RUNNING : PumpStatus.STOPPED;
                state.setNetworkConnected(true);
                clearFaults();
                break;

            case PUMP_FAILURE:
                electricalSupply = ElectricalStatus.AVAILABLE;
                pumpStatus = PumpStatus.STOPPED;
                backupStatus = BackupStatus.INACTIVE;
                state.setNetworkConnected(true);
                clearFaults();
                break;

            case REDUCED_CIRCULATION:
                electricalSupply = ElectricalStatus.AVAILABLE;
                // Pump intentionally keeps reporting RUNNING to demonstrate signal independence.
                pumpStatus = PumpStatus.RUNNING;
                backupStatus = BackupStatus.INACTIVE;
                state.setNetworkConnected(true);
                clearFaults();
                flowRateLpm = Math.min(flowRateLpm, 0.58);
                break;

            case NO_CIRCULATION:
                electricalSupply = ElectricalStatus.AVAILABLE;
                pumpStatus = PumpStatus.RUNNING;
                backupStatus = BackupStatus.INACTIVE;
                state.setNetworkConnected(true);
                clearFaults();
                flowRateLpm = 0.0;
                break;

            case SENSOR_FAILURE:
                electricalSupply = ElectricalStatus.AVAILABLE;
                pumpStatus = PumpStatus.RUNNING;
                backupStatus = BackupStatus.INACTIVE;
                state.setNetworkConnected(true);
                faultedParameters.clear();
                faultedParameters.add(ParameterType.PH);
                faultedParameters.add(ParameterType.WATER_TEMPERATURE);
                flowSensorFault = true;
                state.setSensorFaultActive(true);
                break;

            case NETWORK_DISCONNECTION:
                state.setNetworkConnected(false);
                break;

            case RECOVERY:
                electricalSupply = ElectricalStatus.AVAILABLE;
                pumpStatus = PumpStatus.RUNNING;
                backupStatus = BackupStatus.INACTIVE;
                state.setNetworkConnected(true);
                clearFaults();
                flowRateLpm = 1.65;
                waterTemp = 23.2;
                ph = 6.1;
                waterLevel = 74.0;
                airTemp = 26.5;
                humidity = 66.0;
                break;
        }
    }

    public synchronized void triggerWaterTemperatureSpike() {
        forceHighWaterTemp = true;
        waterTemp = 28.4;
    }

    public synchronized void triggerPhOutOfRange() {
        forceLowPh = true;
        ph = 4.85;
    }

    public synchronized void triggerLowWaterLevel() {
        forceLowWaterLevel = true;
        waterLevel = 24.0;
    }

    public synchronized void toggleFlowSensorFault() {
        flowSensorFault = !flowSensorFault;
        state.setSensorFaultActive(flowSensorFault || !faultedParameters.isEmpty());
    }

    public synchronized void clearManualTriggers() {
        forceHighWaterTemp = false;
        forceLowPh = false;
        forceLowWaterLevel = false;
        clearFaults();
    }

    private void clearFaults() {
        faultedParameters.clear();
        flowSensorFault = false;
        state.setSensorFaultActive(false);
        forceHighWaterTemp = false;
        forceLowPh = false;
        forceLowWaterLevel = false;
    }

    /**
     * Advances simulated physics by one step and builds a telemetry packet.
     * Returns null when the device is disconnected (Network Disconnection scenario),
     * matching real hardware pausing cloud transmissions.
     */
    public synchronized TelemetryPayload generateNextPacket(AppSettings settings, boolean forceEmit) {
        if (!state.isNetworkConnected()) {
            return null;
        }
        if (!forceEmit && (!state.isRunning() || state.isPaused())) {
            return null;
        }

        advanceSensorPhysics(settings);

        long now = System.currentTimeMillis();
        long nextSeq = state.getSequenceNumber() + 1L;
        state.setSequenceNumber(nextSeq);
        state.setLastPacketTimestamp(now);

        TelemetryPayload payload = new TelemetryPayload();
        payload.setRecordId(UUID.randomUUID().toString());
        payload.setDeviceId(settings != null ? settings.getDeviceId() : "verdant_device_001");
        payload.setBootSessionId(state.getBootSessionId());
        payload.setSequenceNumber(nextSeq);
        payload.setObservationTimestamp(now);
        payload.setReceiptTimestamp(now);
        payload.setDataSource("simulation");
        payload.setSimulated(true);
        payload.setConnectionStatus(DeviceConnectionStatus.ONLINE);
        payload.setActiveScenario(state.getCurrentScenario());

        // Populate sensors while preserving explicit validity (null instead of 0 when faulted).
        if (faultedParameters.contains(ParameterType.PH)) {
            payload.setPh(null);
            payload.setPhValid(false);
        } else {
            payload.setPh(round2(ph));
            payload.setPhValid(true);
        }

        if (faultedParameters.contains(ParameterType.WATER_TEMPERATURE)) {
            payload.setWaterTemperature(null);
            payload.setWaterTemperatureValid(false);
        } else {
            payload.setWaterTemperature(round1(waterTemp));
            payload.setWaterTemperatureValid(true);
        }

        if (faultedParameters.contains(ParameterType.WATER_LEVEL)) {
            payload.setWaterLevel(null);
            payload.setWaterLevelValid(false);
        } else {
            payload.setWaterLevel(round1(waterLevel));
            payload.setWaterLevelValid(true);
        }

        if (faultedParameters.contains(ParameterType.AIR_TEMPERATURE)) {
            payload.setAirTemperature(null);
            payload.setAirTemperatureValid(false);
        } else {
            payload.setAirTemperature(round1(airTemp));
            payload.setAirTemperatureValid(true);
        }

        if (faultedParameters.contains(ParameterType.HUMIDITY)) {
            payload.setHumidity(null);
            payload.setHumidityValid(false);
        } else {
            payload.setHumidity(round1(humidity));
            payload.setHumidityValid(true);
        }

        if (flowSensorFault) {
            payload.setFlowRateLpm(null);
            payload.setFlowValid(false);
        } else {
            payload.setFlowRateLpm(round2(Math.max(0.0, flowRateLpm)));
            payload.setFlowValid(true);
        }

        payload.setElectricalSupply(electricalSupply);
        payload.setPumpStatus(pumpStatus);
        payload.setBackupStatus(backupStatus);
        payload.setBackupFeedbackOnly(true);

        CirculationStatus circulation = TelemetryEvaluator.classifyCirculation(
                payload.getFlowRateLpm(), payload.isFlowValid(), settings);
        payload.setCirculationStatus(circulation);

        return payload;
    }

    private void advanceSensorPhysics(AppSettings settings) {
        double speedScale = Math.min(2.5, Math.max(0.5, state.getSpeedMultiplier()));

        double targetPh = forceLowPh ? 4.8 : 6.15;
        double targetWaterTemp = forceHighWaterTemp ? 28.6 : 23.4;
        double targetWaterLevel = forceLowWaterLevel ? 22.0 : 72.0;
        double targetAirTemp = 26.8;
        double targetHumidity = 67.0;

        ph = stepMeanReverting(ph, targetPh, 0.04 * speedScale, 0.12, 4.0, 8.5);
        waterTemp = stepMeanReverting(waterTemp, targetWaterTemp, 0.15 * speedScale, 0.18, 14.0, 36.0);
        waterLevel = stepMeanReverting(waterLevel, targetWaterLevel, 0.4 * speedScale, 0.25, 5.0, 100.0);
        airTemp = stepMeanReverting(airTemp, targetAirTemp, 0.18 * speedScale, 0.16, 15.0, 40.0);
        humidity = stepMeanReverting(humidity, targetHumidity, 0.5 * speedScale, 0.22, 25.0, 95.0);

        double normalFlow = settings != null ? Math.max(1.2, settings.getNormalMinFlowRateLpm() + 0.7) : 1.72;
        SimulationScenario scenario = state.getCurrentScenario();

        if (scenario == SimulationScenario.NO_CIRCULATION) {
            flowRateLpm = 0.0;
        } else if (scenario == SimulationScenario.REDUCED_CIRCULATION) {
            double reducedTarget = settings != null
                    ? Math.max(0.25, settings.getNormalMinFlowRateLpm() * 0.55) : 0.55;
            flowRateLpm = stepMeanReverting(flowRateLpm, reducedTarget, 0.05 * speedScale, 0.35, 0.15, 0.9);
        } else if (pumpStatus == PumpStatus.STOPPED) {
            flowRateLpm = Math.max(0.0, flowRateLpm - (0.55 * speedScale));
        } else {
            flowRateLpm = stepMeanReverting(flowRateLpm, normalFlow, 0.06 * speedScale, 0.35, 1.05, 2.4);
        }
    }

    private double stepMeanReverting(
            double current, double target, double noiseAmplitude, double pullRate, double min, double max) {
        double pull = (target - current) * pullRate;
        double noise = (random.nextGaussian()) * noiseAmplitude;
        double next = current + pull + noise;
        return Math.max(min, Math.min(max, next));
    }

    private static double round1(double val) {
        return Math.round(val * 10.0) / 10.0;
    }

    private static double round2(double val) {
        return Math.round(val * 100.0) / 100.0;
    }
}
