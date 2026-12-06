package com.verdant.app.models;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregated state consumed by the Dashboard screen.
 */
public class DashboardSnapshot {
    private TelemetryPayload latestTelemetry;
    private AppSettings settings;
    private SimulatorState simulatorState;
    private DeviceConnectionStatus effectiveConnectionStatus;
    private boolean dataStale;
    private Map<ParameterType, ParameterStatus> parameterStatuses;
    private Map<ParameterType, TrendDirection> parameterTrends;
    private List<SystemEvent> activeEvents;
    private int unreadNotificationCount;
    private String sourceBannerNotice;
    private long evaluatedAtTimestamp;

    public DashboardSnapshot() {
        this.parameterStatuses = new EnumMap<>(ParameterType.class);
        this.parameterTrends = new EnumMap<>(ParameterType.class);
        this.activeEvents = new ArrayList<>();
        this.effectiveConnectionStatus = DeviceConnectionStatus.OFFLINE;
    }

    public TelemetryPayload getLatestTelemetry() {
        return latestTelemetry;
    }

    public void setLatestTelemetry(TelemetryPayload latestTelemetry) {
        this.latestTelemetry = latestTelemetry;
    }

    public AppSettings getSettings() {
        return settings;
    }

    public void setSettings(AppSettings settings) {
        this.settings = settings;
    }

    public SimulatorState getSimulatorState() {
        return simulatorState;
    }

    public void setSimulatorState(SimulatorState simulatorState) {
        this.simulatorState = simulatorState;
    }

    public DeviceConnectionStatus getEffectiveConnectionStatus() {
        return effectiveConnectionStatus == null
                ? DeviceConnectionStatus.OFFLINE : effectiveConnectionStatus;
    }

    public void setEffectiveConnectionStatus(DeviceConnectionStatus effectiveConnectionStatus) {
        this.effectiveConnectionStatus = effectiveConnectionStatus;
    }

    public boolean isDataStale() {
        return dataStale;
    }

    public void setDataStale(boolean dataStale) {
        this.dataStale = dataStale;
    }

    public Map<ParameterType, ParameterStatus> getParameterStatuses() {
        return parameterStatuses;
    }

    public void setParameterStatuses(Map<ParameterType, ParameterStatus> parameterStatuses) {
        this.parameterStatuses = parameterStatuses != null
                ? parameterStatuses : new EnumMap<>(ParameterType.class);
    }

    public ParameterStatus getParameterStatus(ParameterType type) {
        ParameterStatus status = parameterStatuses.get(type);
        return status == null ? ParameterStatus.UNAVAILABLE : status;
    }

    public Map<ParameterType, TrendDirection> getParameterTrends() {
        return parameterTrends;
    }

    public void setParameterTrends(Map<ParameterType, TrendDirection> parameterTrends) {
        this.parameterTrends = parameterTrends != null
                ? parameterTrends : new EnumMap<>(ParameterType.class);
    }

    public TrendDirection getParameterTrend(ParameterType type) {
        TrendDirection trend = parameterTrends.get(type);
        return trend == null ? TrendDirection.UNKNOWN : trend;
    }

    public List<SystemEvent> getActiveEvents() {
        return activeEvents;
    }

    public void setActiveEvents(List<SystemEvent> activeEvents) {
        this.activeEvents = activeEvents != null ? activeEvents : new ArrayList<>();
    }

    public int getUnreadNotificationCount() {
        return unreadNotificationCount;
    }

    public void setUnreadNotificationCount(int unreadNotificationCount) {
        this.unreadNotificationCount = unreadNotificationCount;
    }

    public String getSourceBannerNotice() {
        return sourceBannerNotice;
    }

    public void setSourceBannerNotice(String sourceBannerNotice) {
        this.sourceBannerNotice = sourceBannerNotice;
    }

    public long getEvaluatedAtTimestamp() {
        return evaluatedAtTimestamp;
    }

    public void setEvaluatedAtTimestamp(long evaluatedAtTimestamp) {
        this.evaluatedAtTimestamp = evaluatedAtTimestamp;
    }
}
