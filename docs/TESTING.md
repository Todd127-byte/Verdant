# Testing & Verification Guide

## Running Unit Tests and Building the Debug APK

> **JDK Compatibility Note**: This project uses Android Gradle Plugin `7.0.4` and Gradle `7.0.2` for full compatibility with Android Studio 2020.3 (Arctic Fox). If your system `PATH` points to a newer JDK (such as JDK 25), set `JAVA_HOME` to JDK 11 (e.g., Android Studio's bundled JRE) before running Gradle from the terminal.

### Windows PowerShell

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio1\jre"
.\gradlew.bat testDebugUnitTest assembleDebug
```

### Build Output

- Unit test XML/HTML reports: `app/build/reports/tests/testDebugUnitTest/index.html`
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`

## Automated Unit Test Coverage

1. **`TelemetryEvaluatorTest`**:
   - Circulation classification strictly independent of `PumpStatus`
   - Invalid/missing flow (`flowValid = false`) returns `UNKNOWN` rather than `NO_FLOW` or `NORMAL`
   - Threshold evaluation (`NORMAL`, `WARNING`, `CRITICAL`, `UNAVAILABLE`, `DISABLED`)
   - Duplicate active event and notification suppression
   - Notification read acknowledgement never resolves operational `SystemEvent`
   - Recovery gating requires qualifying telemetry evidence
   - Delayed/older packet rejection and stale data threshold evaluation
2. **`Esp32IoTSimulatorTest`**:
   - Normal operation generation
   - Power interruption & backup activation scenarios
   - Reduced & zero circulation independent of running pump
   - Sensor failure preserving `null` with `valid = false`
   - Network disconnection stopping emissions & recovery restoring telemetry
3. **`ThresholdConfigTest`**:
   - Valid ranges, `min >= max` rejection, and physical bound enforcement

## Manual Verification Checklist (Emulator / Device)

1. Launch app and confirm **Live Dashboard** renders simulated values and updates dynamically.
2. Navigate across **Dashboard**, **Notifications**, **History**, and **Settings** tabs.
3. Open **Settings**, modify a threshold (e.g., Water Temp max = `23.0`), tap **Save configuration**, and verify Dashboard status indicators and alerts react.
4. Restart the app and confirm thresholds, history readings, events, and notifications persist via SQLite & SharedPreferences.
5. Open **Simulation Studio** (top bar `Sim` button) and test all 9 scenarios:
   - Normal Operation
   - Power Interruption
   - Backup Activation
   - Pump Failure
   - Reduced Circulation (verify Pump=`Running` while Circulation=`Reduced`)
   - No Circulation (verify critical event & `0.00 L/min`)
   - Sensor Failure (verify `Unavailable` shown instead of `0`)
   - Network Disconnection (verify `Offline`, retained values with original timestamps, transition to `Stale` after threshold, and resumption on Recovery)
   - Recovery (verify events transition to `Resolved` with timeline entry)
6. Open **Notifications**, mark one read, and confirm the related event remains `ACTIVE` in **Event Details** until resolved by recovery evidence.
7. Filter **Monitoring History** by date, category, severity, and active/resolved status, and verify the trend chart updates across metrics.
