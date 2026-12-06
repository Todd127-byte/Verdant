# Firebase Realtime Database Setup Guide

Verdant runs completely in local **IoT Simulation Mode** out of the box without any Firebase credentials. Follow these steps when you are ready to connect a live Firebase Realtime Database and ESP32 controller.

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
4. `FirebaseDataSource` will immediately attach a `ValueEventListener` to `currentStatus/verdant_device_001` and sync telemetry, events, notifications, and thresholds.
