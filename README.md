# Verdant — NFT Hydroponic Monitoring Android Application

**Verdant: An IoT-Based Mobile Application for Real-Time NFT System Monitoring and Temporary Pump Backup Status.**

Verdant is a native Android Java application designed for hydroponic farm owners (such as Batoy's Hydroponic Farm) to remotely monitor Nutrient Film Technique (NFT) environmental conditions, utility electrical supply, NFT pump operation, independent nutrient-solution circulation, and temporary backup power feedback.

> **Current Development Phase**: Physical ESP32 hardware is not yet connected. Verdant runs a full in-process **ESP32 IoT Simulator** (`Esp32IoTSimulator`) behind a clean `TelemetryDataSource` abstraction so real ESP32 + Firebase Realtime Database hardware can replace the simulator without rewriting the UI or business logic.

---

## Key Features

- **Live Dashboard**:
  - **Real-Time Crop Conditions**: Water Temperature (°C), pH Level, Reservoir Water Level (%), Ambient Air Temperature (°C), and Relative Humidity (%) with status pills (`Normal`, `Warning`, `Critical`, `Unavailable`, `Disabled`), target ranges, and trend indicators.
  - **Independent System Condition Cards**: Electrical Supply (`Available` / `Interrupted`), NFT Pump (`Running` / `Stopped` / `Unknown`), Nutrient Solution Circulation (`Normal` / `Reduced` / `No Flow` / `Unknown` + measured `L/min`), Temporary Backup Power (`Active` / `Inactive` / `Unavailable` feedback), and Device Connection (`Online` / `Offline` / `Stale`).
  - **Active Events & Settings Configuration Preview**: Quick visibility into unresolved operational events and configured monitoring thresholds.
  - **Explicit Data Transparency**: Clearly distinguishes **Simulated**, **Fresh**, **Offline**, **Stale**, and **Unavailable** telemetry.
- **Notifications**:
  - Automatic severity-tiered alerts (`Information`, `Warning`, `Critical`, `Resolved`) generated on state transitions with active-episode deduplication.
  - Native Android `NotificationManager` channels (`verdant_critical`, `verdant_warning`, `verdant_info`).
  - Read/unread acknowledgement, Mark All Read, filtering, and navigation to related Event Details — acknowledging a notification never auto-resolves an operational event.
- **Monitoring History**:
  - Native `SensorTrendChartView` plotting persisted readings across `Water Temp`, `pH`, `Water Level`, `Air Temp`, `Humidity`, and `Flow Rate` (breaking cleanly on missing/faulted gaps instead of drawing false zeros).
  - Toggle between **System Events** and **Sensor Readings**, filterable by date (including custom date picker), category, severity, and active/resolved status.
- **Event Details**:
  - Displays event timeline from detection through recovery, start/detection/recovery timestamps, supporting telemetry snapshots across all independent signals, and linked notifications.
- **Settings**:
  - Editable Min/Max thresholds and Enable/Disable switches for pH Level, Water Temperature, Water Level, Air Temperature, and Relative Humidity, plus Minimum Normal Flow Rate (`L/min`).
  - Input validation (`min < max` and physical sensor bounds), notification preferences, sampling interval, stale threshold, data source selection (`Simulation` vs `Firebase`), and About information.
- **Simulation Studio (`SimulationControlsActivity`)**:
  - Interactive ESP32 telemetry simulator with Start, Pause, Resume, Emit Now, Reset, speed multiplier (`0.5x`–`5x`), sampling interval controls, manual fault/spike triggers, and 9 realistic scenarios.
- **System Information Screen (`InformationActivity`)**:
  - Explains monitoring boundaries, pump vs. circulation independence, hardware backup feedback semantics, stale data detection, and simulation mode limitations.

---

## Technology Stack

- **Platform**: Native Android (`minSdkVersion 21`, `compileSdkVersion 31`, `targetSdkVersion 31`)
- **Language**: Java 11 (`com.verdant.app`)
- **UI**: Native Android XML layouts, ViewBinding, Material Components (`1.4.0`), ConstraintLayout (`2.1.4`), RecyclerView, SwipeRefreshLayout, custom `Canvas` chart
- **Architecture**: MVVM (`AndroidViewModel` + `LiveData` + `MonitoringRepository`)
- **Local Persistence**: SQLite (`VerdantDatabaseHelper`) & `SharedPreferences` (`SettingsStore` + `Gson`)
- **Firebase Adapter (incomplete)**: Firebase Realtime Database (`com.google.firebase:firebase-database:20.0.5`) via `FirebaseDataSource`; telemetry input and partial event/settings writes are present, while app authentication and full cloud history synchronization are not implemented
- **Simulator-to-Firebase publishing**: In Simulation mode, tagged simulator telemetry and sample history use the ESP32 Firebase schema when Firebase is configured; secure database writes still require an authenticated owner/device session
- **Testing**: JUnit 4 (`4.13.2`), AndroidX Test / Espresso

---

## System Architecture

```text
Android UI (Activities / Fragments)
  └─> ViewModels (LiveData)
        └─> MonitoringRepository + TelemetryEvaluator (pure-Java invariants)
              ├─> Local Persistence (SQLite + SharedPreferences)
              ├─> VerdantNotificationManager (NotificationManager + Channels)
              └─> TelemetryDataSource
                    ├─> SimulatedDataSource (Esp32IoTSimulator + IoTSimulatorService)
                    └─> FirebaseDataSource (Firebase Realtime Database for ESP32)
```

For full architectural details and package breakdown, see [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).

---

## Application Screens

| Screen | Purpose | Implementation |
|---|---|---|
| **Dashboard** | Live crop parameters, independent subsystem statuses, active events, and threshold preview | `DashboardFragment` |
| **Notifications** | Alert feed with severity pills, filters, read acknowledgement, and event links | `NotificationsFragment` |
| **History** | Trend chart, persisted System Events & Sensor Readings with multi-criteria filtering | `HistoryFragment` |
| **Settings** | Threshold configuration, validation, notification prefs, sampling/stale config, data source mode | `SettingsFragment` |
| **Event Details** | Chronological event timeline, independent signal snapshot, and related notifications | `EventDetailsActivity` |
| **Simulation Studio** | Transport controls, speed/interval settings, manual triggers, and all 9 scenarios | `SimulationControlsActivity` |
| **System Information** | Monitoring rules, pump vs. circulation independence, backup feedback, and limitations | `InformationActivity` |

---

## Installation Instructions

1. **Clone the Repository**:
   ```bash
   git clone https://github.com/Todd127-byte/Verdant.git
   cd Verdant
   ```
2. **Open in Android Studio**:
   - Launch Android Studio (compatible with Android Studio 2020.3 Arctic Fox / AGP `7.0.4` / Gradle `7.0.2` / JDK 11).
   - Select **Open** and choose the `Verdant` folder.
   - Allow Gradle sync to download dependencies.
3. **Run in Simulation Mode (Default)**:
   - No Firebase credentials are required.
   - Select an Android device or emulator (API 21+) and click **Run**.
4. **Optional — Enable Firebase Realtime Database**:
   - Follow [`docs/FIREBASE_SETUP.md`](docs/FIREBASE_SETUP.md) to add `app/google-services.json`, deploy [`firebase/database.rules.json`](firebase/database.rules.json), and switch mode in **Settings**.

---

## Simulation Guide

Open **Simulation Studio** by tapping **Sim** in the navy-blue top bar or **Scenarios & Controls** on the Dashboard:

1. **Normal Operation**: Utility available, pump running, normal flow (~1.7 L/min), backup inactive, all parameters within target range.
2. **Power Interruption**: Utility supply drops to `Interrupted`; pump stops; backup shows `Unavailable` or `Inactive` (configurable); flow decays independently.
3. **Backup Activation**: Utility remains `Interrupted` while temporary backup feedback reports `Active` (pump optionally kept alive; flow measured independently).
4. **Pump Failure**: Utility remains `Available`, pump transitions to `Stopped`, flow drops independently.
5. **Reduced Circulation**: Pump intentionally stays `Running` while measured flow drops below `normalMinFlowRateLpm` (default `1.0 L/min`), triggering a `Reduced` warning.
6. **No Circulation**: Valid flow sensor reports `0.00 L/min` (`flowValid = true`), triggering a critical `No Flow` event even if pump reports `Running`.
7. **Sensor Failure**: Selected sensors (pH, Water Temperature, Flow) switch to `Unavailable` (`null` with `valid = false`) — zero is never substituted.
8. **Network Disconnection**: Device becomes `Offline` and stops emitting updates; last known readings and original observation timestamps remain visible until `staleThresholdMs` expires and status transitions to `Stale`.
9. **Recovery**: Restores power, connectivity, valid sensors, and normal flow evidence; resolves active events cleanly upon qualifying recovery telemetry.

---

## Database & Future ESP32 Integration

- **Schema & Sample Data**: [`docs/DATABASE_SCHEMA.md`](docs/DATABASE_SCHEMA.md) & [`firebase/database.example.json`](firebase/database.example.json)
- **Security Rules**: [`firebase/database.rules.json`](firebase/database.rules.json)
- **ESP32 Telemetry Contract**: [`docs/ESP32_INTEGRATION.md`](docs/ESP32_INTEGRATION.md)

---

## Project Structure

```text
Verdant/
├── app/
│   └── src/
│       ├── main/java/com/verdant/app/
│       │   ├── activities/       # MainActivity, EventDetails, Information, SimulationControls
│       │   ├── adapters/         # RecyclerView adapters for notifications & history
│       │   ├── database/         # VerdantDatabaseHelper (SQLite) & SettingsStore
│       │   ├── datasources/      # TelemetryDataSource, SimulatedDataSource, FirebaseDataSource
│       │   ├── fragments/        # Dashboard, Notifications, History, Settings
│       │   ├── models/           # TelemetryPayload, SystemEvent, AppSettings, enums
│       │   ├── notifications/    # VerdantNotificationManager
│       │   ├── repositories/     # MonitoringRepository
│       │   ├── services/         # IoTSimulatorService
│       │   ├── simulator/        # Esp32IoTSimulator
│       │   ├── utils/            # TelemetryEvaluator, FormatUtils, UiStyleUtils
│       │   ├── viewmodels/       # Dashboard, Notifications, History, Settings ViewModels
│       │   └── views/            # SensorTrendChartView
│       ├── test/java/com/verdant/app/        # JUnit unit tests
│       └── androidTest/java/com/verdant/app/ # Instrumented tests
├── docs/                         # Architecture, Database, Firebase, ESP32, Testing guides
└── firebase/                     # database.example.json & database.rules.json
```

---

## Testing & Building

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio1\jre"
.\gradlew.bat testDebugUnitTest assembleDebug
```

See [`docs/TESTING.md`](docs/TESTING.md) for test coverage and manual verification checklists.

---

## Limitations

- All sensor readings, electrical states, pump states, flow rates, and backup feedback in the default configuration are generated by `Esp32IoTSimulator` rather than physical IoT sensors.
- Firebase Realtime Database access has not been verified. The app has no Firebase Authentication flow, so the included authenticated rules will reject cloud reads/writes until authentication is integrated.
- Temporary backup activation reflects simulated hardware feedback only and does not verify battery charge or runtime capacity.
- Cloud synchronization requires adding your own Firebase project configuration (`app/google-services.json`) and ESP32 firmware implementation.

---

## Future Improvements

- Live ESP32 firmware reference sketch publishing NTP-synchronized packets to Firebase Realtime Database.
- Firebase Authentication sign-in flow and multi-greenhouse facility switching.
- Push notifications via Firebase Cloud Messaging (FCM) when the mobile app is closed.
- CSV / PDF export for historical nutrient and power outage audit logs.
