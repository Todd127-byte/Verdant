# Future ESP32 Hardware Integration Contract

Verdant's `Esp32IoTSimulator` implements the exact telemetry contract expected from future ESP32 firmware so the Android application requires zero UI or logic rewrites when physical hardware is deployed.

## Required Telemetry Fields

Every telemetry packet sent from the ESP32 to `currentStatus/{deviceId}` (and optionally appended to `monitoringHistory/{deviceId}/{recordId}`) should include:

- `device.deviceId` (path key, e.g., `verdant_device_001`)
- `device.bootSessionId`: Random or boot-counter session string regenerated on ESP32 reset
- `device.sequenceNumber`: Strictly increasing integer per boot session
- `device.observationTimestamp`: NTP/RTC epoch milliseconds when the sensor sweep occurred
- `device.lastUpdated`: Server receipt timestamp (use Firebase `{".sv": "timestamp"}` on write!)
- `device.connectionStatus`: `"online"` (set `"offline"` via Firebase `onDisconnect()` handler!)
- `device.dataSource`: `"esp32_firebase"`
- `electrical.status` & `electrical.powerAvailable`: Independent AC/grid voltage presence signal
- `electrical.backupStatus` & `electrical.backupActive`: Hardware UPS/battery relay feedback only
- `pump.status` & `pump.pumpRunning`: Pump motor/relay sense signal only
- `circulation.flowRate` & `circulation.flowValid`: Measured flow rate in L/min from a Hall-effect flow sensor (`YF-S201` or equivalent) plus sensor health boolean
- `environment.*` + `*Valid`: Nullable readings for `ph`, `waterTemperature`, `waterLevel`, `airTemperature`, and `humidity` paired with explicit boolean validity flags

## Critical Firmware Guidelines

1. **Never send `0` for a disconnected or failed sensor**: If a probe times out, fails CRC, or reads out of electrical range, set `<metric>Valid: false` and omit or set `<metric>: null`.
2. **Use `onDisconnect()` for clean Offline detection**: Register `ref.child("currentStatus/verdant_device_001/device/connectionStatus").onDisconnect().setValue("offline")` on ESP32 boot so unexpected Wi-Fi drops appear offline on Android even before the stale threshold triggers.
3. **Preserve NTP time**: Sync time via SNTP on boot so `observationTimestamp` reflects actual measurement time separately from Firebase server receipt time. Delayed retries will automatically be ignored by `TelemetryEvaluator.shouldAcceptTelemetry` if newer observations already arrived.
4. **Do not conflate pump relay and flow**: Report pump relay/current sense under `pump` and flow meter pulses under `circulation` independently.
