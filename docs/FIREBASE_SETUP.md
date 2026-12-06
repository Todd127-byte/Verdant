# Firebase Realtime Database Setup Guide

Verdant runs completely in local **IoT Simulation Mode** out of the box without any Firebase credentials. When Firebase is initialized and Simulation mode is selected, the simulator publishes telemetry using the same `currentStatus/{deviceId}` and `monitoringHistory/{deviceId}/{recordId}` shape as the ESP32 contract. Selecting Firebase mode listens for telemetry from an ESP32.

## 1. Create a Firebase Project

1. Open the [Firebase Console](https://console.firebase.google.com/).
2. Click **Add project** and create a project (e.g., `verdant-nft-monitor`).
3. In the left navigation, open **Build → Realtime Database** and click **Create Database**.
4. Choose your region and start in **Locked mode**.

## 2. Import Schema & Security Rules

1. In **Realtime Database → Data**, you can import the sample structure from [`firebase/database.example.json`](../firebase/database.example.json).
2. In **Realtime Database → Rules**, replace the default rules with [`firebase/database.rules.json`](../firebase/database.rules.json) (never deploy open `".read": true, ".write": true` rules to production).
3. Configure Firebase Authentication (for example, Email/Password for the farm owner and scoped custom/device tokens for the ESP32 unit).

## 3. Connect the Android Application

1. In Firebase Console → **Project Settings → Your apps**, click **Add app → Android**.
2. Register package name: **`com.verdant.app`**.
3. Download `google-services.json` and place it in `app/google-services.json`.
   > **Important**: `app/google-services.json` is listed in `.gitignore` and must never be committed to Git.
4. In the root [`build.gradle`](../build.gradle), uncomment:
   ```groovy
   classpath "com.google.gms:google-services:4.3.15"
   ```
   (`app/build.gradle` automatically applies `com.google.gms.google-services` whenever `app/google-services.json` exists.)
5. Sync Gradle and rebuild the project.

## 4. Enable Firebase Mode in the App

1. Open **Settings** in the Verdant Android app.
2. Under **Connection & Simulation Mode**, select **Firebase Realtime Database (ESP32 Hardware)**.
3. Tap **Save configuration**.
4. Simulation mode publishes tagged simulator telemetry and historical samples to Firebase when writes are authorized. Firebase mode attaches a `ValueEventListener` to `currentStatus/{deviceId}` and sends accepted telemetry through the same local evaluator and SQLite persistence path used by simulation. It writes generated events and notifications plus a limited set of settings fields to Firebase; it does not read cloud history/events/notifications, sync notification read state, or upload monitoring thresholds.

## Integration Gaps

- The Android app has no Firebase Authentication dependency, sign-in flow, or custom-token exchange. Adding `google-services.json` only initializes Firebase; it does not satisfy the authentication required by the included rules. Simulator uploads and event/settings writes will be rejected by those rules until an authenticated owner/device session is provided. Do not loosen the rules to make the app connect. Implement and verify the owner/device authentication flow first.
- The `FirebaseDataSource` implementation is a telemetry listener and partial event/settings writer, not a complete cloud mirror. The ESP32 (or another trusted publisher) must write telemetry. Cloud history browsing, event/notification download, acknowledgement sync, and threshold synchronization remain unimplemented.
- A configured Firebase app is not proof of a working connection or authorized database access. The app falls back to local simulation when the RTDB connection or status access fails, but Firebase writes may still be denied. Verify the rules and authentication with a real Firebase project before treating cloud synchronization as operational.
