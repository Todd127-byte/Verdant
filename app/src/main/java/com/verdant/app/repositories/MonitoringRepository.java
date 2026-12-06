package com.verdant.app.repositories;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.verdant.app.database.SettingsStore;
import com.verdant.app.database.VerdantDatabaseHelper;
import com.verdant.app.datasources.FirebaseDataSource;
import com.verdant.app.datasources.SimulatedDataSource;
import com.verdant.app.datasources.TelemetryDataSource;
import com.verdant.app.models.AlertSeverity;
import com.verdant.app.models.AppSettings;
import com.verdant.app.models.DashboardSnapshot;
import com.verdant.app.models.DataSourceMode;
import com.verdant.app.models.DeviceConnectionStatus;
import com.verdant.app.models.EventCategory;
import com.verdant.app.models.EventStatus;
import com.verdant.app.models.SimulationScenario;
import com.verdant.app.models.SimulatorState;
import com.verdant.app.models.SystemEvent;
import com.verdant.app.models.TelemetryPayload;
import com.verdant.app.models.VerdantNotification;
import com.verdant.app.notifications.VerdantNotificationManager;
import com.verdant.app.utils.TelemetryEvaluator;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Single source of truth coordinating telemetry ingestion, threshold/event evaluation,
 * SQLite persistence, Firebase sync (when configured), and native notifications.
 */
public class MonitoringRepository implements TelemetryDataSource.TelemetryListener {

    private static volatile MonitoringRepository instance;

    private final Context appContext;
    private final SettingsStore settingsStore;
    private final VerdantDatabaseHelper dbHelper;
    private final VerdantNotificationManager notificationManager;
    private final SimulatedDataSource simulatedDataSource;
    private final FirebaseDataSource firebaseDataSource;
    private final ScheduledExecutorService freshnessExecutor = Executors.newSingleThreadScheduledExecutor();

    private final MutableLiveData<DashboardSnapshot> dashboardLiveData = new MutableLiveData<>();
    private final MutableLiveData<List<VerdantNotification>> notificationsLiveData = new MutableLiveData<>();
    private final MutableLiveData<List<SystemEvent>> eventsLiveData = new MutableLiveData<>();
    private final MutableLiveData<List<TelemetryPayload>> historyLiveData = new MutableLiveData<>();
    private final MutableLiveData<AppSettings> settingsLiveData = new MutableLiveData<>();
    private final MutableLiveData<SimulatorState> simulatorStateLiveData = new MutableLiveData<>();
    private final MutableLiveData<String> statusMessageLiveData = new MutableLiveData<>();

    private TelemetryDataSource activeDataSource;
    private AppSettings currentSettings;
    private TelemetryPayload latestTelemetry;
    private TelemetryPayload previousTelemetry;
    private String sourceNotice;
    private boolean monitoringStarted = false;

    private MonitoringRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.settingsStore = new SettingsStore(appContext);
        this.dbHelper = new VerdantDatabaseHelper(appContext);
        this.notificationManager = new VerdantNotificationManager(appContext);
        this.simulatedDataSource = new SimulatedDataSource();
        this.firebaseDataSource = new FirebaseDataSource(appContext);

