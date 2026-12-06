# VERDANT Technical Audit

**Review date:** 6 December 2026  
**Review method:** Static source, resource, configuration, documentation, test-report, and Git inspection. No build or app execution was performed.

## A. Executive Summary

Verdant has a useful prototype foundation: a single Android app module, a repository boundary between UI and telemetry sources, a pure-Java evaluator, explicit sensor-validity flags, a stateful simulator, local SQLite history, and an ESP32-shaped telemetry model. The pump, electrical, flow, and backup signals are represented separately, and the UI can distinguish simulated readings from Firebase/ESP32 readings.

The implementation is **not ready for deployment or verified Firebase operation**. The Android app has no Firebase Authentication flow, so its own Firebase reads and writes do not satisfy the authenticated security rules. Firebase synchronization is partial, and no live Firebase project or hardware test was possible. Monitoring also depends on a non-foreground, `START_NOT_STICKY` service, so continued alerts after the app leaves the foreground are not reliable.

During this review, I fixed source-confirmed telemetry integrity issues and added a simulator publisher and Firebase connectivity fallback. These changes are statically inspected only. Existing test reports predate the changes and do not verify them.

**Overall assessment:** a promising simulator prototype with a maintainable starting structure; not deployment-ready, not Firebase-authenticated, and not verified on Android hardware.

## B. Project Inventory

| Area | Current implementation |
|---|---|
| Android modules | One `app` module; Java 11; compile/target SDK 31; minimum SDK 21 |
| Build | Android Gradle Plugin 7.0.4; wrapper was changed during this audit to Gradle 7.0.2 to match the project’s documented AGP setup |
| UI | One `MainActivity`, four fragments, three additional activities, XML layouts, ViewBinding, Material components, custom Canvas trend chart |
| Presentation | Android `ViewModel` and `LiveData` classes |
| Domain | `TelemetryEvaluator` handles thresholds, event episodes, freshness, and recovery evidence |
| Data | Singleton `MonitoringRepository`, `TelemetryDataSource`, simulator and Firebase adapters |
| Local storage | SQLite for latest telemetry, up to 1,000 readings, events, and notifications; SharedPreferences/Gson for settings |
| Firebase | Realtime Database dependency, sample JSON, security rules, telemetry listener, simulator publisher, and partial event/notification/settings writes |
| Tests | Three JUnit test classes and one instrumentation test source file |
| Documentation | README, architecture, schema, Firebase setup, ESP32 contract, testing guide, contributing guide, changelog |
| Git | `main` tracking `origin/main`; build outputs and local Firebase configuration are ignored |

No `google-services.json` is present. `.gitignore` excludes Firebase config and common credential/keystore files; `local.properties` is ignored and not tracked. A source search found no Firebase Auth dependency or `FirebaseAuth` usage.

## C. Architecture Assessment

The main separation is reasonable for a prototype. Fragments use ViewModels, the repository coordinates persistence and event evaluation, and simulator/Firebase code is behind `TelemetryDataSource`. `TelemetryPayload` is shared by the simulator and Firebase parser, so the dashboard and evaluator do not need hardware-specific branches for each sensor.

The repository is a process-wide singleton and performs source orchestration, SQLite access, notification dispatch, cloud writes, and LiveData publication. Firebase callbacks currently reach repository/database operations directly; Firebase callbacks normally run on the main thread, so synchronous SQLite reads/writes can affect responsiveness. A serialized IO path would be safer before increasing telemetry rates.

The app also observes the repository directly in `MainActivity` for header state, while screen content uses ViewModels. This is a small consistency issue rather than a blocker.

## D. UI/UX Assessment

The project contains native layouts for dashboard, settings, notifications, event details, information, simulation controls, and history. Static inspection shows separate status cards, explicit unavailable/stale/simulated states, empty-history handling, settings validation, date filters, and scenario controls.

The original desktop dashboard/settings design referenced by the supplied prompt was not present in the repository inventory. No emulator or virtual device was used, so screen rendering, clipping, scrolling, dynamic type, touch-target size, and visual fidelity remain unverified. The dashboard’s source labels are driven by the telemetry’s `simulated` marker, which is the right basis when Firebase contains simulator packets.

## E. Functional Assessment

