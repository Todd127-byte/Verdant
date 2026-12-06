# Changelog

All notable changes to the **Verdant** Android application are documented in this file.

## [1.0.0] - 2026-12-06

### Added
- Native Android Java MVVM application preserving Verdant's navy-blue brand identity and clean card-based monitoring layout.
- 4-tab mobile navigation (`Dashboard`, `Notifications`, `History`, `Settings`) plus secondary `Event Details`, `System Information`, and `Simulation Studio` screens.
- Live Dashboard displaying real-time crop conditions (`Water Temperature`, `pH Level`, `Water Level`, `Air Temperature`, `Relative Humidity`), independent system condition cards (`Electrical Supply`, `NFT Pump`, `Nutrient Solution Circulation`, `Temporary Backup Power`, `Device / Connection Status`), active system events, and a Settings Configuration preview.
- Editable Monitoring Thresholds in Settings with strict validation, enable/disable switches, notification preferences, sampling/stale interval controls, and data source selector (`IoT Simulator` / `Firebase Realtime Database`).
- Full in-process ESP32 IoT Simulator (`Esp32IoTSimulator` + `SimulatedDataSource` + `IoTSimulatorService`) supporting gradual controlled variation and 9 interactive scenarios (`Normal Operation`, `Power Interruption`, `Backup Activation`, `Pump Failure`, `Reduced Circulation`, `No Circulation`, `Sensor Failure`, `Network Disconnection`, `Recovery`) plus manual anomaly triggers.
- Pure-Java `TelemetryEvaluator` enforcing pump/circulation independence, missing-sensor preservation (`null` + `valid=false`), delayed/out-of-order telemetry rejection, active episode deduplication, and evidence-gated event resolution.
- Persistent SQLite database (`VerdantDatabaseHelper`) and `SharedPreferences` (`SettingsStore`) storing telemetry history, operational events, notifications, and user configuration across app restarts.
- Native Android `NotificationManager` channels (`verdant_critical`, `verdant_warning`, `verdant_info`) with Android 13+ permission checks.
- Native `SensorTrendChartView` and multi-filter Monitoring History view (date, category, severity, active/resolved status).
- Firebase Realtime Database preparation (`FirebaseDataSource`, `firebase/database.example.json`, `firebase/database.rules.json`) with safe simulation fallback when credentials are absent.
- JUnit unit tests (`TelemetryEvaluatorTest`, `Esp32IoTSimulatorTest`, `ThresholdConfigTest`) and technical documentation under `docs/`.