        loadPersistedState();
        startFreshnessWatchdog();
    }

    public static MonitoringRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (MonitoringRepository.class) {
                if (instance == null) {
                    instance = new MonitoringRepository(context);
                }
            }
        }
        return instance;
    }

    private synchronized void loadPersistedState() {
        this.currentSettings = settingsStore.load();
        this.settingsLiveData.postValue(currentSettings.copy());

        this.latestTelemetry = dbHelper.getLatestTelemetry();
        List<TelemetryPayload> recent = dbHelper.getTelemetryHistory(2, 0L, 0L);
        if (recent.size() > 1) {
            this.previousTelemetry = recent.get(1);
        }

        if (latestTelemetry == null) {
            // Initial simulated telemetry is emitted once the configured data source starts.
            simulatedDataSource.updateSettings(currentSettings);
        }

        refreshCollectionsFromDb();
        publishDashboardSnapshot();
        simulatorStateLiveData.postValue(simulatedDataSource.getSimulatorState());
    }

    public synchronized void ensureMonitoringStarted() {
        if (monitoringStarted) {
            return;
        }
        monitoringStarted = true;
        activateConfiguredDataSource();
    }

    private synchronized void activateConfiguredDataSource() {
        if (activeDataSource != null) {
            activeDataSource.stop();
        }
        if (activeDataSource != firebaseDataSource) {
            firebaseDataSource.stop();
        }
        if (currentSettings.getDataSourceMode() == DataSourceMode.FIREBASE) {
            if (firebaseDataSource.isAvailable()) {
                sourceNotice = "Connecting to Firebase Realtime Database…";
                activeDataSource = firebaseDataSource;
            } else {
                sourceNotice = firebaseDataSource.getUnavailableReason();
                statusMessageLiveData.postValue(sourceNotice);
                activeDataSource = simulatedDataSource;
            }
        } else {
            sourceNotice = "Running in IoT Simulation Mode (ESP32 Emulator)";
            activeDataSource = simulatedDataSource;
            if (firebaseDataSource.isAvailable()) {
                firebaseDataSource.preparePublisher(currentSettings);
            }
        }
        TelemetryDataSource.TelemetryListener listener = activeDataSource == firebaseDataSource
                ? createFirebaseListener()
                : this;
        activeDataSource.start(currentSettings, listener);
        if (activeDataSource instanceof SimulatedDataSource) {
            ((SimulatedDataSource) activeDataSource).refreshNow(currentSettings);
        }
        simulatorStateLiveData.postValue(simulatedDataSource.getSimulatorState());
        publishDashboardSnapshot();
    }

    private TelemetryDataSource.TelemetryListener createFirebaseListener() {
        return new TelemetryDataSource.TelemetryListener() {
            @Override
            public void onTelemetryReceived(TelemetryPayload payload) {
                synchronized (MonitoringRepository.this) {
                    if (activeDataSource == firebaseDataSource) {
                        MonitoringRepository.this.onTelemetryReceived(payload);
                    }
                }
            }

            @Override
            public void onConnectionStateChanged(DeviceConnectionStatus status, String detailMessage) {
                synchronized (MonitoringRepository.this) {
                    if (activeDataSource == firebaseDataSource) {
                        MonitoringRepository.this.onConnectionStateChanged(status, detailMessage);
                    }
                }
            }

            @Override
            public void onDataSourceAvailabilityChanged(
                    DataSourceMode mode, boolean available, String detailMessage) {
                MonitoringRepository.this.onDataSourceAvailabilityChanged(mode, available, detailMessage);
            }
        };
    }

    private void startFreshnessWatchdog() {
        freshnessExecutor.scheduleAtFixedRate(() -> {
            try {
                runFreshnessTick();
            } catch (Exception ignored) {
            }
        }, 2, 2, TimeUnit.SECONDS);
    }

    private synchronized void runFreshnessTick() {
        if (latestTelemetry == null) {
            return;
        }
        long now = System.currentTimeMillis();
        List<SystemEvent> active = dbHelper.getActiveEvents();
        TelemetryEvaluator.EvaluationOutcome outcome =
                TelemetryEvaluator.checkStaleness(latestTelemetry, currentSettings, active, now);
        persistOutcome(outcome);
        publishDashboardSnapshot();
    }

    @Override
    public synchronized void onTelemetryReceived(TelemetryPayload payload) {
        if (!TelemetryEvaluator.shouldAcceptTelemetry(payload, latestTelemetry)) {
            if (isOfflineStatusOnlyUpdate(payload, latestTelemetry)) {
                onConnectionStateChanged(
                        DeviceConnectionStatus.OFFLINE,
                        "Device reported offline in the latest telemetry status.");
            }
            return;
        }
        long now = System.currentTimeMillis();
        if (payload.getReceiptTimestamp() <= 0L) {
            payload.setReceiptTimestamp(now);
        }

        this.previousTelemetry = this.latestTelemetry;
        this.latestTelemetry = payload.copy();

        List<SystemEvent> active = dbHelper.getActiveEvents();
        TelemetryEvaluator.EvaluationOutcome outcome =
                TelemetryEvaluator.processTelemetry(this.latestTelemetry, currentSettings, active, now);

        dbHelper.saveLatestTelemetry(this.latestTelemetry);
        dbHelper.insertTelemetryHistory(this.latestTelemetry);
        persistOutcome(outcome);

        if (payload.isSimulated()
                && currentSettings.getDataSourceMode() == DataSourceMode.SIMULATION
                && firebaseDataSource.isAvailable()) {
            firebaseDataSource.publishSimulatedTelemetry(this.latestTelemetry);
        }

        refreshCollectionsFromDb();
        simulatorStateLiveData.postValue(simulatedDataSource.getSimulatorState());
        publishDashboardSnapshot();
    }

    @Override
    public synchronized void onDataSourceAvailabilityChanged(
            DataSourceMode mode, boolean available, String detailMessage) {
        if (mode != DataSourceMode.FIREBASE
                || currentSettings.getDataSourceMode() != DataSourceMode.FIREBASE) {
            return;
        }

        if (available) {
            if (activeDataSource == simulatedDataSource) {
                simulatedDataSource.stop();
                activeDataSource = firebaseDataSource;
                sourceNotice = "Firebase Realtime Database reconnected; hardware telemetry listener resumed.";
            } else {
                sourceNotice = "Firebase Realtime Database connected; waiting for device telemetry.";
            }
        } else if (activeDataSource == firebaseDataSource) {
            activeDataSource = simulatedDataSource;
            sourceNotice = (detailMessage == null ? "Firebase unavailable." : detailMessage)
                    + " Running local simulation; it will not be uploaded while Firebase mode is selected.";
            simulatedDataSource.start(currentSettings, this);
            simulatedDataSource.refreshNow(currentSettings);
        }

        if (detailMessage != null && !detailMessage.isEmpty()) {
            statusMessageLiveData.postValue(sourceNotice != null ? sourceNotice : detailMessage);
        }
        simulatorStateLiveData.postValue(simulatedDataSource.getSimulatorState());
        publishDashboardSnapshot();
    }

    private boolean isOfflineStatusOnlyUpdate(TelemetryPayload incoming, TelemetryPayload current) {
        return incoming != null
                && current != null
                && incoming.getConnectionStatus() == DeviceConnectionStatus.OFFLINE
                && current.getConnectionStatus() != DeviceConnectionStatus.OFFLINE
                && incoming.getObservationTimestamp() == current.getObservationTimestamp()
                && incoming.getSequenceNumber() == current.getSequenceNumber()
                && Objects.equals(incoming.getDeviceId(), current.getDeviceId())
                && Objects.equals(incoming.getBootSessionId(), current.getBootSessionId());
    }

    @Override
    public synchronized void onConnectionStateChanged(DeviceConnectionStatus status, String detailMessage) {
        if (latestTelemetry != null && status == DeviceConnectionStatus.OFFLINE) {
            // Preserve last known readings and original observationTimestamp so stale threshold tracks real age.
            TelemetryPayload copy = latestTelemetry.copy();
            copy.setConnectionStatus(DeviceConnectionStatus.OFFLINE);
            latestTelemetry = copy;
            dbHelper.saveLatestTelemetry(copy);

            long now = System.currentTimeMillis();
            List<SystemEvent> active = dbHelper.getActiveEvents();
            TelemetryEvaluator.EvaluationOutcome outcome =
                    TelemetryEvaluator.processTelemetry(copy, currentSettings, active, now);
            persistOutcome(outcome);
            refreshCollectionsFromDb();
        }
        if (detailMessage != null && !detailMessage.isEmpty()) {
            sourceNotice = detailMessage;
            statusMessageLiveData.postValue(detailMessage);
        }
        simulatorStateLiveData.postValue(simulatedDataSource.getSimulatorState());
        publishDashboardSnapshot();
    }

    private void persistOutcome(TelemetryEvaluator.EvaluationOutcome outcome) {
        if (outcome == null) {
            return;
        }
        boolean changed = false;
        for (SystemEvent e : outcome.createdEvents) {
            dbHelper.upsertEvent(e);
            pushEventRemote(e);
            changed = true;
        }
        for (SystemEvent e : outcome.updatedEvents) {
            dbHelper.upsertEvent(e);
            pushEventRemote(e);
            changed = true;
        }
        for (SystemEvent e : outcome.resolvedEvents) {
            dbHelper.upsertEvent(e);
            pushEventRemote(e);
            changed = true;
        }
        for (VerdantNotification n : outcome.generatedNotifications) {
            if (currentSettings.isNotificationsEnabled()) {
                dbHelper.insertNotification(n);
                notificationManager.postSystemNotification(n, currentSettings);
                if (shouldSyncToFirebase()) {
                    firebaseDataSource.pushNotificationIfAvailable(currentSettings.getDeviceId(), n);
                }
            }
            changed = true;
        }
        if (changed) {
            refreshCollectionsFromDb();
        }
    }

    private void pushEventRemote(SystemEvent e) {
        if (shouldSyncToFirebase()) {
            firebaseDataSource.pushEventIfAvailable(currentSettings.getDeviceId(), e);
        }
    }

    private boolean shouldSyncToFirebase() {
        return firebaseDataSource.isAvailable()
                && (currentSettings.getDataSourceMode() == DataSourceMode.SIMULATION
                || activeDataSource == firebaseDataSource);
    }

    private void refreshCollectionsFromDb() {
        notificationsLiveData.postValue(dbHelper.getAllNotifications());
        eventsLiveData.postValue(dbHelper.queryEvents(null, null, null, 0L, 0L));
        historyLiveData.postValue(dbHelper.getTelemetryHistory(250, 0L, 0L));
    }

    private void publishDashboardSnapshot() {
        long now = System.currentTimeMillis();
        DashboardSnapshot snapshot = new DashboardSnapshot();
        snapshot.setLatestTelemetry(latestTelemetry);
        snapshot.setSettings(currentSettings.copy());
        snapshot.setSimulatorState(simulatedDataSource.getSimulatorState());
        snapshot.setEvaluatedAtTimestamp(now);

        DeviceConnectionStatus effective = TelemetryEvaluator.evaluateConnectionStatus(
                latestTelemetry, now, currentSettings.getStaleThresholdMs());
        boolean stale = TelemetryEvaluator.isDataStale(
                latestTelemetry, now, currentSettings.getStaleThresholdMs());
        snapshot.setEffectiveConnectionStatus(effective);
        snapshot.setDataStale(stale);
        snapshot.setParameterStatuses(TelemetryEvaluator.evaluateAllParameters(latestTelemetry, currentSettings));
        snapshot.setParameterTrends(TelemetryEvaluator.computeTrends(latestTelemetry, previousTelemetry));
        snapshot.setActiveEvents(dbHelper.getActiveEvents());
        snapshot.setUnreadNotificationCount(dbHelper.getUnreadNotificationCount());
        snapshot.setSourceBannerNotice(sourceNotice);

        dashboardLiveData.postValue(snapshot);
    }

    public synchronized void saveSettings(AppSettings updated) {
        if (updated == null) {
            return;
        }
        boolean modeChanged = currentSettings.getDataSourceMode() != updated.getDataSourceMode()
                || !currentSettings.getFirebaseDatabaseUrl().equals(updated.getFirebaseDatabaseUrl());

        this.currentSettings = updated.copy();
        settingsStore.save(this.currentSettings);
        settingsLiveData.postValue(this.currentSettings.copy());

        if (activeDataSource != null) {
            activeDataSource.updateSettings(this.currentSettings);
        }
        firebaseDataSource.updateSettings(this.currentSettings);

        if (modeChanged) {
            activateConfiguredDataSource();
        } else if (latestTelemetry != null) {
            // Re-evaluate existing latest reading immediately against updated thresholds.
            long now = System.currentTimeMillis();
            List<SystemEvent> active = dbHelper.getActiveEvents();
            TelemetryEvaluator.EvaluationOutcome outcome =
                    TelemetryEvaluator.processTelemetry(latestTelemetry, currentSettings, active, now);
            persistOutcome(outcome);
            refreshCollectionsFromDb();
            publishDashboardSnapshot();
        } else {
            publishDashboardSnapshot();
        }
        simulatorStateLiveData.postValue(simulatedDataSource.getSimulatorState());
    }

    public synchronized void refreshNow() {
        if (currentSettings.getDataSourceMode() == DataSourceMode.FIREBASE
                && activeDataSource == simulatedDataSource
                && firebaseDataSource.isAvailable()) {
            activateConfiguredDataSource();
        }
        if (activeDataSource != null) {
            activeDataSource.refreshNow(currentSettings);
        }
        publishDashboardSnapshot();
    }

    public synchronized void markNotificationRead(String notificationId) {
        dbHelper.markNotificationRead(notificationId);
        refreshCollectionsFromDb();
        publishDashboardSnapshot();
    }

    public synchronized void markAllNotificationsRead() {
        dbHelper.markAllNotificationsRead();
        refreshCollectionsFromDb();
        publishDashboardSnapshot();
    }

    // Simulator Control Operations
    public synchronized void startSimulation() {
        simulatedDataSource.startSimulation();
        simulatorStateLiveData.postValue(simulatedDataSource.getSimulatorState());
        publishDashboardSnapshot();
    }

    public synchronized void pauseSimulation() {
        simulatedDataSource.pauseSimulation();
        simulatorStateLiveData.postValue(simulatedDataSource.getSimulatorState());
        publishDashboardSnapshot();
    }

    public synchronized void resumeSimulation() {
        simulatedDataSource.resumeSimulation();
        simulatorStateLiveData.postValue(simulatedDataSource.getSimulatorState());
        publishDashboardSnapshot();
    }

    public synchronized void resetSimulation() {
        dbHelper.clearMonitoringData();
        latestTelemetry = null;
        previousTelemetry = null;
        simulatedDataSource.resetSimulation();
        refreshCollectionsFromDb();
        simulatorStateLiveData.postValue(simulatedDataSource.getSimulatorState());
        publishDashboardSnapshot();
    }

    public synchronized void selectScenario(SimulationScenario scenario) {
        if (currentSettings.getDataSourceMode() != DataSourceMode.SIMULATION) {
            currentSettings.setDataSourceMode(DataSourceMode.SIMULATION);
            settingsStore.save(currentSettings);
            settingsLiveData.postValue(currentSettings.copy());
            activateConfiguredDataSource();
        }
        simulatedDataSource.selectScenario(scenario);
        simulatorStateLiveData.postValue(simulatedDataSource.getSimulatorState());
        publishDashboardSnapshot();
    }

    public synchronized void updateSimulationTiming(long intervalMs, double speedMultiplier) {
        currentSettings.setSamplingIntervalMs(intervalMs);
        currentSettings.setSimulationSpeed(speedMultiplier);
        settingsStore.save(currentSettings);
        settingsLiveData.postValue(currentSettings.copy());
        simulatedDataSource.updateSettings(currentSettings);
        simulatorStateLiveData.postValue(simulatedDataSource.getSimulatorState());
        publishDashboardSnapshot();
    }

    public synchronized void setPumpKeepAliveOnBackup(boolean keepAlive) {
        simulatedDataSource.setPumpKeepAliveOnBackup(keepAlive);
        simulatorStateLiveData.postValue(simulatedDataSource.getSimulatorState());
    }

    public synchronized void setBackupAvailableOnOutage(boolean available) {
        simulatedDataSource.setBackupAvailableOnOutage(available);
        simulatorStateLiveData.postValue(simulatedDataSource.getSimulatorState());
    }

    public synchronized void triggerWaterTempSpike() {
        simulatedDataSource.triggerWaterTempSpike();
    }

    public synchronized void triggerPhOutOfRange() {
        simulatedDataSource.triggerPhOutOfRange();
    }

    public synchronized void triggerLowWaterLevel() {
        simulatedDataSource.triggerLowWaterLevel();
    }

    public synchronized void toggleFlowSensorFault() {
        simulatedDataSource.toggleFlowSensorFault();
    }

    public synchronized void clearManualTriggers() {
        simulatedDataSource.clearManualTriggers();
    }

    // Filtered queries for History & Event Details
    public List<SystemEvent> queryEvents(
            EventCategory category, AlertSeverity severity, EventStatus status, long startMs, long endMs) {
        return dbHelper.queryEvents(category, severity, status, startMs, endMs);
    }

    public List<TelemetryPayload> queryHistory(int limit, long startMs, long endMs) {
        return dbHelper.getTelemetryHistory(limit, startMs, endMs);
    }

    public SystemEvent getEventById(String eventId) {
        return dbHelper.getEventById(eventId);
    }

    public List<VerdantNotification> getNotificationsForEvent(String eventId) {
        return dbHelper.getNotificationsForEvent(eventId);
    }

    public boolean isFirebaseConfigured() {
        return firebaseDataSource.isAvailable();
    }

    public boolean hasNotificationPermission() {
        return notificationManager.hasNotificationPermission();
    }

    public LiveData<DashboardSnapshot> getDashboardSnapshot() {
        return dashboardLiveData;
    }

    public LiveData<List<VerdantNotification>> getNotifications() {
        return notificationsLiveData;
    }

    public LiveData<List<SystemEvent>> getEvents() {
        return eventsLiveData;
    }

    public LiveData<List<TelemetryPayload>> getTelemetryHistory() {
        return historyLiveData;
    }

    public LiveData<AppSettings> getSettings() {
        return settingsLiveData;
    }

    public LiveData<SimulatorState> getSimulatorState() {
        return simulatorStateLiveData;
    }

    public LiveData<String> getStatusMessage() {
        return statusMessageLiveData;
    }
}