- **Dashboard:** receives repository snapshots, parameter statuses, trend values, connection freshness, and active events. Source-level behavior is present; rendering and interaction are not device-verified.
- **Settings:** threshold edits are validated and persisted; saved thresholds are used by `TelemetryEvaluator`. Disabling a threshold now resolves its event with a configuration-disabled explanation instead of falsely claiming the reading returned inside range.
- **Notifications:** generated event notifications are stored locally and can be acknowledged locally. Critical severity escalation now creates a critical notification. Cloud read acknowledgement is not synchronized.
- **History:** local readings, events, and notifications are persisted. Date/event filtering queries SQLite. Reading history is capped at 1,000 rows; the chart displays only a recent subset.
- **Simulation:** nine scenarios are represented in the simulator and controls. The source models gradual mean-reverting readings and keeps pump, flow, electrical supply, and backup feedback distinct. It is a qualitative simulator, not a calibrated physical model.
- **Firebase:** see the dedicated integration assessment below. Static code confirms a listener and write paths, but credentials, authentication, rules, and a real database connection were not exercised.

## F. Simulator Assessment

`Esp32IoTSimulator` emits structured `TelemetryPayload` values with device ID, boot session ID, sequence number, observation/receipt timestamps, validity flags, source marker, and separate electrical, pump, flow/circulation, and backup observations. Scenario logic covers normal operation, outage/backup, pump failure, reduced/no flow, sensor failure, network disconnection, and recovery. Flow classification depends on valid measured flow, not pump state.

The simulator now has an explicit Firebase publishing path when **Simulation** mode is selected and Firebase is initialized. It writes the same nested environment/electrical/pump/circulation/device fields to `currentStatus/{deviceId}` and `monitoringHistory/{deviceId}/{recordId}`. The multi-location update marks `dataSource` as `simulation`, includes `simulated: true`, and uses Firebase’s server timestamp sentinel for `lastUpdated`. The Firebase hardware input path is not written back, avoiding an echo that could overwrite ESP32 telemetry.

When Firebase mode is selected, simulated telemetry is used locally if the Firebase app is unconfigured, the RTDB connection is down, or status access is denied. These fallback packets are not uploaded while Firebase mode is selected, so a local fallback cannot overwrite a hardware device’s cloud status. In Simulation mode, publishing targets the configured device ID; do not run a physical ESP32 concurrently against that same ID.

This publisher and fallback are source-level implementations only. Upload permission, multi-location rule behavior, listener recovery, and dashboard changes from a real Firebase update remain unverified.

## G. Database Assessment

SQLite stores valid/nullable sensor values, validity flags, source markers, timestamps, event snapshots/timelines, and notification-to-event IDs. Settings are stored separately in SharedPreferences. Local history, events, and notifications therefore remain available offline.

Material risks:

- `VerdantDatabaseHelper.onUpgrade()` drops and recreates every table. Incrementing the database version without a migration would erase local history and alerts.
- Sensor history is capped at 1,000 records. At the default 5-second interval, that is about 83 minutes of retained samples. Event and notification tables have no retention policy.
- Related event IDs are stored as text without database-enforced foreign keys.
- Firebase history is written by the simulator publisher but is not downloaded into local history. Cloud events/notifications are written by the app but are not read back; read state remains local.

## H. Firebase and ESP32 Integration Readiness

### Required classification: **Partially implemented**

| Check | Assessment |
|---|---|
| Structured simulator telemetry | Implemented in `TelemetryPayload` and `Esp32IoTSimulator` |
| Simulator writes to Firebase | A publisher path is now present for Simulation mode; not exercised against Firebase |
| Firebase reads/listens | A `currentStatus/{deviceId}` listener and `.info/connected` listener are present; not exercised against Firebase |
| Firebase updates reach dashboard | Listener routes accepted telemetry through the repository, evaluator, persistence, and LiveData path; source-inspected only |
| History/events/notifications | Local persistence exists. Simulator history and generated events/notifications have cloud write paths; cloud history/events/notifications are not read back and acknowledgements are not synchronized |
| Simulation vs hardware identity | `dataSource` is `simulation` for simulator uploads and parsed as simulated; ESP32 frames default to `esp32_firebase` |
| Local fallback | Missing config falls back to local simulation; RTDB connectivity/status access failure now switches to local simulation |
| Authentication/rules | Rules are scoped to owner/device claims, but the Android app has no Firebase Authentication dependency, sign-in, or custom-token exchange. The included rules will deny the app until authentication is supplied |
| Shared contract | The app model and simulator/Firebase parser share observation time, sequence, boot ID, validity, flow, and independent system status fields |
| Dashboard/business logic reuse | Both data sources feed the same repository/evaluator; no dashboard rewrite is indicated for switching sources |

The integration is therefore more than configuration templates, but it is **not operationally complete**. `FirebaseDataSource.isAvailable()` only means a Firebase app is initialized, not that database access is authenticated or authorized. The Settings screen copy was updated so it does not call initialization “ready.” A real owner/device authentication flow and a Firebase project are required before any cloud success can be claimed.

