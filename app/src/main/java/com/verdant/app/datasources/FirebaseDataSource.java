package com.verdant.app.datasources;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.FirebaseApp;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.verdant.app.models.AppSettings;
import com.verdant.app.models.BackupStatus;
import com.verdant.app.models.CirculationStatus;
import com.verdant.app.models.DataSourceMode;
import com.verdant.app.models.DeviceConnectionStatus;
import com.verdant.app.models.ElectricalStatus;
import com.verdant.app.models.PumpStatus;
import com.verdant.app.models.SystemEvent;
import com.verdant.app.models.TelemetryPayload;
import com.verdant.app.models.VerdantNotification;
import com.verdant.app.utils.TelemetryEvaluator;

import java.util.HashMap;
import java.util.Map;

/**
 * Firebase Realtime Database data source implementing the same TelemetryDataSource contract
 * as the simulator. Safely checks Firebase initialization and degrades gracefully when
 * google-services.json or cloud credentials are absent.
 */
public class FirebaseDataSource implements TelemetryDataSource {

    private static final String TAG = "FirebaseDataSource";

    private final Context appContext;
    private DatabaseReference rootRef;
    private DatabaseReference statusRef;
    private ValueEventListener statusListener;
    private TelemetryListener telemetryListener;
    private AppSettings activeSettings;

    public FirebaseDataSource(Context context) {
        this.appContext = context.getApplicationContext();
    }

    @Override
    public DataSourceMode getMode() {
        return DataSourceMode.FIREBASE;
    }

