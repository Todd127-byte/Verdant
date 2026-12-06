package com.verdant.app;

import com.verdant.app.models.AlertSeverity;
import com.verdant.app.models.AppSettings;
import com.verdant.app.models.BackupStatus;
import com.verdant.app.models.CirculationStatus;
import com.verdant.app.models.DeviceConnectionStatus;
import com.verdant.app.models.ElectricalStatus;
import com.verdant.app.models.EventStatus;
import com.verdant.app.models.ParameterStatus;
import com.verdant.app.models.ParameterType;
import com.verdant.app.models.PumpStatus;
import com.verdant.app.models.SystemEvent;
import com.verdant.app.models.TelemetryPayload;
import com.verdant.app.models.ThresholdConfig;
import com.verdant.app.models.VerdantNotification;
import com.verdant.app.utils.TelemetryEvaluator;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests verifying Verdant's core safety invariants:
 * threshold evaluation, pump/circulation independence, sensor fault handling,
 * event deduplication, recovery evidence gating, stale detection, and packet ordering.
 */
public class TelemetryEvaluatorTest {

    private TelemetryPayload createHealthyPayload(long obsTimestamp, long seq) {
        TelemetryPayload p = new TelemetryPayload();
        p.setDeviceId("verdant_device_001");
        p.setBootSessionId("boot_1");
        p.setSequenceNumber(seq);
        p.setObservationTimestamp(obsTimestamp);
        p.setReceiptTimestamp(obsTimestamp);
        p.setConnectionStatus(DeviceConnectionStatus.ONLINE);
        p.setElectricalSupply(ElectricalStatus.AVAILABLE);
        p.setPumpStatus(PumpStatus.RUNNING);
        p.setBackupStatus(BackupStatus.INACTIVE);
        p.setPh(6.2);
        p.setPhValid(true);
        p.setWaterTemperature(23.5);
        p.setWaterTemperatureValid(true);
        p.setWaterLevel(72.0);
        p.setWaterLevelValid(true);
        p.setAirTemperature(26.5);
        p.setAirTemperatureValid(true);
        p.setHumidity(68.0);
        p.setHumidityValid(true);
        p.setFlowRateLpm(1.7);
        p.setFlowValid(true);
        p.setCirculationStatus(CirculationStatus.NORMAL);
        return p;
    }

    @Test
    public void circulationClassification_isIndependentOfPumpState() {
        AppSettings settings = AppSettings.createDefaults();
        // Valid zero flow with pump running must classify as NO_FLOW
        assertEquals(CirculationStatus.NO_FLOW,
                TelemetryEvaluator.classifyCirculation(0.0, true, settings));

        // Valid reduced flow must classify as REDUCED
        assertEquals(CirculationStatus.REDUCED,
                TelemetryEvaluator.classifyCirculation(0.55, true, settings));

        // Valid normal flow must classify as NORMAL
        assertEquals(CirculationStatus.NORMAL,
                TelemetryEvaluator.classifyCirculation(1.50, true, settings));

        // Invalid/unmeasured flow must NEVER report NO_FLOW or NORMAL even if flowRate=0.0
        assertEquals(CirculationStatus.UNKNOWN,
                TelemetryEvaluator.classifyCirculation(0.0, false, settings));
        assertEquals(CirculationStatus.UNKNOWN,
                TelemetryEvaluator.classifyCirculation(null, true, settings));
    }

    @Test
    public void thresholdEvaluation_handlesWarningCriticalDisabledAndMissing() {
        AppSettings settings = AppSettings.createDefaults();
        TelemetryPayload p = createHealthyPayload(1000L, 1L);

        assertEquals(ParameterStatus.NORMAL,
                TelemetryEvaluator.evaluateParameter(ParameterType.WATER_TEMPERATURE, p, settings));

        // Slightly above 25.0 max (25.8) -> WARNING
        p.setWaterTemperature(25.8);
        assertEquals(ParameterStatus.WARNING,
                TelemetryEvaluator.evaluateParameter(ParameterType.WATER_TEMPERATURE, p, settings));

        // Far above 25.0 max (31.0) -> CRITICAL
        p.setWaterTemperature(31.0);
        assertEquals(ParameterStatus.CRITICAL,
                TelemetryEvaluator.evaluateParameter(ParameterType.WATER_TEMPERATURE, p, settings));

        // Missing/invalid reading -> UNAVAILABLE (never zero)
        p.setWaterTemperature(null);
        p.setWaterTemperatureValid(false);
        assertEquals(ParameterStatus.UNAVAILABLE,
                TelemetryEvaluator.evaluateParameter(ParameterType.WATER_TEMPERATURE, p, settings));

        // Disabled parameter -> DISABLED even when value is out of range
        ThresholdConfig cfg = settings.getThreshold(ParameterType.WATER_TEMPERATURE);
        cfg.setEnabled(false);
        p.setWaterTemperature(35.0);
        p.setWaterTemperatureValid(true);
        assertEquals(ParameterStatus.DISABLED,
                TelemetryEvaluator.evaluateParameter(ParameterType.WATER_TEMPERATURE, p, settings));
    }

