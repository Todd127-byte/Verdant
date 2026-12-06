# Contributing to Verdant

Thank you for helping improve **Verdant**!

## Development Standards

1. **Native Android Java**: Write clean, modular Java targeting compatibility with `minSdkVersion 21` and Android Studio (`AGP 7.0.4` / `Gradle 7.0.2`).
2. **Preserve Safety & Signal Independence**:
   - Never treat NFT pump status as proof of nutrient-solution circulation.
   - Never substitute `0` for unavailable, unmeasured, or faulted sensor readings.
   - Keep backup power states clearly labeled as hardware feedback rather than guaranteed runtime capacity.
   - Never automatically resolve operational `SystemEvent` records when a notification is marked read.
3. **Architecture Boundaries**:
   - Keep database, simulator, and Firebase logic out of `Activity` and `Fragment` classes.
   - Route telemetry ingestion through `TelemetryDataSource` and `MonitoringRepository`.
4. **Testing**:
   - Add JUnit tests in `app/src/test/java/com/verdant/app/` for any changes to `TelemetryEvaluator`, `Esp32IoTSimulator`, or threshold validation.
   - Run unit tests and assemble debug build before committing:
     ```powershell
     $env:JAVA_HOME = "C:\Program Files\Android\Android Studio1\jre"
     .\gradlew.bat testDebugUnitTest assembleDebug
     ```
5. **Security**:
   - Never commit `app/google-services.json`, API keys, keystores, or service-account credentials.
