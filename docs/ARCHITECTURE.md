# Verdant System Architecture

## Overview

Verdant is a native Android Java application designed with a strict separation between presentation, monitoring business logic, persistence, and telemetry transport. This ensures that the built-in IoT simulator can be swapped for live ESP32 hardware via Firebase Realtime Database without rewriting UI screens or evaluation rules.

## Layered Architecture

```
+-------------------------------------------------------------------------+
| UI Layer (Activities & Fragments)                                       |
| MainActivity, DashboardFragment, NotificationsFragment, HistoryFragment |
| SettingsFragment, EventDetailsActivity, InformationActivity,            |
| SimulationControlsActivity                                              |
+------------------------------------+------------------------------------+
                                     | LiveData<T>
                                     v
+-------------------------------------------------------------------------+
| Presentation Layer (AndroidViewModel)                                   |
| DashboardViewModel, NotificationsViewModel, HistoryViewModel,           |
| SettingsViewModel                                                       |
+------------------------------------+------------------------------------+
                                     |
                                     v
+-------------------------------------------------------------------------+
| Repository & Domain Evaluation                                          |
| MonitoringRepository  <--->  TelemetryEvaluator (Pure Java invariants)  |
|   |- VerdantDatabaseHelper (SQLite: history, events, notifications)     |
|   |- SettingsStore (SharedPreferences: thresholds, intervals, source)   |
|   |- VerdantNotificationManager (NotificationManager + Channels)        |
+------------------------------------+------------------------------------+
                                     | TelemetryDataSource
                   +-----------------+-----------------+
                   |                                   |
                   v                                   v
+------------------------------------+  +---------------------------------+
| SimulatedDataSource                |  | FirebaseDataSource              |
|   |- Esp32IoTSimulator             |  |   |- Firebase Realtime Database |
|   |- IoTSimulatorService           |  |   |- Graceful offline fallback  |
+------------------------------------+  +---------------------------------+
```

## Core Safety & Monitoring Invariants

Implemented in `com.verdant.app.utils.TelemetryEvaluator`:

1. **Pump vs. Circulation Independence**: `classifyCirculation(flowRateLpm, flowValid, settings)` does not accept `PumpStatus` as an input. Even when `PumpStatus` reports `RUNNING`, reduced or zero valid flow triggers `REDUCED` or `NO_FLOW`.
2. **Explicit Sensor Validity**: Missing or faulted measurements remain `null` with `valid = false` (`ParameterStatus.UNAVAILABLE`, `CirculationStatus.UNKNOWN`). Zero is never substituted for missing telemetry.
3. **Out-of-Order & Delayed Packet Rejection**: `shouldAcceptTelemetry(incoming, current)` rejects packets whose `observationTimestamp` is older than the latest accepted observation, or equal with an older/duplicate `sequenceNumber` in the same `bootSessionId`.
4. **Episode Deduplication**: Active `SystemEvent` records are keyed by canonical `conditionKey` values (e.g., `POWER_INTERRUPTION`, `CIRCULATION_REDUCED`, `DATA_STALE`). Ongoing conditions update supporting snapshots without spawning duplicate events or duplicate alerts.
5. **Acknowledge vs. Resolve Separation**: Marking a `VerdantNotification` read only updates `notifications.is_read` and never mutates any `SystemEvent`. Events resolve only when qualifying telemetry evidence confirms restoration.
6. **Hardware Feedback Disclaimer**: Temporary backup states (`Active`, `Inactive`, `Unavailable`) are explicitly flagged as reported feedback (`backupFeedbackOnly = true`), never proof of actual runtime capacity.

## Package Organization

- `com.verdant.app.activities`: `MainActivity`, `EventDetailsActivity`, `InformationActivity`, `SimulationControlsActivity`
- `com.verdant.app.fragments`: `DashboardFragment`, `NotificationsFragment`, `HistoryFragment`, `SettingsFragment`
- `com.verdant.app.adapters`: `NotificationAdapter`, `HistoryEventAdapter`, `HistoryReadingAdapter`
- `com.verdant.app.viewmodels`: `DashboardViewModel`, `NotificationsViewModel`, `HistoryViewModel`, `SettingsViewModel`
- `com.verdant.app.repositories`: `MonitoringRepository`
- `com.verdant.app.datasources`: `TelemetryDataSource`, `SimulatedDataSource`, `FirebaseDataSource`
- `com.verdant.app.simulator`: `Esp32IoTSimulator`
- `com.verdant.app.services`: `IoTSimulatorService`
- `com.verdant.app.database`: `VerdantDatabaseHelper`, `SettingsStore`
- `com.verdant.app.notifications`: `VerdantNotificationManager`
- `com.verdant.app.models`: Strongly typed telemetry payloads, enums, events, notifications, and settings
- `com.verdant.app.utils`: `TelemetryEvaluator`, `FormatUtils`, `UiStyleUtils`
- `com.verdant.app.views`: `SensorTrendChartView`