The ESP32 contract should keep using epoch-millisecond observation times, monotonic per-boot sequence numbers, explicit validity flags, and separate source identifiers. Device identity is taken from the Firebase path when parsing. The model does not currently carry a configuration version on each telemetry packet.

## I. Security Assessment

No committed Firebase service file or obvious source credential was found. The repository ignore rules exclude Google Services JSON, keystores, certificates, and service-account files.

The Firebase rules were tightened during this review: reads and event/notification writes are scoped to a matching `deviceId` claim or an `owner` claim. Root access remains denied. These rules are safer than rules that accept any authenticated principal, but they are not usable by this Android app until an authentication flow supplies the required claims. Do not relax these rules to make the current client connect.

The simulator publisher writes into the selected device’s shared `currentStatus` path. Use Simulation mode only when an ESP32 is not publishing for that same device ID.

## J. Performance and Reliability

The simulator uses a single scheduled executor, and the repository uses a separate freshness watchdog. These are lightweight while the app process is alive. The Firebase listener fallback handles missing app config and RTDB connection/status-access failure at the source level.

The manifest starts `IoTSimulatorService`, but it is a regular service rather than a foreground service and returns `START_NOT_STICKY`. Android may stop it after the app is backgrounded or the process is reclaimed. Long-running monitoring and timely notifications therefore are not guaranteed outside an active process. Firebase callbacks also perform synchronous persistence/query work through the repository; move that work to a serialized IO executor before relying on high-rate hardware telemetry.

## K. Test and Build Results

No Gradle build, unit test, instrumentation test, install, emulator, AVD, or device launch was performed for this audit or the edits. No build success is claimed.

An existing unit-test report dated **6 December 2026, 7:26 PM** reports 12 tests, 0 failures, across `Esp32IoTSimulatorTest`, `TelemetryEvaluatorTest`, and `ThresholdConfigTest`. That report predates the changes in this audit and does not verify them. An existing debug APK dated **6 December 2026, 9:01 PM** was not launched and is not evidence that the current source builds.

The test source covers core threshold evaluation, event deduplication/recovery, stale age and out-of-order rejection, and simulator scenarios. It does not cover Firebase serialization/rules/auth, simulator upload, RTDB reconnection fallback, critical severity escalation, offline same-sequence status changes, Android background limits, or end-to-end navigation. The instrumentation source covers app context and settings persistence only.

Static checks performed after edits: `git diff --check` and parsing the Firebase JSON example/rules with PowerShell `ConvertFrom-Json`. Both completed without reported errors. These checks do not establish Android compilation or Firebase operation.

## L. Documentation Assessment

README and Firebase/schema documentation previously described Firebase synchronization more broadly than the source implemented. They were updated to distinguish simulator publishing, ESP32 input, partial event/settings writes, missing cloud read-back, missing notification acknowledgement sync, and the missing app authentication flow. The ESP32 contract remains a design guide, not hardware verification.

The testing guide still contains build/test commands for future use. They were not run during this static-only review.

## M. GitHub Readiness

At initial inspection, the repository was clean on `main`, tracking `origin/main`. Build outputs, local SDK paths, Firebase JSON, service accounts, and keystores are ignored. The recent history includes a vague commit subject, `Changes to be committed`, and the wrapper commit title says Gradle 8.3 while the project docs specify 7.0.2; the wrapper was aligned to 7.0.2 in this working tree.

During the review, `build.gradle` and `app/build.gradle` acquired additional uncommitted Google Services/BOM/Analytics snippets that were not part of my patches. I left them untouched. Static inspection shows new `plugins {}` blocks after ordinary Gradle statements and a second `plugins {}` block in the app script. Gradle requires plugin blocks in the script’s plugin declaration section, so these concurrent edits need correction before a build can be attempted. No commit or remote change was made.

## N. Prioritized Findings

### Critical

No critical issue was confirmed through static inspection.

### High

1. **Firebase authentication is missing — open.** `FirebaseDataSource` can initialize/listen/write, but the app has no Firebase Auth dependency or login/token flow. The included rules require owner/device claims, so cloud access is expected to fail until authentication is implemented. Add a secure sign-in/custom-token path and verify claim provisioning; do not weaken rules.
2. **Background monitoring is not durable — open.** `IoTSimulatorService` is not foreground and returns `START_NOT_STICKY`. Monitoring and alerts may stop when Android reclaims the process. Define the required background behavior and use a platform-appropriate foreground service/notification or a hardware/cloud alert path.
3. **Concurrent Gradle script edits may prevent configuration — open.** New plugin blocks were observed after ordinary statements and duplicated in `app/build.gradle`; they were preserved as concurrent workspace edits. Move to one valid plugin declaration block and resolve the Google Services plugin version/classpath before any future build.

