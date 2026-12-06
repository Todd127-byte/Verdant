# Verdant Database Schema

Verdant uses a dual-layer persistence model:

1. **Local SQLite (`verdant_monitoring.db`) + `SharedPreferences` (`verdant_settings_prefs`)**: Always active so simulation mode, historical readings, active/resolved events, notifications, and settings survive app restarts completely offline.
2. **Firebase Realtime Database**: A reference cloud schema documented in `firebase/database.example.json` and protected by `firebase/database.rules.json`. Simulation mode can publish simulator telemetry/history in this schema. Firebase mode listens to `currentStatus/{deviceId}` and partially writes generated events, notifications, and selected settings; it does not mirror or read the full schema.

---

## Firebase Realtime Database Structure

Root nodes under the project database:

- `devices/{deviceId}`: Device metadata and configuration version
- `currentStatus/{deviceId}`: Latest telemetry snapshot consumed by `FirebaseDataSource`
- `monitoringHistory/{deviceId}/{recordId}`: Historical telemetry snapshots
- `systemEvents/{deviceId}/{eventId}`: Operational outage/recovery events and timelines
- `notifications/{deviceId}/{notificationId}`: Alert notifications linked by `relatedEventId`
- `settings/{deviceId}`: Shared threshold limits and interval configuration

Simulation mode writes each tagged simulator frame to both `currentStatus/{deviceId}` and `monitoringHistory/{deviceId}/{recordId}` in one multi-location update. Firebase mode consumes telemetry from `currentStatus/{deviceId}`. `monitoringHistory` is not downloaded into local history, cloud events and notifications are not loaded into the app, and read acknowledgements remain local. The example paths describe the intended schema, not complete synchronization behavior. These writes require a signed-in identity allowed by the included security rules; the Android app currently has no authentication flow.

### Key Field Specifications (`currentStatus/{deviceId}`)

| Section | Field | Type | Description |
|---|---|---|---|
| `environment` | `ph` | Number / null | Measured nutrient pH (`null` when `phValid` is `false`) |
| `environment` | `phValid` | Boolean | Explicit validity flag for pH sensor |
| `environment` | `waterTemperature` | Number / null | Nutrient water temperature in °C |
| `environment` | `waterTemperatureValid` | Boolean | Explicit validity flag for water temperature |
| `environment` | `waterLevel` | Number / null | Reservoir water level percentage (`0`–`100`) |
| `environment` | `waterLevelValid` | Boolean | Explicit validity flag for water level |
| `environment` | `airTemperature` | Number / null | Greenhouse ambient air temperature in °C |
| `environment` | `airTemperatureValid` | Boolean | Explicit validity flag for air temperature |
| `environment` | `humidity` | Number / null | Relative humidity percentage (`0`–`100`) |
| `environment` | `humidityValid` | Boolean | Explicit validity flag for humidity |
| `electrical` | `status` | String | `"available"`, `"interrupted"`, or `"unknown"` |
| `electrical` | `powerAvailable` | Boolean | Utility electrical supply flag |
| `electrical` | `backupStatus` | String | `"active"`, `"inactive"`, or `"unavailable"` |
| `electrical` | `backupActive` | Boolean | Hardware feedback flag for backup engagement |
| `electrical` | `backupFeedbackOnly` | Boolean | Always `true` to indicate reported feedback only |
| `pump` | `status` | String | `"running"`, `"stopped"`, or `"unknown"` |
| `pump` | `pumpRunning` | Boolean | Pump motor signal flag (does not prove flow) |
| `circulation` | `flowRate` | Number / null | Flow measurement in L/min (`null` if `flowValid` is `false`) |
| `circulation` | `flowValid` | Boolean | Explicit flow sensor validity flag |
| `circulation` | `circulationStatus` | String | `"normal"`, `"reduced"`, `"no_flow"`, or `"unknown"` |
| `device` | `connectionStatus` | String | `"online"`, `"offline"`, or `"stale"` |
| `device` | `observationTimestamp` | Number (Epoch ms) | Time ESP32/simulator observed the reading |
| `device` | `lastUpdated` | Number (Epoch ms) | Database/receipt timestamp |
| `device` | `sequenceNumber` | Number | Monotonic counter per boot session |
| `device` | `bootSessionId` | String | Unique ID generated on ESP32/simulator boot |
| `device` | `dataSource` | String | `"simulation"` or `"esp32_firebase"` |

---

## Local SQLite Tables (`VerdantDatabaseHelper`)

1. **`sensor_history`**: Stores up to 1,000 recent `TelemetryPayload` records using nullable `REAL` sensor columns paired with `*_valid` integer flags (`0` or `1`), plus `observation_timestamp` and `receipt_timestamp`.
2. **`system_events`**: Stores `SystemEvent` records indexed by `(status, detection_time DESC)` with serialized supporting snapshot and chronological timeline JSON.
3. **`notifications`**: Stores `VerdantNotification` records indexed by `timestamp DESC`, including `is_read` and `related_event_id`.
4. **`latest_telemetry`**: Single-row cache (`id = 1`) preserving the last known device state across restarts.

Telemetry history is capped at 1,000 rows. At the default five-second sampling interval, this retains roughly 83 minutes of samples before older rows are removed. Event and notification tables have no retention limit or migration strategy yet; `onUpgrade` currently drops and recreates tables, which would erase local history if a future schema version increments without a migration.

See [firebase/database.example.json](../firebase/database.example.json) for a full seed dataset.
