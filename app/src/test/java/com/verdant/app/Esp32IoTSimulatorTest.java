package com.verdant.app;

import com.verdant.app.models.AppSettings;
import com.verdant.app.models.BackupStatus;
import com.verdant.app.models.CirculationStatus;
import com.verdant.app.models.ElectricalStatus;
import com.verdant.app.models.PumpStatus;
import com.verdant.app.models.SimulationScenario;
import com.verdant.app.models.TelemetryPayload;
import com.verdant.app.simulator.Esp32IoTSimulator;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Verifies realistic behavior across all 9 required IoT simulation scenarios.
 */
public class Esp32IoTSimulatorTest {

    @Test
    public void normalOperation_producesValidNormalTelemetry() {
        Esp32IoTSimulator sim = new Esp32IoTSimulator();
        AppSettings settings = AppSettings.createDefaults();
        sim.start(5000L, 1.0);
        sim.applyScenario(SimulationScenario.NORMAL_OPERATION);

        TelemetryPayload p = sim.generateNextPacket(settings, false);
        assertNotNull(p);
        assertTrue(p.isSimulated());
        assertTrue(p.hasAllCoreSensorsValid());
        assertEquals(ElectricalStatus.AVAILABLE, p.getElectricalSupply());
        assertEquals(PumpStatus.RUNNING, p.getPumpStatus());
        assertEquals(CirculationStatus.NORMAL, p.getCirculationStatus());
        assertEquals(BackupStatus.INACTIVE, p.getBackupStatus());
    }

    @Test
    public void powerInterruptionAndBackupActivation_preserveIndependentSignals() {
        Esp32IoTSimulator sim = new Esp32IoTSimulator();
        AppSettings settings = AppSettings.createDefaults();
        sim.start(5000L, 1.0);

        sim.setBackupAvailableOnOutage(false);
        sim.applyScenario(SimulationScenario.POWER_INTERRUPTION);
        TelemetryPayload outage = sim.generateNextPacket(settings, false);
        assertNotNull(outage);
        assertEquals(ElectricalStatus.INTERRUPTED, outage.getElectricalSupply());
        assertEquals(PumpStatus.STOPPED, outage.getPumpStatus());
        assertEquals(BackupStatus.UNAVAILABLE, outage.getBackupStatus());

        sim.setPumpKeepAliveOnBackup(true);
        sim.applyScenario(SimulationScenario.BACKUP_ACTIVATION);
        TelemetryPayload backup = sim.generateNextPacket(settings, false);
        assertNotNull(backup);
        assertEquals(ElectricalStatus.INTERRUPTED, backup.getElectricalSupply());
        assertEquals(BackupStatus.ACTIVE, backup.getBackupStatus());
        assertEquals(PumpStatus.RUNNING, backup.getPumpStatus());
        assertTrue(backup.isBackupFeedbackOnly());
    }

    @Test
    public void reducedAndNoCirculation_stayIndependentFromPumpStatus() {
        Esp32IoTSimulator sim = new Esp32IoTSimulator();
        AppSettings settings = AppSettings.createDefaults();
        sim.start(5000L, 1.0);

        sim.applyScenario(SimulationScenario.REDUCED_CIRCULATION);
        TelemetryPayload reduced = sim.generateNextPacket(settings, false);
        assertNotNull(reduced);
        assertEquals(PumpStatus.RUNNING, reduced.getPumpStatus());
        assertEquals(CirculationStatus.REDUCED, reduced.getCirculationStatus());

        sim.applyScenario(SimulationScenario.NO_CIRCULATION);
        TelemetryPayload noFlow = sim.generateNextPacket(settings, false);
        assertNotNull(noFlow);
        assertEquals(PumpStatus.RUNNING, noFlow.getPumpStatus());
        assertEquals(CirculationStatus.NO_FLOW, noFlow.getCirculationStatus());
        assertTrue(noFlow.isFlowValid());
        assertEquals(0.0, noFlow.getFlowRateLpm(), 0.001);
    }

    @Test
    public void sensorFailure_keepsMissingValuesNull_andNetworkDisconnectionStopsPackets() {
        Esp32IoTSimulator sim = new Esp32IoTSimulator();
        AppSettings settings = AppSettings.createDefaults();
        sim.start(5000L, 1.0);

        sim.applyScenario(SimulationScenario.SENSOR_FAILURE);
        TelemetryPayload fault = sim.generateNextPacket(settings, false);
        assertNotNull(fault);
        assertFalse(fault.isPhValid());
        assertNull(fault.getPh());
        assertFalse(fault.isFlowValid());
        assertNull(fault.getFlowRateLpm());
        assertEquals(CirculationStatus.UNKNOWN, fault.getCirculationStatus());

        sim.applyScenario(SimulationScenario.NETWORK_DISCONNECTION);
        TelemetryPayload disconnected = sim.generateNextPacket(settings, true);
        assertNull(disconnected);

        sim.applyScenario(SimulationScenario.RECOVERY);
        TelemetryPayload recovered = sim.generateNextPacket(settings, true);
        assertNotNull(recovered);
        assertTrue(recovered.hasAllCoreSensorsValid());
        assertEquals(CirculationStatus.NORMAL, recovered.getCirculationStatus());
    }
}