### Medium

1. **Database upgrade destroys stored records — open.** `onUpgrade()` drops all four tables. Replace it with versioned migrations before shipping schema changes.
2. **Firebase remains a partial cloud implementation — open.** Cloud history/events/notifications are not read back, notification acknowledgement is local only, and thresholds are not uploaded. Implement required synchronization if cross-device history/state is a product requirement.
3. **Firebase persistence runs through synchronous repository/database code — open.** Move ingestion and database operations off the Firebase callback/UI thread and coalesce dashboard queries before increasing sample rates.
4. **History is short and unbounded data types differ — open.** Sensor samples are capped at 1,000 while events and notifications are not capped. Choose retention/export policies based on expected farm monitoring duration.
5. **Threshold disable was described as sensor recovery — fixed.** Event recovery now says threshold monitoring was disabled rather than falsely stating the reading is back within range.
6. **Critical threshold escalation did not generate a critical alert — fixed.** Severity escalation now creates a critical notification linked to the active event.
7. **Non-finite telemetry values could pass validity checks — fixed.** Sensor and flow validation now reject `NaN` and infinities.
8. **Offline/stale snapshots could resolve physical alerts — fixed.** `TelemetryEvaluator` now treats offline/stale telemetry as connection/freshness evidence only; physical conditions wait for fresh online frames. Same-sequence Firebase offline status changes are handled without duplicating the reading.
9. **Firebase telemetry was echoed back to its source node — fixed.** Physical Firebase input is no longer written back over `currentStatus`. Only simulator-originated frames in explicit Simulation mode use the publisher.
10. **Simulator upload and connectivity fallback were absent — source path added, not live-verified.** Simulation mode now publishes the shared telemetry/history structure and Firebase mode falls back to local simulation when its connection/access fails. Authorization still blocks the current client under the included rules until app authentication is added.
11. **Firebase rules allowed cross-device access for any authenticated principal — fixed.** Read/write scopes now require the matching device claim or owner role.
12. **Gradle wrapper disagreed with documented AGP setup — fixed in project config.** Wrapper now points to Gradle 7.0.2. No build was run to verify sync.

### Low

1. **Commit message quality — open.** One recent commit subject is `Changes to be committed`; use descriptive messages for future changes.
2. **Simulator timing is qualitative — open.** The mean-reverting random walk is suitable for demonstrations but is not calibrated to actual hydroponic system dynamics or elapsed-time physics.

## Final Assessment

- **Is the application working?** Source contains the main local workflows, but no current build or runtime behavior was verified.
- **Is the architecture maintainable?** Reasonable for a prototype; the singleton repository and synchronous data path need separation before scale-up.
- **Is the simulator reliable?** Its scenario and signal-separation logic is coherent by inspection; the new cloud publishing path is untested and the model is not physically calibrated.
- **Is the database properly designed?** Adequate for a demo, but destructive upgrades and short sensor retention must be addressed before release.
- **Is Firebase functional?** Partially implemented. Simulator publishing and telemetry listening are present in source; app authentication is absent, and no live database access was tested.
- **Is ESP32 integration ready?** The shared telemetry contract and source boundary are useful. Authentication, Firebase rules/claims, cloud reconciliation, and actual ESP32 validation remain.
- **Before deployment:** correct the Gradle script edits, add and verify authentication, plan service/background behavior, add database migrations/retention, and run build/unit/device/Firebase integration checks on a suitably provisioned machine.

## STATIC REVIEW LIMITATIONS

- No Android Studio emulator was launched, and no AVD or virtual device was created or used.
- No Gradle build, unit test, instrumentation test, install command, or application launch was performed. The available report and APK predate the source changes.
- Static checks included Java/source inspection, XML/resource and manifest review, Gradle/dependency review, SQLite/repository and telemetry-flow inspection, Firebase rules/schema inspection, documentation/test-source inspection, Git/ignore/secret searches, JSON parsing, and `git diff --check`.
- The simulator uploader, Firebase listener, Android notification behavior, database access rules, and connectivity fallback have not been executed against Firebase or an Android device.
- A future lightweight build/unit-test run can check source compilation and pure logic. A real Android-device test is needed for lifecycle, notifications, layout, and background behavior. A provisioned Firebase project with valid owner/device authentication is required to verify simulator uploads, hardware reads, security rules, and cloud synchronization. ESP32 firmware/hardware testing is still required for real telemetry timing and signal semantics.
