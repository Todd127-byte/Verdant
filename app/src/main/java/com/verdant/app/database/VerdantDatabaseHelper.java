package com.verdant.app.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.verdant.app.models.AlertSeverity;
import com.verdant.app.models.BackupStatus;
import com.verdant.app.models.CirculationStatus;
import com.verdant.app.models.DeviceConnectionStatus;
import com.verdant.app.models.ElectricalStatus;
import com.verdant.app.models.EventCategory;
import com.verdant.app.models.EventStatus;
import com.verdant.app.models.EventTimelineEntry;
import com.verdant.app.models.PumpStatus;
import com.verdant.app.models.SimulationScenario;
import com.verdant.app.models.SystemEvent;
import com.verdant.app.models.TelemetryPayload;
import com.verdant.app.models.VerdantNotification;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

/**
 * Local SQLite store persisting historical telemetry readings, operational system events,
 * notifications, and the last known device state across application restarts.
 */
public class VerdantDatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "verdant_monitoring.db";
    private static final int DATABASE_VERSION = 1;
    private static final int MAX_HISTORY_ROWS = 1000;

    private static final String TABLE_HISTORY = "sensor_history";
    private static final String TABLE_EVENTS = "system_events";
    private static final String TABLE_NOTIFICATIONS = "notifications";
    private static final String TABLE_LATEST = "latest_telemetry";

    private final Gson gson = new Gson();

    public VerdantDatabaseHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_HISTORY + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "record_id TEXT UNIQUE NOT NULL,"
                + "device_id TEXT NOT NULL,"
                + "boot_session_id TEXT,"
                + "sequence_number INTEGER NOT NULL,"
                + "observation_timestamp INTEGER NOT NULL,"
                + "receipt_timestamp INTEGER NOT NULL,"
                + "data_source TEXT NOT NULL,"
                + "simulated INTEGER NOT NULL,"
                + "connection_status TEXT NOT NULL,"
                + "ph REAL,"
                + "ph_valid INTEGER NOT NULL,"
                + "water_temp REAL,"
                + "water_temp_valid INTEGER NOT NULL,"
                + "water_level REAL,"
                + "water_level_valid INTEGER NOT NULL,"
                + "air_temp REAL,"
                + "air_temp_valid INTEGER NOT NULL,"
                + "humidity REAL,"
                + "humidity_valid INTEGER NOT NULL,"
                + "flow_rate REAL,"
                + "flow_valid INTEGER NOT NULL,"
                + "electrical_supply TEXT NOT NULL,"
                + "pump_status TEXT NOT NULL,"
                + "circulation_status TEXT NOT NULL,"
                + "backup_status TEXT NOT NULL,"
                + "backup_feedback_only INTEGER NOT NULL,"
                + "active_scenario TEXT"
                + ")");
        db.execSQL("CREATE INDEX idx_history_obs ON " + TABLE_HISTORY + " (observation_timestamp DESC)");

        db.execSQL("CREATE TABLE " + TABLE_EVENTS + " ("
                + "event_id TEXT PRIMARY KEY,"
                + "condition_key TEXT NOT NULL,"
                + "title TEXT NOT NULL,"
                + "summary TEXT NOT NULL,"
                + "category TEXT NOT NULL,"
                + "severity TEXT NOT NULL,"
                + "status TEXT NOT NULL,"
                + "start_time INTEGER NOT NULL,"
                + "detection_time INTEGER NOT NULL,"
                + "recovery_time INTEGER NOT NULL,"
                + "last_updated_time INTEGER NOT NULL,"
                + "snapshot_json TEXT,"
                + "timeline_json TEXT"
                + ")");
        db.execSQL("CREATE INDEX idx_events_status ON " + TABLE_EVENTS + " (status, detection_time DESC)");

        db.execSQL("CREATE TABLE " + TABLE_NOTIFICATIONS + " ("
                + "notification_id TEXT PRIMARY KEY,"
                + "condition_key TEXT,"
                + "title TEXT NOT NULL,"
                + "description TEXT NOT NULL,"
                + "category TEXT NOT NULL,"
                + "severity TEXT NOT NULL,"
                + "timestamp INTEGER NOT NULL,"
                + "is_read INTEGER NOT NULL,"
                + "related_event_id TEXT"
                + ")");
        db.execSQL("CREATE INDEX idx_notif_time ON " + TABLE_NOTIFICATIONS + " (timestamp DESC)");

        db.execSQL("CREATE TABLE " + TABLE_LATEST + " ("
                + "id INTEGER PRIMARY KEY,"
                + "payload_json TEXT NOT NULL"
                + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_HISTORY);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_EVENTS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_NOTIFICATIONS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_LATEST);
        onCreate(db);
    }

    public synchronized void saveLatestTelemetry(TelemetryPayload payload) {
        if (payload == null) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("id", 1);
        cv.put("payload_json", gson.toJson(payload));
        db.insertWithOnConflict(TABLE_LATEST, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized TelemetryPayload getLatestTelemetry() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(TABLE_LATEST, new String[]{"payload_json"}, "id=1",
                null, null, null, null);
        try {
            if (cursor.moveToFirst()) {
                String json = cursor.getString(0);
                return gson.fromJson(json, TelemetryPayload.class);
            }
            return null;
        } finally {
            cursor.close();
        }
    }

    public synchronized void insertTelemetryHistory(TelemetryPayload p) {
        if (p == null) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("record_id", p.getRecordId());
        cv.put("device_id", p.getDeviceId());
        cv.put("boot_session_id", p.getBootSessionId());
        cv.put("sequence_number", p.getSequenceNumber());
        cv.put("observation_timestamp", p.getObservationTimestamp());
        cv.put("receipt_timestamp", p.getReceiptTimestamp());
        cv.put("data_source", p.getDataSource() != null ? p.getDataSource() : "simulation");
        cv.put("simulated", p.isSimulated() ? 1 : 0);
        cv.put("connection_status", p.getConnectionStatus().name());

        putNullableDouble(cv, "ph", p.isPhValid() ? p.getPh() : null);
        cv.put("ph_valid", p.isPhValid() ? 1 : 0);

        putNullableDouble(cv, "water_temp", p.isWaterTemperatureValid() ? p.getWaterTemperature() : null);
        cv.put("water_temp_valid", p.isWaterTemperatureValid() ? 1 : 0);

        putNullableDouble(cv, "water_level", p.isWaterLevelValid() ? p.getWaterLevel() : null);
        cv.put("water_level_valid", p.isWaterLevelValid() ? 1 : 0);

        putNullableDouble(cv, "air_temp", p.isAirTemperatureValid() ? p.getAirTemperature() : null);
        cv.put("air_temp_valid", p.isAirTemperatureValid() ? 1 : 0);

        putNullableDouble(cv, "humidity", p.isHumidityValid() ? p.getHumidity() : null);
        cv.put("humidity_valid", p.isHumidityValid() ? 1 : 0);

        putNullableDouble(cv, "flow_rate", p.isFlowValid() ? p.getFlowRateLpm() : null);
        cv.put("flow_valid", p.isFlowValid() ? 1 : 0);

        cv.put("electrical_supply", p.getElectricalSupply().name());
        cv.put("pump_status", p.getPumpStatus().name());
        cv.put("circulation_status", p.getCirculationStatus().name());
        cv.put("backup_status", p.getBackupStatus().name());
        cv.put("backup_feedback_only", p.isBackupFeedbackOnly() ? 1 : 0);
        cv.put("active_scenario", p.getActiveScenario() != null ? p.getActiveScenario().name() : null);

        db.insertWithOnConflict(TABLE_HISTORY, null, cv, SQLiteDatabase.CONFLICT_IGNORE);

        // Trim old history records beyond MAX_HISTORY_ROWS.
        db.execSQL("DELETE FROM " + TABLE_HISTORY + " WHERE id NOT IN ("
                + "SELECT id FROM " + TABLE_HISTORY + " ORDER BY observation_timestamp DESC LIMIT "
                + MAX_HISTORY_ROWS + ")");
    }

    public synchronized List<TelemetryPayload> getTelemetryHistory(int limit, long startTimeMs, long endTimeMs) {
        List<TelemetryPayload> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        StringBuilder where = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();
        if (startTimeMs > 0L) {
            where.append(" AND observation_timestamp >= ?");
            args.add(String.valueOf(startTimeMs));
        }
        if (endTimeMs > 0L) {
            where.append(" AND observation_timestamp <= ?");
            args.add(String.valueOf(endTimeMs));
        }
        Cursor c = db.query(
                TABLE_HISTORY,
                null,
                where.toString(),
                args.toArray(new String[0]),
                null,
                null,
                "observation_timestamp DESC",
                limit > 0 ? String.valueOf(limit) : null
        );
        try {
            while (c.moveToNext()) {
                list.add(readHistoryRow(c));
            }
        } finally {
            c.close();
        }
        return list;
    }

    public synchronized void upsertEvent(SystemEvent event) {
        if (event == null) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("event_id", event.getEventId());
        cv.put("condition_key", event.getConditionKey());
        cv.put("title", event.getTitle());
        cv.put("summary", event.getSummary());
        cv.put("category", event.getCategory().name());
        cv.put("severity", event.getSeverity().name());
        cv.put("status", event.getStatus().name());
        cv.put("start_time", event.getStartTime());
        cv.put("detection_time", event.getDetectionTime());
        cv.put("recovery_time", event.getRecoveryTime());
        cv.put("last_updated_time", event.getLastUpdatedTime());
        cv.put("snapshot_json", event.getSupportingSnapshot() != null
                ? gson.toJson(event.getSupportingSnapshot()) : null);
        cv.put("timeline_json", gson.toJson(event.getTimeline()));
        db.insertWithOnConflict(TABLE_EVENTS, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized List<SystemEvent> getActiveEvents() {
        return queryEvents(null, null, EventStatus.ACTIVE, 0L, 0L);
    }

    public synchronized List<SystemEvent> queryEvents(
            EventCategory category,
            AlertSeverity severity,
            EventStatus status,
            long startTimeMs,
            long endTimeMs) {
        List<SystemEvent> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        StringBuilder where = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();
        if (category != null) {
            where.append(" AND category = ?");
            args.add(category.name());
        }
        if (severity != null) {
            where.append(" AND severity = ?");
            args.add(severity.name());
        }
        if (status != null) {
            where.append(" AND status = ?");
            args.add(status.name());
        }
        if (startTimeMs > 0L) {
            where.append(" AND detection_time >= ?");
            args.add(String.valueOf(startTimeMs));
        }
        if (endTimeMs > 0L) {
            where.append(" AND detection_time <= ?");
            args.add(String.valueOf(endTimeMs));
        }
        Cursor c = db.query(TABLE_EVENTS, null, where.toString(),
                args.toArray(new String[0]), null, null, "detection_time DESC");
        try {
            while (c.moveToNext()) {
                list.add(readEventRow(c));
            }
        } finally {
            c.close();
        }
        return list;
    }

    public synchronized SystemEvent getEventById(String eventId) {
        if (eventId == null) {
            return null;
        }
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(TABLE_EVENTS, null, "event_id = ?", new String[]{eventId},
                null, null, null);
        try {
            if (c.moveToFirst()) {
                return readEventRow(c);
            }
            return null;
        } finally {
            c.close();
        }
    }

    public synchronized void insertNotification(VerdantNotification n) {
        if (n == null) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("notification_id", n.getNotificationId());
        cv.put("condition_key", n.getConditionKey());
        cv.put("title", n.getTitle());
        cv.put("description", n.getDescription());
        cv.put("category", n.getCategory().name());
        cv.put("severity", n.getSeverity().name());
        cv.put("timestamp", n.getTimestamp());
        cv.put("is_read", n.isRead() ? 1 : 0);
        cv.put("related_event_id", n.getRelatedEventId());
        db.insertWithOnConflict(TABLE_NOTIFICATIONS, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized List<VerdantNotification> getAllNotifications() {
        return queryNotifications(null, null);
    }

    public synchronized List<VerdantNotification> getNotificationsForEvent(String eventId) {
        if (eventId == null) {
            return new ArrayList<>();
        }
        List<VerdantNotification> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(TABLE_NOTIFICATIONS, null, "related_event_id = ?",
                new String[]{eventId}, null, null, "timestamp DESC");
        try {
            while (c.moveToNext()) {
                list.add(readNotificationRow(c));
            }
        } finally {
            c.close();
        }
        return list;
    }

    public synchronized List<VerdantNotification> queryNotifications(AlertSeverity severity, Boolean unreadOnly) {
        List<VerdantNotification> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        StringBuilder where = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();
        if (severity != null) {
            where.append(" AND severity = ?");
            args.add(severity.name());
        }
        if (unreadOnly != null && unreadOnly) {
            where.append(" AND is_read = 0");
        }
        Cursor c = db.query(TABLE_NOTIFICATIONS, null, where.toString(),
                args.toArray(new String[0]), null, null, "timestamp DESC");
        try {
            while (c.moveToNext()) {
                list.add(readNotificationRow(c));
            }
        } finally {
            c.close();
        }
        return list;
    }

    public synchronized void markNotificationRead(String notificationId) {
        if (notificationId == null) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("is_read", 1);
        db.update(TABLE_NOTIFICATIONS, cv, "notification_id = ?", new String[]{notificationId});
    }

    public synchronized void markAllNotificationsRead() {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("is_read", 1);
        db.update(TABLE_NOTIFICATIONS, cv, "is_read = 0", null);
    }

    public synchronized int getUnreadNotificationCount() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_NOTIFICATIONS + " WHERE is_read = 0", null);
        try {
            if (c.moveToFirst()) {
                return c.getInt(0);
            }
            return 0;
        } finally {
            c.close();
        }
    }

    public synchronized void clearMonitoringData() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_HISTORY, null, null);
        db.delete(TABLE_EVENTS, null, null);
        db.delete(TABLE_NOTIFICATIONS, null, null);
        db.delete(TABLE_LATEST, null, null);
    }

    private void putNullableDouble(ContentValues cv, String col, Double value) {
        if (value == null || Double.isNaN(value)) {
            cv.putNull(col);
        } else {
            cv.put(col, value);
        }
    }

    private Double readNullableDouble(Cursor c, String col) {
        int idx = c.getColumnIndexOrThrow(col);
        return c.isNull(idx) ? null : c.getDouble(idx);
    }

    private TelemetryPayload readHistoryRow(Cursor c) {
        TelemetryPayload p = new TelemetryPayload();
        p.setRecordId(c.getString(c.getColumnIndexOrThrow("record_id")));
        p.setDeviceId(c.getString(c.getColumnIndexOrThrow("device_id")));
        p.setBootSessionId(c.getString(c.getColumnIndexOrThrow("boot_session_id")));
        p.setSequenceNumber(c.getLong(c.getColumnIndexOrThrow("sequence_number")));
        p.setObservationTimestamp(c.getLong(c.getColumnIndexOrThrow("observation_timestamp")));
        p.setReceiptTimestamp(c.getLong(c.getColumnIndexOrThrow("receipt_timestamp")));
        p.setDataSource(c.getString(c.getColumnIndexOrThrow("data_source")));
        p.setSimulated(c.getInt(c.getColumnIndexOrThrow("simulated")) == 1);
        p.setConnectionStatus(DeviceConnectionStatus.valueOf(
                c.getString(c.getColumnIndexOrThrow("connection_status"))));

        p.setPh(readNullableDouble(c, "ph"));
        p.setPhValid(c.getInt(c.getColumnIndexOrThrow("ph_valid")) == 1);

        p.setWaterTemperature(readNullableDouble(c, "water_temp"));
        p.setWaterTemperatureValid(c.getInt(c.getColumnIndexOrThrow("water_temp_valid")) == 1);

        p.setWaterLevel(readNullableDouble(c, "water_level"));
        p.setWaterLevelValid(c.getInt(c.getColumnIndexOrThrow("water_level_valid")) == 1);

        p.setAirTemperature(readNullableDouble(c, "air_temp"));
        p.setAirTemperatureValid(c.getInt(c.getColumnIndexOrThrow("air_temp_valid")) == 1);

        p.setHumidity(readNullableDouble(c, "humidity"));
        p.setHumidityValid(c.getInt(c.getColumnIndexOrThrow("humidity_valid")) == 1);

        p.setFlowRateLpm(readNullableDouble(c, "flow_rate"));
        p.setFlowValid(c.getInt(c.getColumnIndexOrThrow("flow_valid")) == 1);

        p.setElectricalSupply(ElectricalStatus.valueOf(
                c.getString(c.getColumnIndexOrThrow("electrical_supply"))));
        p.setPumpStatus(PumpStatus.valueOf(
                c.getString(c.getColumnIndexOrThrow("pump_status"))));
        p.setCirculationStatus(CirculationStatus.valueOf(
                c.getString(c.getColumnIndexOrThrow("circulation_status"))));
        p.setBackupStatus(BackupStatus.valueOf(
                c.getString(c.getColumnIndexOrThrow("backup_status"))));
        p.setBackupFeedbackOnly(c.getInt(c.getColumnIndexOrThrow("backup_feedback_only")) == 1);

        String scenarioStr = c.getString(c.getColumnIndexOrThrow("active_scenario"));
        if (scenarioStr != null) {
            try {
                p.setActiveScenario(SimulationScenario.valueOf(scenarioStr));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return p;
    }

    private SystemEvent readEventRow(Cursor c) {
        SystemEvent event = new SystemEvent();
        event.setEventId(c.getString(c.getColumnIndexOrThrow("event_id")));
        event.setConditionKey(c.getString(c.getColumnIndexOrThrow("condition_key")));
        event.setTitle(c.getString(c.getColumnIndexOrThrow("title")));
        event.setSummary(c.getString(c.getColumnIndexOrThrow("summary")));
        event.setCategory(EventCategory.valueOf(c.getString(c.getColumnIndexOrThrow("category"))));
        event.setSeverity(AlertSeverity.valueOf(c.getString(c.getColumnIndexOrThrow("severity"))));
        event.setStatus(EventStatus.valueOf(c.getString(c.getColumnIndexOrThrow("status"))));
        event.setStartTime(c.getLong(c.getColumnIndexOrThrow("start_time")));
        event.setDetectionTime(c.getLong(c.getColumnIndexOrThrow("detection_time")));
        event.setRecoveryTime(c.getLong(c.getColumnIndexOrThrow("recovery_time")));
        event.setLastUpdatedTime(c.getLong(c.getColumnIndexOrThrow("last_updated_time")));

        String snapJson = c.getString(c.getColumnIndexOrThrow("snapshot_json"));
        if (snapJson != null) {
            event.setSupportingSnapshot(gson.fromJson(snapJson, TelemetryPayload.class));
        }
        String timelineJson = c.getString(c.getColumnIndexOrThrow("timeline_json"));
        if (timelineJson != null) {
            Type listType = new TypeToken<List<EventTimelineEntry>>() {
            }.getType();
            List<EventTimelineEntry> timeline = gson.fromJson(timelineJson, listType);
            event.setTimeline(timeline);
        }
        return event;
    }

    private VerdantNotification readNotificationRow(Cursor c) {
        VerdantNotification n = new VerdantNotification();
        n.setNotificationId(c.getString(c.getColumnIndexOrThrow("notification_id")));
        n.setConditionKey(c.getString(c.getColumnIndexOrThrow("condition_key")));
        n.setTitle(c.getString(c.getColumnIndexOrThrow("title")));
        n.setDescription(c.getString(c.getColumnIndexOrThrow("description")));
        n.setCategory(EventCategory.valueOf(c.getString(c.getColumnIndexOrThrow("category"))));
        n.setSeverity(AlertSeverity.valueOf(c.getString(c.getColumnIndexOrThrow("severity"))));
        n.setTimestamp(c.getLong(c.getColumnIndexOrThrow("timestamp")));
        n.setRead(c.getInt(c.getColumnIndexOrThrow("is_read")) == 1);
        n.setRelatedEventId(c.getString(c.getColumnIndexOrThrow("related_event_id")));
        return n;
    }
}
