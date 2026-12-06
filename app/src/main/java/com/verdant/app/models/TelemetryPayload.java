package com.verdant.app.models;

import java.util.UUID;

/**
 * Standardized telemetry packet shared by the IoT Simulator and future ESP32 hardware.
 * Preserves nullable readings with explicit validity flags so unavailable sensors are never
 * substituted with zero, and preserves observationTimestamp separately from receiptTimestamp.
 */
public class TelemetryPayload {
    private String recordId;
    private String deviceId;
    private String bootSessionId;
    private long sequenceNumber;
    private long observationTimestamp;
    private long receiptTimestamp;
    private String dataSource;
    private boolean simulated;
    private DeviceConnectionStatus connectionStatus;

    private Double ph;
    private boolean phValid;

    private Double waterTemperature;
    private boolean waterTemperatureValid;

    private Double waterLevel;
    private boolean waterLevelValid;

    private Double airTemperature;
    private boolean airTemperatureValid;

    private Double humidity;
    private boolean humidityValid;

    private Double flowRateLpm;
    private boolean flowValid;

    private ElectricalStatus electricalSupply;
    private PumpStatus pumpStatus;
    private CirculationStatus circulationStatus;
    private BackupStatus backupStatus;
    private boolean backupFeedbackOnly;

    private SimulationScenario activeScenario;

    public TelemetryPayload() {
        this.recordId = UUID.randomUUID().toString();
        this.deviceId = "verdant_device_001";
        this.dataSource = "simulation";
        this.simulated = true;
        this.connectionStatus = DeviceConnectionStatus.ONLINE;
        this.electricalSupply = ElectricalStatus.UNKNOWN;
        this.pumpStatus = PumpStatus.UNKNOWN;
        this.circulationStatus = CirculationStatus.UNKNOWN;
        this.backupStatus = BackupStatus.UNAVAILABLE;
        this.backupFeedbackOnly = true;
    }

    public Double getReading(ParameterType type) {
        if (type == null) {
            return null;
        }
        switch (type) {
            case PH:
                return phValid ? ph : null;
            case WATER_TEMPERATURE:
                return waterTemperatureValid ? waterTemperature : null;
            case WATER_LEVEL:
                return waterLevelValid ? waterLevel : null;
            case AIR_TEMPERATURE:
                return airTemperatureValid ? airTemperature : null;
            case HUMIDITY:
                return humidityValid ? humidity : null;
            default:
                return null;
        }
    }

    public boolean isReadingValid(ParameterType type) {
        if (type == null) {
            return false;
        }
        switch (type) {
            case PH:
                return phValid && ph != null && Double.isFinite(ph);
            case WATER_TEMPERATURE:
                return waterTemperatureValid && waterTemperature != null && Double.isFinite(waterTemperature);
            case WATER_LEVEL:
                return waterLevelValid && waterLevel != null && Double.isFinite(waterLevel);
            case AIR_TEMPERATURE:
                return airTemperatureValid && airTemperature != null && Double.isFinite(airTemperature);
            case HUMIDITY:
                return humidityValid && humidity != null && Double.isFinite(humidity);
            default:
                return false;
        }
    }

    public boolean hasAllCoreSensorsValid() {
        return isReadingValid(ParameterType.PH)
                && isReadingValid(ParameterType.WATER_TEMPERATURE)
                && isReadingValid(ParameterType.WATER_LEVEL)
                && isReadingValid(ParameterType.AIR_TEMPERATURE)
                && isReadingValid(ParameterType.HUMIDITY)
                && isFlowReadingValid();
    }

    public boolean isFlowReadingValid() {
        return flowValid && flowRateLpm != null && Double.isFinite(flowRateLpm) && flowRateLpm >= 0.0;
    }

    public String getRecordId() {
        return recordId;
    }

