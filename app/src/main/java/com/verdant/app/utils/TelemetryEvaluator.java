package com.verdant.app.utils;

import com.verdant.app.models.AlertSeverity;
import com.verdant.app.models.AppSettings;
import com.verdant.app.models.BackupStatus;
import com.verdant.app.models.CirculationStatus;
import com.verdant.app.models.DeviceConnectionStatus;
import com.verdant.app.models.ElectricalStatus;
import com.verdant.app.models.EventCategory;
import com.verdant.app.models.EventStatus;
import com.verdant.app.models.EventTimelineEntry;
import com.verdant.app.models.ParameterStatus;
import com.verdant.app.models.ParameterType;
import com.verdant.app.models.PumpStatus;
import com.verdant.app.models.SystemEvent;
import com.verdant.app.models.TelemetryPayload;
import com.verdant.app.models.ThresholdConfig;
import com.verdant.app.models.TrendDirection;
import com.verdant.app.models.VerdantNotification;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Pure-Java monitoring evaluator implementing Verdant's core safety and independence rules:
 * - Pump status never proves nutrient circulation.
 * - Unavailable sensor readings remain invalid/unknown (never replaced with zero).
 * - Delayed or out-of-order telemetry packets never overwrite newer observations.
 * - Duplicate active events and duplicate notifications are prevented per condition episode.
 * - Operational events resolve only upon qualifying evidence of recovery.
 */
public final class TelemetryEvaluator {

    private TelemetryEvaluator() {
    }

    public static final String COND_POWER_INTERRUPTION = "POWER_INTERRUPTION";
    public static final String COND_PUMP_STOPPED = "PUMP_STOPPED";
    public static final String COND_CIRCULATION_REDUCED = "CIRCULATION_REDUCED";
    public static final String COND_CIRCULATION_NO_FLOW = "CIRCULATION_NO_FLOW";
    public static final String COND_BACKUP_ACTIVE = "BACKUP_ACTIVE";
    public static final String COND_BACKUP_UNAVAILABLE = "BACKUP_UNAVAILABLE";
    public static final String COND_CONNECTION_OFFLINE = "CONNECTION_OFFLINE";
    public static final String COND_DATA_STALE = "DATA_STALE";
    public static final String COND_SENSOR_FLOW_UNAVAILABLE = "SENSOR_UNAVAILABLE_FLOW";

    public static String sensorUnavailableKey(ParameterType type) {
        return "SENSOR_UNAVAILABLE_" + type.name();
    }

    public static String thresholdKey(ParameterType type) {
        return "THRESHOLD_" + type.name();
    }

    /**
     * Classifies nutrient circulation strictly from valid flow measurements.
     * Pump status is intentionally not accepted as input.
     */
    public static CirculationStatus classifyCirculation(Double flowRateLpm, boolean flowValid, AppSettings settings) {
        if (!flowValid || flowRateLpm == null || !Double.isFinite(flowRateLpm) || flowRateLpm < 0.0) {
            return CirculationStatus.UNKNOWN;
        }
        double reducedFloor = settings != null ? settings.getReducedMinFlowRateLpm() : 0.05;
        double normalMin = settings != null ? settings.getNormalMinFlowRateLpm() : 1.0;

        if (flowRateLpm <= reducedFloor) {
            return CirculationStatus.NO_FLOW;
        }
        if (flowRateLpm < normalMin) {
            return CirculationStatus.REDUCED;
        }
        return CirculationStatus.NORMAL;
    }