    @Test
    public void duplicateEventsAndNotifications_arePreventedForOngoingOutage() {
        AppSettings settings = AppSettings.createDefaults();
        List<SystemEvent> active = new ArrayList<>();

        TelemetryPayload p1 = createHealthyPayload(10_000L, 1L);
        p1.setElectricalSupply(ElectricalStatus.INTERRUPTED);
        p1.setPumpStatus(PumpStatus.STOPPED);

        TelemetryEvaluator.EvaluationOutcome o1 =
                TelemetryEvaluator.processTelemetry(p1, settings, active, 10_000L);
        active.addAll(o1.createdEvents);

        assertEquals(2, o1.createdEvents.size()); // Power interruption + Pump stopped
        assertEquals(2, o1.generatedNotifications.size());

        // Second packet with same ongoing outage must NOT create duplicate active events or alerts
        TelemetryPayload p2 = createHealthyPayload(15_000L, 2L);
        p2.setElectricalSupply(ElectricalStatus.INTERRUPTED);
        p2.setPumpStatus(PumpStatus.STOPPED);

        TelemetryEvaluator.EvaluationOutcome o2 =
                TelemetryEvaluator.processTelemetry(p2, settings, active, 15_000L);

        assertEquals(0, o2.createdEvents.size());
        assertEquals(0, o2.generatedNotifications.size());
        assertEquals(2, o2.updatedEvents.size());
    }

    @Test
    public void recoveryRequiresQualifyingEvidence_andAcknowledgingNotificationDoesNotResolveEvent() {
        AppSettings settings = AppSettings.createDefaults();
        List<SystemEvent> active = new ArrayList<>();

        // Trigger reduced circulation while pump still reports RUNNING
        TelemetryPayload reduced = createHealthyPayload(10_000L, 1L);
        reduced.setPumpStatus(PumpStatus.RUNNING);
        reduced.setFlowRateLpm(0.5);
        reduced.setFlowValid(true);

        TelemetryEvaluator.EvaluationOutcome o1 =
                TelemetryEvaluator.processTelemetry(reduced, settings, active, 10_000L);
        assertEquals(1, o1.createdEvents.size());
        SystemEvent circEvent = o1.createdEvents.get(0);
        active.add(circEvent);

        // Marking notification read does NOT mutate the SystemEvent status
        VerdantNotification notif = o1.generatedNotifications.get(0);
        notif.setRead(true);
        assertEquals(EventStatus.ACTIVE, circEvent.getStatus());

        // Flow sensor fault (flowValid=false) while pump runs must NOT resolve reduced circulation
        TelemetryPayload faultedFlow = createHealthyPayload(15_000L, 2L);
        faultedFlow.setPumpStatus(PumpStatus.RUNNING);
        faultedFlow.setFlowRateLpm(null);
        faultedFlow.setFlowValid(false);

        TelemetryEvaluator.EvaluationOutcome o2 =
                TelemetryEvaluator.processTelemetry(faultedFlow, settings, active, 15_000L);
        assertEquals(0, o2.resolvedEvents.size());
        assertEquals(EventStatus.ACTIVE, circEvent.getStatus());
        active.addAll(o2.createdEvents);

        // Valid normal flow measurement (1.65 L/min, flowValid=true) resolves both events
        TelemetryPayload recovered = createHealthyPayload(20_000L, 3L);
        recovered.setFlowRateLpm(1.65);
        recovered.setFlowValid(true);

        TelemetryEvaluator.EvaluationOutcome o3 =
                TelemetryEvaluator.processTelemetry(recovered, settings, active, 20_000L);
        assertEquals(2, o3.resolvedEvents.size());
        assertEquals(EventStatus.RESOLVED, circEvent.getStatus());
        assertTrue(circEvent.getRecoveryTime() == 20_000L);

        boolean hasResolvedNotif = false;
        for (VerdantNotification n : o3.generatedNotifications) {
            if (n.getSeverity() == AlertSeverity.RESOLVED) {
                hasResolvedNotif = true;
                break;
            }
        }
        assertTrue(hasResolvedNotif);
    }

    @Test
    public void staleDetection_andOutOfOrderPacketRejection_workCorrectly() {
        AppSettings settings = AppSettings.createDefaults();
        settings.setStaleThresholdMs(20_000L);

        TelemetryPayload current = createHealthyPayload(50_000L, 10L);
        TelemetryPayload older = createHealthyPayload(40_000L, 9L);
        TelemetryPayload duplicateSeq = createHealthyPayload(50_000L, 10L);
        TelemetryPayload newer = createHealthyPayload(55_000L, 11L);

        assertFalse(TelemetryEvaluator.shouldAcceptTelemetry(older, current));
        assertFalse(TelemetryEvaluator.shouldAcceptTelemetry(duplicateSeq, current));
        assertTrue(TelemetryEvaluator.shouldAcceptTelemetry(newer, current));

        // Fresh at +10s
        assertFalse(TelemetryEvaluator.isDataStale(current, 60_000L, settings.getStaleThresholdMs()));
        assertEquals(DeviceConnectionStatus.ONLINE,
                TelemetryEvaluator.evaluateConnectionStatus(current, 60_000L, settings.getStaleThresholdMs()));

        // Stale at +25s
        assertTrue(TelemetryEvaluator.isDataStale(current, 75_000L, settings.getStaleThresholdMs()));
        assertEquals(DeviceConnectionStatus.STALE,
                TelemetryEvaluator.evaluateConnectionStatus(current, 75_000L, settings.getStaleThresholdMs()));

        List<SystemEvent> active = new ArrayList<>();
        TelemetryEvaluator.EvaluationOutcome staleOutcome =
                TelemetryEvaluator.checkStaleness(current, settings, active, 75_000L);
        assertEquals(1, staleOutcome.createdEvents.size());
        assertNotNull(staleOutcome.createdEvents.get(0));
    }
}