    @Override
    public boolean isAvailable() {
        try {
            return !FirebaseApp.getApps(appContext).isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public String getUnavailableReason() {
        if (isAvailable()) {
            return null;
        }
        return "Firebase configuration (app/google-services.json) is not present. "
                + "Continuing safely in local simulation mode until Firebase credentials are added.";
    }

    @Override
    public synchronized void start(AppSettings settings, TelemetryListener listener) {
        this.activeSettings = settings != null ? settings.copy() : AppSettings.createDefaults();
        this.telemetryListener = listener;
        stop();

        if (!isAvailable()) {
            if (listener != null) {
                listener.onConnectionStateChanged(DeviceConnectionStatus.OFFLINE, getUnavailableReason());
            }
            return;
        }

        try {
            FirebaseDatabase db;
            String customUrl = this.activeSettings.getFirebaseDatabaseUrl();
            if (!customUrl.isEmpty()) {
                db = FirebaseDatabase.getInstance(customUrl);
            } else {
                db = FirebaseDatabase.getInstance();
            }
            rootRef = db.getReference();
            String deviceId = this.activeSettings.getDeviceId();
            statusRef = rootRef.child("currentStatus").child(deviceId);

            statusListener = new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (!snapshot.exists()) {
                        return;
                    }
                    TelemetryPayload payload = parseCurrentStatusSnapshot(snapshot, deviceId);
                    if (payload != null && telemetryListener != null) {
                        telemetryListener.onTelemetryReceived(payload);
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    Log.w(TAG, "Firebase status listener cancelled: " + error.getMessage());
                    if (telemetryListener != null) {
                        telemetryListener.onConnectionStateChanged(
                                DeviceConnectionStatus.OFFLINE,
                                "Firebase listener error: " + error.getMessage());
                    }
                }
            };
            statusRef.addValueEventListener(statusListener);
        } catch (Throwable t) {
            Log.w(TAG, "Failed to attach Firebase Realtime Database listener", t);
            if (listener != null) {
                listener.onConnectionStateChanged(
                        DeviceConnectionStatus.OFFLINE,
                        "Firebase initialization failed: " + t.getMessage());
            }
        }
    }

    @Override
    public synchronized void stop() {
        if (statusRef != null && statusListener != null) {
            try {
                statusRef.removeEventListener(statusListener);
            } catch (Throwable ignored) {
            }
        }
        statusListener = null;
        statusRef = null;
    }

    @Override
    public void refreshNow(AppSettings settings) {
        if (!isAvailable() || statusRef == null) {
            return;
        }
        statusRef.get().addOnSuccessListener(snapshot -> {
            if (snapshot.exists() && telemetryListener != null) {
                String deviceId = settings != null ? settings.getDeviceId() : "verdant_device_001";
                TelemetryPayload payload = parseCurrentStatusSnapshot(snapshot, deviceId);
                if (payload != null) {
                    telemetryListener.onTelemetryReceived(payload);
                }
            }
        });
    }

    @Override
    public void updateSettings(AppSettings settings) {
        this.activeSettings = settings != null ? settings.copy() : null;
        if (!isAvailable() || rootRef == null || settings == null) {
            return;
        }
        try {
            Map<String, Object> map = new HashMap<>();
            map.put("samplingIntervalMs", settings.getSamplingIntervalMs());
            map.put("staleThresholdMs", settings.getStaleThresholdMs());
            map.put("normalMinFlowRateLpm", settings.getNormalMinFlowRateLpm());
            map.put("configurationVersion", settings.getConfigurationVersion());
            map.put("notificationsEnabled", settings.isNotificationsEnabled());
            rootRef.child("settings").child(settings.getDeviceId()).updateChildren(map);
        } catch (Throwable t) {
            Log.w(TAG, "Failed to sync settings to Firebase", t);
        }
    }

    public void pushTelemetryIfAvailable(TelemetryPayload p) {
        if (!isAvailable() || rootRef == null || p == null) {
            return;
        }
        try {
            String deviceId = p.getDeviceId();
            Map<String, Object> env = new HashMap<>();
            env.put("ph", p.isPhValid() ? p.getPh() : null);
            env.put("phValid", p.isPhValid());
            env.put("waterTemperature", p.isWaterTemperatureValid() ? p.getWaterTemperature() : null);
            env.put("waterTemperatureValid", p.isWaterTemperatureValid());
            env.put("waterLevel", p.isWaterLevelValid() ? p.getWaterLevel() : null);
            env.put("waterLevelValid", p.isWaterLevelValid());
            env.put("airTemperature", p.isAirTemperatureValid() ? p.getAirTemperature() : null);
            env.put("airTemperatureValid", p.isAirTemperatureValid());
            env.put("humidity", p.isHumidityValid() ? p.getHumidity() : null);
            env.put("humidityValid", p.isHumidityValid());

            Map<String, Object> electrical = new HashMap<>();
            electrical.put("powerAvailable", p.getElectricalSupply() == ElectricalStatus.AVAILABLE);
            electrical.put("status", p.getElectricalSupply().name().toLowerCase());
            electrical.put("backupActive", p.getBackupStatus() == BackupStatus.ACTIVE);
            electrical.put("backupStatus", p.getBackupStatus().name().toLowerCase());
            electrical.put("backupFeedbackOnly", true);

            Map<String, Object> pump = new HashMap<>();
            pump.put("pumpRunning", p.getPumpStatus() == PumpStatus.RUNNING);
            pump.put("status", p.getPumpStatus().name().toLowerCase());

            Map<String, Object> circulation = new HashMap<>();
            circulation.put("flowRate", p.isFlowValid() ? p.getFlowRateLpm() : null);
            circulation.put("flowValid", p.isFlowValid());
            circulation.put("circulationStatus", p.getCirculationStatus().name().toLowerCase());

            Map<String, Object> device = new HashMap<>();
            device.put("connectionStatus", p.getConnectionStatus().name().toLowerCase());
            device.put("observationTimestamp", p.getObservationTimestamp());
            device.put("lastUpdated", p.getReceiptTimestamp());
            device.put("sequenceNumber", p.getSequenceNumber());
            device.put("bootSessionId", p.getBootSessionId());
            device.put("dataSource", p.getDataSource());

            Map<String, Object> currentNode = new HashMap<>();
            currentNode.put("environment", env);
            currentNode.put("electrical", electrical);
            currentNode.put("pump", pump);
            currentNode.put("circulation", circulation);
            currentNode.put("device", device);

            rootRef.child("currentStatus").child(deviceId).setValue(currentNode);
            rootRef.child("monitoringHistory").child(deviceId).child(p.getRecordId()).setValue(currentNode);
        } catch (Throwable t) {
            Log.w(TAG, "Failed to push telemetry to Firebase", t);
        }
    }

    public void pushEventIfAvailable(String deviceId, SystemEvent event) {
        if (!isAvailable() || rootRef == null || event == null) {
            return;
        }
        try {
            rootRef.child("systemEvents").child(deviceId).child(event.getEventId()).setValue(event);
        } catch (Throwable t) {
            Log.w(TAG, "Failed to push event to Firebase", t);
        }
    }

    public void pushNotificationIfAvailable(String deviceId, VerdantNotification notification) {
        if (!isAvailable() || rootRef == null || notification == null) {
            return;
        }
        try {
            rootRef.child("notifications").child(deviceId)
                    .child(notification.getNotificationId()).setValue(notification);
        } catch (Throwable t) {
            Log.w(TAG, "Failed to push notification to Firebase", t);
        }
    }

    private TelemetryPayload parseCurrentStatusSnapshot(DataSnapshot snapshot, String deviceId) {
        try {
            TelemetryPayload p = new TelemetryPayload();
            p.setDeviceId(deviceId);
            p.setReceiptTimestamp(System.currentTimeMillis());

            DataSnapshot env = snapshot.child("environment");
            Double ph = getDouble(env.child("ph"));
            Boolean phValid = getBool(env.child("phValid"));
            p.setPh(ph);
            p.setPhValid(phValid != null ? phValid : (ph != null));

            Double wt = getDouble(env.child("waterTemperature"));
            Boolean wtValid = getBool(env.child("waterTemperatureValid"));
            p.setWaterTemperature(wt);
            p.setWaterTemperatureValid(wtValid != null ? wtValid : (wt != null));

            Double wl = getDouble(env.child("waterLevel"));
            Boolean wlValid = getBool(env.child("waterLevelValid"));
            p.setWaterLevel(wl);
            p.setWaterLevelValid(wlValid != null ? wlValid : (wl != null));

            Double at = getDouble(env.child("airTemperature"));
            Boolean atValid = getBool(env.child("airTemperatureValid"));
            p.setAirTemperature(at);
            p.setAirTemperatureValid(atValid != null ? atValid : (at != null));

            Double hum = getDouble(env.child("humidity"));
            Boolean humValid = getBool(env.child("humidityValid"));
            p.setHumidity(hum);
            p.setHumidityValid(humValid != null ? humValid : (hum != null));

            DataSnapshot elec = snapshot.child("electrical");
            String elecStatus = elec.child("status").getValue(String.class);
            Boolean powerAvail = getBool(elec.child("powerAvailable"));
            if (elecStatus != null) {
                if ("available".equalsIgnoreCase(elecStatus)) {
                    p.setElectricalSupply(ElectricalStatus.AVAILABLE);
                } else if ("interrupted".equalsIgnoreCase(elecStatus)) {
                    p.setElectricalSupply(ElectricalStatus.INTERRUPTED);
                } else {
                    p.setElectricalSupply(ElectricalStatus.UNKNOWN);
                }
            } else if (powerAvail != null) {
                p.setElectricalSupply(powerAvail ? ElectricalStatus.AVAILABLE : ElectricalStatus.INTERRUPTED);
            }

            String backupStr = elec.child("backupStatus").getValue(String.class);
            Boolean backupActive = getBool(elec.child("backupActive"));
            if (backupStr != null) {
                if ("active".equalsIgnoreCase(backupStr)) {
                    p.setBackupStatus(BackupStatus.ACTIVE);
                } else if ("inactive".equalsIgnoreCase(backupStr)) {
                    p.setBackupStatus(BackupStatus.INACTIVE);
                } else {
                    p.setBackupStatus(BackupStatus.UNAVAILABLE);
                }
            } else if (backupActive != null) {
                p.setBackupStatus(backupActive ? BackupStatus.ACTIVE : BackupStatus.INACTIVE);
            }
            p.setBackupFeedbackOnly(true);

            DataSnapshot pump = snapshot.child("pump");
            String pumpStr = pump.child("status").getValue(String.class);
            Boolean pumpRunning = getBool(pump.child("pumpRunning"));
            if (pumpStr != null) {
                if ("running".equalsIgnoreCase(pumpStr)) {
                    p.setPumpStatus(PumpStatus.RUNNING);
                } else if ("stopped".equalsIgnoreCase(pumpStr)) {
                    p.setPumpStatus(PumpStatus.STOPPED);
                } else {
                    p.setPumpStatus(PumpStatus.UNKNOWN);
                }
            } else if (pumpRunning != null) {
                p.setPumpStatus(pumpRunning ? PumpStatus.RUNNING : PumpStatus.STOPPED);
            }

            DataSnapshot circ = snapshot.child("circulation");
            Double flow = getDouble(circ.child("flowRate"));
            Boolean flowValid = getBool(circ.child("flowValid"));
            boolean validFlowFlag = flowValid != null ? flowValid : false;
            p.setFlowRateLpm(validFlowFlag ? flow : null);
            p.setFlowValid(validFlowFlag && flow != null);
            p.setCirculationStatus(TelemetryEvaluator.classifyCirculation(
                    p.getFlowRateLpm(), p.isFlowValid(), activeSettings));

            DataSnapshot device = snapshot.child("device");
            Long obsTs = getLong(device.child("observationTimestamp"));
            Long lastUpd = getLong(device.child("lastUpdated"));
            p.setObservationTimestamp(obsTs != null ? obsTs : (lastUpd != null ? lastUpd : p.getReceiptTimestamp()));
            Long seq = getLong(device.child("sequenceNumber"));
            p.setSequenceNumber(seq != null ? seq : 0L);
            p.setBootSessionId(device.child("bootSessionId").getValue(String.class));
            String ds = device.child("dataSource").getValue(String.class);
            p.setDataSource(ds != null ? ds : "esp32_firebase");
            p.setSimulated("simulation".equalsIgnoreCase(p.getDataSource()));

            String conn = device.child("connectionStatus").getValue(String.class);
            if ("online".equalsIgnoreCase(conn)) {
                p.setConnectionStatus(DeviceConnectionStatus.ONLINE);
            } else if ("stale".equalsIgnoreCase(conn)) {
                p.setConnectionStatus(DeviceConnectionStatus.STALE);
            } else {
                p.setConnectionStatus(DeviceConnectionStatus.OFFLINE);
            }
            return p;
        } catch (Exception e) {
            Log.e(TAG, "Error parsing Firebase telemetry node", e);
            return null;
        }
    }

    private Double getDouble(DataSnapshot snap) {
        Object val = snap.getValue();
        if (val instanceof Number) {
            return ((Number) val).doubleValue();
        }
        return null;
    }

    private Long getLong(DataSnapshot snap) {
        Object val = snap.getValue();
        if (val instanceof Number) {
            return ((Number) val).longValue();
        }
        return null;
    }

    private Boolean getBool(DataSnapshot snap) {
        Object val = snap.getValue();
        if (val instanceof Boolean) {
            return (Boolean) val;
        }
        return null;
    }
}