    /**
     * Prevents delayed older telemetry packets or duplicate sequence numbers from overwriting
     * newer observations.
     */
    public static boolean shouldAcceptTelemetry(TelemetryPayload incoming, TelemetryPayload current) {
        if (incoming == null || incoming.getObservationTimestamp() <= 0L) {
            return false;
        }
        if (current == null || current.getObservationTimestamp() <= 0L) {
            return true;
        }
        if (incoming.getObservationTimestamp() < current.getObservationTimestamp()) {
            return false;
        }
        if (incoming.getObservationTimestamp() == current.getObservationTimestamp()) {
            String inBoot = incoming.getBootSessionId();
            String curBoot = current.getBootSessionId();
            if (inBoot != null && inBoot.equals(curBoot)
                    && incoming.getSequenceNumber() <= current.getSequenceNumber()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Evaluates effective connection status accounting for stale age thresholds.
     */
    public static DeviceConnectionStatus evaluateConnectionStatus(
            TelemetryPayload latest, long nowMillis, long staleThresholdMs) {
        if (latest == null || latest.getObservationTimestamp() <= 0L) {
            return DeviceConnectionStatus.OFFLINE;
        }
        if (latest.getConnectionStatus() == DeviceConnectionStatus.OFFLINE) {
            return DeviceConnectionStatus.OFFLINE;
        }
        long ageMs = Math.max(0L, nowMillis - latest.getObservationTimestamp());
        if (latest.getConnectionStatus() == DeviceConnectionStatus.STALE
                || (staleThresholdMs > 0 && ageMs >= staleThresholdMs)) {
            return DeviceConnectionStatus.STALE;
        }
        return DeviceConnectionStatus.ONLINE;
    }

    public static boolean isDataStale(TelemetryPayload latest, long nowMillis, long staleThresholdMs) {
        if (latest == null || latest.getObservationTimestamp() <= 0L) {
            return false;
        }
        return latest.getConnectionStatus() == DeviceConnectionStatus.STALE
                || (staleThresholdMs > 0L
                && (nowMillis - latest.getObservationTimestamp()) >= staleThresholdMs);
    }

    /**
     * Evaluates a single crop parameter against configured thresholds.
     */
    public static ParameterStatus evaluateParameter(
            ParameterType type, TelemetryPayload payload, AppSettings settings) {
        if (type == null || payload == null) {
            return ParameterStatus.UNAVAILABLE;
        }
        ThresholdConfig config = settings != null ? settings.getThreshold(type) : ThresholdConfig.createDefault(type);
        if (config != null && !config.isEnabled()) {
            return ParameterStatus.DISABLED;
        }
        if (!payload.isReadingValid(type)) {
            return ParameterStatus.UNAVAILABLE;
        }
        Double value = payload.getReading(type);
        if (value == null || config == null) {
            return ParameterStatus.UNAVAILABLE;
        }
        double min = config.getMinValue();
        double max = config.getMaxValue();
        if (value >= min && value <= max) {
            return ParameterStatus.NORMAL;
        }
        double margin = Math.max(warningMarginFor(type), (max - min) * 0.25);
        if (value < min - margin || value > max + margin) {
            return ParameterStatus.CRITICAL;
        }
        return ParameterStatus.WARNING;
    }

    private static double warningMarginFor(ParameterType type) {
        switch (type) {
            case PH:
                return 0.4;
            case WATER_TEMPERATURE:
                return 2.0;
            case WATER_LEVEL:
                return 15.0;
            case AIR_TEMPERATURE:
                return 3.0;
            case HUMIDITY:
                return 10.0;
            default:
                return 1.0;
        }
    }

    public static Map<ParameterType, ParameterStatus> evaluateAllParameters(
            TelemetryPayload payload, AppSettings settings) {
        Map<ParameterType, ParameterStatus> map = new EnumMap<>(ParameterType.class);
        for (ParameterType type : ParameterType.values()) {
            map.put(type, evaluateParameter(type, payload, settings));
        }
        return map;
    }

    public static Map<ParameterType, TrendDirection> computeTrends(
            TelemetryPayload current, TelemetryPayload previous) {
        Map<ParameterType, TrendDirection> trends = new EnumMap<>(ParameterType.class);
        for (ParameterType type : ParameterType.values()) {
            trends.put(type, computeTrend(type, current, previous));
        }
        return trends;
    }

    public static TrendDirection computeTrend(
            ParameterType type, TelemetryPayload current, TelemetryPayload previous) {
        if (current == null || previous == null
                || !current.isReadingValid(type) || !previous.isReadingValid(type)) {
            return TrendDirection.UNKNOWN;
        }
        Double cur = current.getReading(type);
        Double prev = previous.getReading(type);
        if (cur == null || prev == null) {
            return TrendDirection.UNKNOWN;
        }
        double delta = cur - prev;
        double epsilon = type == ParameterType.PH ? 0.04 : 0.15;
        if (delta > epsilon) {
            return TrendDirection.UP;
        }
        if (delta < -epsilon) {
            return TrendDirection.DOWN;
        }
        return TrendDirection.STEADY;
    }

    /**
     * Result of evaluating a telemetry frame or freshness check against active events.
     */
    public static class EvaluationOutcome {
        public final List<SystemEvent> createdEvents = new ArrayList<>();
        public final List<SystemEvent> updatedEvents = new ArrayList<>();
        public final List<SystemEvent> resolvedEvents = new ArrayList<>();
        public final List<VerdantNotification> generatedNotifications = new ArrayList<>();
    }

    /**
     * Processes a fresh telemetry packet against currently active events, enforcing
     * deduplication and recovery evidence rules.
     */
    public static EvaluationOutcome processTelemetry(
            TelemetryPayload payload,
            AppSettings settings,
            List<SystemEvent> currentlyActiveEvents,
            long nowMillis) {
        EvaluationOutcome outcome = new EvaluationOutcome();
        if (payload == null) {
            return outcome;
        }
        Map<String, SystemEvent> activeByKey = indexActiveEvents(currentlyActiveEvents);
        long obsTime = payload.getObservationTimestamp() > 0 ? payload.getObservationTimestamp() : nowMillis;
        boolean hadActiveBefore = !activeByKey.isEmpty();

        // Status-only offline/stale updates are not recovery evidence for physical conditions.
        // Keep the last sensor snapshot intact until fresh online telemetry arrives.
        if (payload.getConnectionStatus() == DeviceConnectionStatus.OFFLINE) {
            reconcileCondition(
                    activeByKey, outcome, COND_CONNECTION_OFFLINE,
                    true, false,
                    "Device Connection Lost",
                    "Telemetry unit " + payload.getDeviceId() + " transitioned offline. Last known readings remain preserved.",
                    EventCategory.CONNECTION, AlertSeverity.CRITICAL,
                    "Device reported offline",
                    "Device reconnected",
                    "Device resumed online telemetry transmission.",
                    payload, obsTime, nowMillis);
            return outcome;
        }
        if (isDataStale(payload, nowMillis,
                settings != null ? settings.getStaleThresholdMs() : 20000L)) {
            return checkStaleness(payload, settings, currentlyActiveEvents, nowMillis);
        }

        // 1. Electrical supply
        boolean powerDown = payload.getElectricalSupply() == ElectricalStatus.INTERRUPTED;
        boolean powerRestored = payload.getElectricalSupply() == ElectricalStatus.AVAILABLE;
        reconcileCondition(
                activeByKey, outcome, COND_POWER_INTERRUPTION,
                powerDown, powerRestored,
                "Electrical Supply Interruption",
                "Utility electrical supply became unavailable on " + payload.getDeviceId() + ".",
                EventCategory.ELECTRICAL, AlertSeverity.CRITICAL,
                "Utility supply unavailable",
                "Utility supply restored",
                "Electrical supply confirmed available.",
                payload, obsTime, nowMillis);

        // 2. Temporary backup feedback
        boolean backupActive = payload.getBackupStatus() == BackupStatus.ACTIVE;
        boolean backupInactive = payload.getBackupStatus() == BackupStatus.INACTIVE;
        reconcileCondition(
                activeByKey, outcome, COND_BACKUP_ACTIVE,
                backupActive, backupInactive && powerRestored,
                "Temporary Backup Activated",
                "Hardware feedback indicates temporary backup power is active (feedback only; does not verify battery capacity).",
                EventCategory.BACKUP, AlertSeverity.WARNING,
                "Backup feedback reported ACTIVE",
                "Backup returned to standby",
                "Utility restored and backup feedback returned to inactive.",
                payload, obsTime, nowMillis);

        boolean backupUnavailableDuringOutage = powerDown && payload.getBackupStatus() == BackupStatus.UNAVAILABLE;
        boolean backupNoLongerUnavailable = powerRestored || payload.getBackupStatus() != BackupStatus.UNAVAILABLE;
        reconcileCondition(
                activeByKey, outcome, COND_BACKUP_UNAVAILABLE,
                backupUnavailableDuringOutage, backupNoLongerUnavailable,
                "Temporary Backup Unavailable",
                "Utility power is interrupted and temporary backup feedback reports unavailable.",
                EventCategory.BACKUP, AlertSeverity.CRITICAL,
                "Backup unavailable during outage",
                "Backup unavailable condition cleared",
                "Utility power restored or backup feedback became available.",
                payload, obsTime, nowMillis);

        // 3. NFT Pump status (independent of circulation)
        boolean pumpStopped = payload.getPumpStatus() == PumpStatus.STOPPED;
        boolean pumpRunning = payload.getPumpStatus() == PumpStatus.RUNNING;
        reconcileCondition(
                activeByKey, outcome, COND_PUMP_STOPPED,
                pumpStopped, pumpRunning,
                "NFT Pump Stopped",
                "NFT pump status transitioned to STOPPED. Check power, pump relay, and independent flow rate.",
                EventCategory.PUMP, AlertSeverity.CRITICAL,
                "NFT pump reported STOPPED",
                "NFT pump running again",
                "Pump status confirmed RUNNING.",
                payload, obsTime, nowMillis);

        // 4. Nutrient solution circulation (classified strictly from valid flow measurements)
        CirculationStatus circulation = classifyCirculation(
                payload.getFlowRateLpm(), payload.isFlowValid(), settings);
        payload.setCirculationStatus(circulation);

        boolean flowSensorValid = payload.isFlowReadingValid();
        boolean circulationNormal = flowSensorValid && circulation == CirculationStatus.NORMAL;

        if (circulation == CirculationStatus.NO_FLOW && activeByKey.containsKey(COND_CIRCULATION_REDUCED)) {
            resolveWithEvidence(
                    activeByKey, outcome, COND_CIRCULATION_REDUCED,
                    "Escalated to No Circulation",
                    "Flow decreased further to zero-flow evidence (" + FormatUtils.formatFlow(payload.getFlowRateLpm(), true) + ").",
                    payload, obsTime, false);
        }

        reconcileCondition(
                activeByKey, outcome, COND_CIRCULATION_NO_FLOW,
                circulation == CirculationStatus.NO_FLOW,
                circulationNormal,
                "No Nutrient Circulation Detected",
                "Valid flow sensor recorded zero flow (" + FormatUtils.formatFlow(payload.getFlowRateLpm(), true)
                        + "). Immediate inspection required; pump status is " + payload.getPumpStatus().getLabel() + ".",
                EventCategory.CIRCULATION, AlertSeverity.CRITICAL,
                "Zero flow confirmed by flow sensor",
                "Nutrient circulation restored",
                "Flow sensor confirmed normal circulation (" + FormatUtils.formatFlow(payload.getFlowRateLpm(), true) + ").",
                payload, obsTime, nowMillis);

        reconcileCondition(
                activeByKey, outcome, COND_CIRCULATION_REDUCED,
                circulation == CirculationStatus.REDUCED,
                circulationNormal,
                "Reduced Nutrient Circulation",
                "Measured nutrient flow (" + FormatUtils.formatFlow(payload.getFlowRateLpm(), true)
                        + ") fell below configured normal flow rate while pump reports " + payload.getPumpStatus().getLabel() + ".",
                EventCategory.CIRCULATION, AlertSeverity.WARNING,
                "Reduced flow detected",
                "Nutrient circulation normalized",
                "Flow sensor confirmed normal circulation (" + FormatUtils.formatFlow(payload.getFlowRateLpm(), true) + ").",
                payload, obsTime, nowMillis);

        // Flow sensor fault: never resolve circulation outages without valid flow evidence!
        reconcileCondition(
                activeByKey, outcome, COND_SENSOR_FLOW_UNAVAILABLE,
                !flowSensorValid,
                flowSensorValid,
                "Flow Sensor Unavailable",
                "Nutrient flow telemetry became unavailable (valid=false). Circulation cannot be confirmed.",
                EventCategory.SENSOR, AlertSeverity.WARNING,
                "Flow reading unavailable",
                "Flow sensor reading restored",
                "Valid flow sensor measurements resumed.",
                payload, obsTime, nowMillis);

        // 5. Monitored crop parameters: sensor faults and threshold breaches
        for (ParameterType type : ParameterType.values()) {
            boolean valid = payload.isReadingValid(type);
            reconcileCondition(
                    activeByKey, outcome, sensorUnavailableKey(type),
                    !valid,
                    valid,
                    type.getDisplayName() + " Sensor Unavailable",
                    type.getDisplayName() + " sensor measurement is unavailable and was not replaced with zero.",
                    EventCategory.SENSOR, AlertSeverity.WARNING,
                    type.getDisplayName() + " sensor marked unavailable",
                    type.getDisplayName() + " sensor restored",
                    type.getDisplayName() + " sensor returned valid readings.",
                    payload, obsTime, nowMillis);

            ParameterStatus pStatus = evaluateParameter(type, payload, settings);
            ThresholdConfig cfg = settings != null ? settings.getThreshold(type) : ThresholdConfig.createDefault(type);
            boolean outOfBounds = (pStatus == ParameterStatus.WARNING || pStatus == ParameterStatus.CRITICAL);
            boolean monitoringDisabled = pStatus == ParameterStatus.DISABLED;
            boolean backInBounds = pStatus == ParameterStatus.NORMAL || monitoringDisabled;
            AlertSeverity sev = (pStatus == ParameterStatus.CRITICAL) ? AlertSeverity.CRITICAL : AlertSeverity.WARNING;

            String readingText = FormatUtils.formatParameterValue(type, payload.getReading(type), valid);
            String rangeText = cfg != null
                    ? String.format(Locale.US, "%.1f - %.1f %s", cfg.getMinValue(), cfg.getMaxValue(), type.getUnit())
                    : "";

            reconcileCondition(
                    activeByKey, outcome, thresholdKey(type),
                    outOfBounds,
                    backInBounds,
                    type.getDisplayName() + " Outside Configured Limits",
                    type.getDisplayName() + " measured " + readingText + " (configured range: " + rangeText + ").",
                    EventCategory.THRESHOLD, sev,
                    type.getDisplayName() + " breached threshold (" + readingText + ")",
                    monitoringDisabled
                            ? type.getDisplayName() + " Monitoring Disabled"
                            : type.getDisplayName() + " returned within limits",
                    monitoringDisabled
                            ? type.getDisplayName() + " threshold monitoring was disabled in configuration."
                            : type.getDisplayName() + " stabilized at " + readingText + " inside " + rangeText + ".",
                    payload, obsTime, nowMillis);
        }

        // 6. Connection offline & stale data recovery when online fresh packet arrives
        boolean isOnline = payload.getConnectionStatus() == DeviceConnectionStatus.ONLINE;
        reconcileCondition(
                activeByKey, outcome, COND_CONNECTION_OFFLINE,
                false,
                isOnline,
                "Device Connection Lost",
                "Telemetry unit " + payload.getDeviceId() + " transitioned offline. Last known readings remain preserved.",
                EventCategory.CONNECTION, AlertSeverity.CRITICAL,
                "Device reported offline",
                "Device reconnected",
                "Device resumed online telemetry transmission.",
                payload, obsTime, nowMillis);

        if (isOnline) {
            long staleMs = settings != null ? settings.getStaleThresholdMs() : 20000L;
            if (!isDataStale(payload, nowMillis, staleMs)) {
                resolveWithEvidence(
                        activeByKey, outcome, COND_DATA_STALE,
                        "Fresh Telemetry Resumed",
                        "Fresh online telemetry received from " + payload.getDeviceId() + ".",
                        payload, nowMillis, true);
            }
        }

        // If all previously active issues are now resolved, emit summary normal-operation notification
        if (hadActiveBefore && activeByKey.isEmpty() && !outcome.resolvedEvents.isEmpty()
                && outcome.createdEvents.isEmpty()) {
            boolean hasNormalSummary = false;
            for (VerdantNotification n : outcome.generatedNotifications) {
                if ("SYSTEM_NORMAL".equals(n.getConditionKey())) {
                    hasNormalSummary = true;
                    break;
                }
            }
            if (!hasNormalSummary && outcome.resolvedEvents.size() > 1) {
                VerdantNotification summary = new VerdantNotification();
                summary.setNotificationId(UUID.randomUUID().toString());
                summary.setConditionKey("SYSTEM_NORMAL");
                summary.setTitle("System Restored to Normal Operation");
                summary.setDescription("All previously active electrical, circulation, sensor, and threshold alerts have cleared.");
                summary.setCategory(EventCategory.RECOVERY);
                summary.setSeverity(AlertSeverity.RESOLVED);
                summary.setTimestamp(nowMillis);
                summary.setRead(false);
                summary.setRelatedEventId(outcome.resolvedEvents.get(0).getEventId());
                outcome.generatedNotifications.add(summary);
            }
        }

        return outcome;
    }

    /**
     * Checks staleness independently of incoming packets (e.g., while device is disconnected).
     */
    public static EvaluationOutcome checkStaleness(
            TelemetryPayload latest,
            AppSettings settings,
            List<SystemEvent> currentlyActiveEvents,
            long nowMillis) {
        EvaluationOutcome outcome = new EvaluationOutcome();
        if (latest == null) {
            return outcome;
        }
        long staleMs = settings != null ? settings.getStaleThresholdMs() : 20000L;
        if (isDataStale(latest, nowMillis, staleMs)) {
            Map<String, SystemEvent> activeByKey = indexActiveEvents(currentlyActiveEvents);
            reconcileCondition(
                    activeByKey, outcome, COND_DATA_STALE,
                    true, false,
                    "Monitoring Data Stale",
                    "No fresh telemetry received for over " + (staleMs / 1000L)
                            + " seconds. Displayed readings reflect last known values.",
                    EventCategory.CONNECTION, AlertSeverity.WARNING,
                    "Telemetry exceeded stale threshold",
                    "Fresh telemetry resumed",
                    "Telemetry freshness restored.",
                    latest, nowMillis, nowMillis);
        }
        return outcome;
    }

    private static Map<String, SystemEvent> indexActiveEvents(List<SystemEvent> events) {
        Map<String, SystemEvent> map = new HashMap<>();
        if (events != null) {
            for (SystemEvent event : events) {
                if (event != null && event.getStatus() == EventStatus.ACTIVE && event.getConditionKey() != null) {
                    map.put(event.getConditionKey(), event);
                }
            }
        }
        return map;
    }

    private static void reconcileCondition(
            Map<String, SystemEvent> activeByKey,
            EvaluationOutcome outcome,
            String conditionKey,
            boolean conditionActive,
            boolean recoveryEvidencePresent,
            String eventTitle,
            String eventSummary,
            EventCategory category,
            AlertSeverity severity,
            String detectTimelineTitle,
            String resolveTimelineTitle,
            String resolveDetail,
            TelemetryPayload snapshot,
            long eventTimestamp,
            long notificationTimestamp) {
        SystemEvent existing = activeByKey.get(conditionKey);
        if (conditionActive) {
            if (existing == null) {
                SystemEvent created = new SystemEvent();
                created.setEventId("evt_" + UUID.randomUUID().toString().substring(0, 8));
                created.setConditionKey(conditionKey);
                created.setTitle(eventTitle);
                created.setSummary(eventSummary);
                created.setCategory(category);
                created.setSeverity(severity);
                created.setStatus(EventStatus.ACTIVE);
                created.setStartTime(eventTimestamp);
                created.setDetectionTime(notificationTimestamp);
                created.setRecoveryTime(0L);
                created.setLastUpdatedTime(notificationTimestamp);
                created.setSupportingSnapshot(snapshot.copy());
                created.addTimelineEntry(new EventTimelineEntry(
                        eventTimestamp,
                        detectTimelineTitle,
                        buildSignalSummary(snapshot),
                        severity
                ));
                activeByKey.put(conditionKey, created);
                outcome.createdEvents.add(created);

                VerdantNotification notification = new VerdantNotification();
                notification.setNotificationId(UUID.randomUUID().toString());
                notification.setConditionKey(conditionKey);
                notification.setTitle(eventTitle);
                notification.setDescription(eventSummary);
                notification.setCategory(category);
                notification.setSeverity(severity);
                notification.setTimestamp(notificationTimestamp);
                notification.setRead(false);
                notification.setRelatedEventId(created.getEventId());
                outcome.generatedNotifications.add(notification);
            } else {
                existing.setLastUpdatedTime(notificationTimestamp);
                existing.setSupportingSnapshot(snapshot.copy());
                if (severity == AlertSeverity.CRITICAL && existing.getSeverity() != AlertSeverity.CRITICAL) {
                    existing.setSeverity(AlertSeverity.CRITICAL);
                    existing.addTimelineEntry(new EventTimelineEntry(
                            eventTimestamp,
                            "Severity escalated to Critical",
                            buildSignalSummary(snapshot),
                            AlertSeverity.CRITICAL
                    ));

                    VerdantNotification escalation = new VerdantNotification();
                    escalation.setNotificationId(UUID.randomUUID().toString());
                    escalation.setConditionKey(conditionKey + "_ESCALATED_CRITICAL");
                    escalation.setTitle(eventTitle);
                    escalation.setDescription("Severity escalated to Critical. " + eventSummary);
                    escalation.setCategory(category);
                    escalation.setSeverity(AlertSeverity.CRITICAL);
                    escalation.setTimestamp(notificationTimestamp);
                    escalation.setRead(false);
                    escalation.setRelatedEventId(existing.getEventId());
                    outcome.generatedNotifications.add(escalation);
                }
                outcome.updatedEvents.add(existing);
            }
        } else if (existing != null && recoveryEvidencePresent) {
            resolveWithEvidence(
                    activeByKey, outcome, conditionKey,
                    resolveTimelineTitle, resolveDetail,
                    snapshot, eventTimestamp, true);
        }
    }

    private static void resolveWithEvidence(
            Map<String, SystemEvent> activeByKey,
            EvaluationOutcome outcome,
            String conditionKey,
            String resolveTimelineTitle,
            String resolveDetail,
            TelemetryPayload snapshot,
            long recoveryTime,
            boolean emitNotification) {
        SystemEvent existing = activeByKey.remove(conditionKey);
        if (existing == null) {
            return;
        }
        existing.setStatus(EventStatus.RESOLVED);
        existing.setRecoveryTime(recoveryTime);
        existing.setLastUpdatedTime(recoveryTime);
        existing.setSupportingSnapshot(snapshot.copy());
        existing.addTimelineEntry(new EventTimelineEntry(
                recoveryTime,
                resolveTimelineTitle,
                resolveDetail + " (" + buildSignalSummary(snapshot) + ")",
                AlertSeverity.RESOLVED
        ));
        outcome.resolvedEvents.add(existing);

        if (emitNotification) {
            VerdantNotification notification = new VerdantNotification();
            notification.setNotificationId(UUID.randomUUID().toString());
            notification.setConditionKey(conditionKey + "_RESOLVED");
            notification.setTitle(resolveTimelineTitle);
            notification.setDescription(resolveDetail);
            notification.setCategory(EventCategory.RECOVERY);
            notification.setSeverity(AlertSeverity.RESOLVED);
            notification.setTimestamp(recoveryTime);
            notification.setRead(false);
            notification.setRelatedEventId(existing.getEventId());
            outcome.generatedNotifications.add(notification);
        }
    }

    public static String buildSignalSummary(TelemetryPayload p) {
        if (p == null) {
            return "No telemetry snapshot";
        }
        return String.format(Locale.US,
                "Power: %s | Pump: %s | Circulation: %s (%s) | Backup feedback: %s | Conn: %s",
                p.getElectricalSupply().getLabel(),
                p.getPumpStatus().getLabel(),
                p.getCirculationStatus().getLabel(),
                FormatUtils.formatFlow(p.getFlowRateLpm(), p.isFlowValid()),
                p.getBackupStatus().getLabel(),
                p.getConnectionStatus().getLabel());
    }
}