    public void setRecordId(String recordId) {
        this.recordId = recordId;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public String getBootSessionId() {
        return bootSessionId;
    }

    public void setBootSessionId(String bootSessionId) {
        this.bootSessionId = bootSessionId;
    }

    public long getSequenceNumber() {
        return sequenceNumber;
    }

    public void setSequenceNumber(long sequenceNumber) {
        this.sequenceNumber = sequenceNumber;
    }

    public long getObservationTimestamp() {
        return observationTimestamp;
    }

    public void setObservationTimestamp(long observationTimestamp) {
        this.observationTimestamp = observationTimestamp;
    }

    public long getReceiptTimestamp() {
        return receiptTimestamp;
    }

    public void setReceiptTimestamp(long receiptTimestamp) {
        this.receiptTimestamp = receiptTimestamp;
    }

    public String getDataSource() {
        return dataSource;
    }

    public void setDataSource(String dataSource) {
        this.dataSource = dataSource;
    }

    public boolean isSimulated() {
        return simulated;
    }

    public void setSimulated(boolean simulated) {
        this.simulated = simulated;
    }

    public DeviceConnectionStatus getConnectionStatus() {
        return connectionStatus == null ? DeviceConnectionStatus.OFFLINE : connectionStatus;
    }

    public void setConnectionStatus(DeviceConnectionStatus connectionStatus) {
        this.connectionStatus = connectionStatus;
    }

    public Double getPh() {
        return ph;
    }

    public void setPh(Double ph) {
        this.ph = ph;
    }

    public boolean isPhValid() {
        return phValid;
    }

    public void setPhValid(boolean phValid) {
        this.phValid = phValid;
    }

    public Double getWaterTemperature() {
        return waterTemperature;
    }

    public void setWaterTemperature(Double waterTemperature) {
        this.waterTemperature = waterTemperature;
    }

    public boolean isWaterTemperatureValid() {
        return waterTemperatureValid;
    }

    public void setWaterTemperatureValid(boolean waterTemperatureValid) {
        this.waterTemperatureValid = waterTemperatureValid;
    }

    public Double getWaterLevel() {
        return waterLevel;
    }

    public void setWaterLevel(Double waterLevel) {
        this.waterLevel = waterLevel;
    }

    public boolean isWaterLevelValid() {
        return waterLevelValid;
    }

    public void setWaterLevelValid(boolean waterLevelValid) {
        this.waterLevelValid = waterLevelValid;
    }

    public Double getAirTemperature() {
        return airTemperature;
    }

    public void setAirTemperature(Double airTemperature) {
        this.airTemperature = airTemperature;
    }

    public boolean isAirTemperatureValid() {
        return airTemperatureValid;
    }

    public void setAirTemperatureValid(boolean airTemperatureValid) {
        this.airTemperatureValid = airTemperatureValid;
    }

    public Double getHumidity() {
        return humidity;
    }

    public void setHumidity(Double humidity) {
        this.humidity = humidity;
    }

    public boolean isHumidityValid() {
        return humidityValid;
    }

    public void setHumidityValid(boolean humidityValid) {
        this.humidityValid = humidityValid;
    }

    public Double getFlowRateLpm() {
        return flowRateLpm;
    }

    public void setFlowRateLpm(Double flowRateLpm) {
        this.flowRateLpm = flowRateLpm;
    }

    public boolean isFlowValid() {
        return flowValid;
    }

    public void setFlowValid(boolean flowValid) {
        this.flowValid = flowValid;
    }

    public ElectricalStatus getElectricalSupply() {
        return electricalSupply == null ? ElectricalStatus.UNKNOWN : electricalSupply;
    }

    public void setElectricalSupply(ElectricalStatus electricalSupply) {
        this.electricalSupply = electricalSupply;
    }

    public PumpStatus getPumpStatus() {
        return pumpStatus == null ? PumpStatus.UNKNOWN : pumpStatus;
    }

    public void setPumpStatus(PumpStatus pumpStatus) {
        this.pumpStatus = pumpStatus;
    }

    public CirculationStatus getCirculationStatus() {
        return circulationStatus == null ? CirculationStatus.UNKNOWN : circulationStatus;
    }

    public void setCirculationStatus(CirculationStatus circulationStatus) {
        this.circulationStatus = circulationStatus;
    }

    public BackupStatus getBackupStatus() {
        return backupStatus == null ? BackupStatus.UNAVAILABLE : backupStatus;
    }

    public void setBackupStatus(BackupStatus backupStatus) {
        this.backupStatus = backupStatus;
    }

    public boolean isBackupFeedbackOnly() {
        return backupFeedbackOnly;
    }

    public void setBackupFeedbackOnly(boolean backupFeedbackOnly) {
        this.backupFeedbackOnly = backupFeedbackOnly;
    }

    public SimulationScenario getActiveScenario() {
        return activeScenario;
    }

    public void setActiveScenario(SimulationScenario activeScenario) {
        this.activeScenario = activeScenario;
    }

    public TelemetryPayload copy() {
        TelemetryPayload clone = new TelemetryPayload();
        clone.recordId = this.recordId;
        clone.deviceId = this.deviceId;
        clone.bootSessionId = this.bootSessionId;
        clone.sequenceNumber = this.sequenceNumber;
        clone.observationTimestamp = this.observationTimestamp;
        clone.receiptTimestamp = this.receiptTimestamp;
        clone.dataSource = this.dataSource;
        clone.simulated = this.simulated;
        clone.connectionStatus = this.connectionStatus;
        clone.ph = this.ph;
        clone.phValid = this.phValid;
        clone.waterTemperature = this.waterTemperature;
        clone.waterTemperatureValid = this.waterTemperatureValid;
        clone.waterLevel = this.waterLevel;
        clone.waterLevelValid = this.waterLevelValid;
        clone.airTemperature = this.airTemperature;
        clone.airTemperatureValid = this.airTemperatureValid;
        clone.humidity = this.humidity;
        clone.humidityValid = this.humidityValid;
        clone.flowRateLpm = this.flowRateLpm;
        clone.flowValid = this.flowValid;
        clone.electricalSupply = this.electricalSupply;
        clone.pumpStatus = this.pumpStatus;
        clone.circulationStatus = this.circulationStatus;
        clone.backupStatus = this.backupStatus;
        clone.backupFeedbackOnly = this.backupFeedbackOnly;
        clone.activeScenario = this.activeScenario;
        return clone;
    }
}
