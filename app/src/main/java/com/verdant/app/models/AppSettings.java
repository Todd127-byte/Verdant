package com.verdant.app.models;

import java.util.EnumMap;
import java.util.Map;

/**
 * Persistent application configuration: monitoring thresholds, notification preferences,
 * simulator timing, and data source selection.
 */
public class AppSettings {
    private Map<ParameterType, ThresholdConfig> thresholds;
    private double normalMinFlowRateLpm;
    private double reducedMinFlowRateLpm;
    private boolean notificationsEnabled;
    private boolean systemNotificationsEnabled;
    private boolean criticalOnlyNotifications;
    private long samplingIntervalMs;
    private double simulationSpeed;
    private long staleThresholdMs;
    private DataSourceMode dataSourceMode;
    private String deviceId;
    private String farmName;
    private String facilityName;
    private String configurationVersion;
    private String firebaseDatabaseUrl;

    public AppSettings() {
        this.thresholds = new EnumMap<>(ParameterType.class);
        for (ParameterType type : ParameterType.values()) {
            this.thresholds.put(type, ThresholdConfig.createDefault(type));
        }
        this.normalMinFlowRateLpm = 1.0;
        this.reducedMinFlowRateLpm = 0.05;
        this.notificationsEnabled = true;
        this.systemNotificationsEnabled = true;
        this.criticalOnlyNotifications = false;
        this.samplingIntervalMs = 5000L;
        this.simulationSpeed = 1.0;
        this.staleThresholdMs = 20000L;
        this.dataSourceMode = DataSourceMode.SIMULATION;
        this.deviceId = "verdant_device_001";
        this.farmName = "Batoy's Hydroponic Farm";
        this.facilityName = "Greenhouse 01";
        this.configurationVersion = "1.0";
        this.firebaseDatabaseUrl = "";
    }

    public static AppSettings createDefaults() {
        return new AppSettings();
    }

    public Map<ParameterType, ThresholdConfig> getThresholds() {
        if (thresholds == null) {
            thresholds = new EnumMap<>(ParameterType.class);
        }
        for (ParameterType type : ParameterType.values()) {
            if (!thresholds.containsKey(type) || thresholds.get(type) == null) {
                thresholds.put(type, ThresholdConfig.createDefault(type));
            }
        }
        return thresholds;
    }

    public void setThresholds(Map<ParameterType, ThresholdConfig> thresholds) {
        this.thresholds = new EnumMap<>(ParameterType.class);
        if (thresholds != null) {
            for (Map.Entry<ParameterType, ThresholdConfig> entry : thresholds.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    this.thresholds.put(entry.getKey(), entry.getValue().copy());
                }
            }
        }
        getThresholds();
    }

    public ThresholdConfig getThreshold(ParameterType type) {
        return getThresholds().get(type);
    }

    public int getActiveThresholdCount() {
        int count = 0;
        for (ThresholdConfig config : getThresholds().values()) {
            if (config != null && config.isEnabled()) {
                count++;
            }
        }
        return count;
    }

    public double getNormalMinFlowRateLpm() {
        return normalMinFlowRateLpm;
    }

    public void setNormalMinFlowRateLpm(double normalMinFlowRateLpm) {
        this.normalMinFlowRateLpm = normalMinFlowRateLpm;
    }

    public double getReducedMinFlowRateLpm() {
        return reducedMinFlowRateLpm;
    }

    public void setReducedMinFlowRateLpm(double reducedMinFlowRateLpm) {
        this.reducedMinFlowRateLpm = reducedMinFlowRateLpm;
    }

    public boolean isNotificationsEnabled() {
        return notificationsEnabled;
    }

    public void setNotificationsEnabled(boolean notificationsEnabled) {
        this.notificationsEnabled = notificationsEnabled;
    }

    public boolean isSystemNotificationsEnabled() {
        return systemNotificationsEnabled;
    }

    public void setSystemNotificationsEnabled(boolean systemNotificationsEnabled) {
        this.systemNotificationsEnabled = systemNotificationsEnabled;
    }

    public boolean isCriticalOnlyNotifications() {
        return criticalOnlyNotifications;
    }

    public void setCriticalOnlyNotifications(boolean criticalOnlyNotifications) {
        this.criticalOnlyNotifications = criticalOnlyNotifications;
    }

    public long getSamplingIntervalMs() {
        return samplingIntervalMs;
    }

    public void setSamplingIntervalMs(long samplingIntervalMs) {
        this.samplingIntervalMs = samplingIntervalMs;
    }

    public double getSimulationSpeed() {
        return simulationSpeed;
    }

    public void setSimulationSpeed(double simulationSpeed) {
        this.simulationSpeed = simulationSpeed;
    }

    public long getStaleThresholdMs() {
        return staleThresholdMs;
    }

    public void setStaleThresholdMs(long staleThresholdMs) {
        this.staleThresholdMs = staleThresholdMs;
    }

    public DataSourceMode getDataSourceMode() {
        return dataSourceMode == null ? DataSourceMode.SIMULATION : dataSourceMode;
    }

    public void setDataSourceMode(DataSourceMode dataSourceMode) {
        this.dataSourceMode = dataSourceMode == null ? DataSourceMode.SIMULATION : dataSourceMode;
    }

    public String getDeviceId() {
        return deviceId == null || deviceId.trim().isEmpty() ? "verdant_device_001" : deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public String getFarmName() {
        return farmName == null || farmName.trim().isEmpty() ? "Batoy's Hydroponic Farm" : farmName;
    }

    public void setFarmName(String farmName) {
        this.farmName = farmName;
    }

    public String getFacilityName() {
        return facilityName == null || facilityName.trim().isEmpty() ? "Greenhouse 01" : facilityName;
    }

    public void setFacilityName(String facilityName) {
        this.facilityName = facilityName;
    }

    public String getConfigurationVersion() {
        return configurationVersion == null ? "1.0" : configurationVersion;
    }

    public void setConfigurationVersion(String configurationVersion) {
        this.configurationVersion = configurationVersion;
    }

    public String getFirebaseDatabaseUrl() {
        return firebaseDatabaseUrl == null ? "" : firebaseDatabaseUrl.trim();
    }

    public void setFirebaseDatabaseUrl(String firebaseDatabaseUrl) {
        this.firebaseDatabaseUrl = firebaseDatabaseUrl;
    }

    public AppSettings copy() {
        AppSettings clone = new AppSettings();
        clone.setThresholds(this.thresholds);
        clone.normalMinFlowRateLpm = this.normalMinFlowRateLpm;
        clone.reducedMinFlowRateLpm = this.reducedMinFlowRateLpm;
        clone.notificationsEnabled = this.notificationsEnabled;
        clone.systemNotificationsEnabled = this.systemNotificationsEnabled;
        clone.criticalOnlyNotifications = this.criticalOnlyNotifications;
        clone.samplingIntervalMs = this.samplingIntervalMs;
        clone.simulationSpeed = this.simulationSpeed;
        clone.staleThresholdMs = this.staleThresholdMs;
        clone.dataSourceMode = this.dataSourceMode;
        clone.deviceId = this.deviceId;
        clone.farmName = this.farmName;
        clone.facilityName = this.facilityName;
        clone.configurationVersion = this.configurationVersion;
        clone.firebaseDatabaseUrl = this.firebaseDatabaseUrl;
        return clone;
    }
}
