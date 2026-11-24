# Urge Breaker 🌿

> **Mindful Focus Sanctuary for Android** — Pause, breathe, and reclaim your digital intention before opening habit-forming apps.

[![Download APK](https://img.shields.io/badge/Download_APK-Direct_Download-2E7D32?style=for-the-badge&logo=android&logoColor=white)](https://github.com/pavens25it/Urge-Breaker/releases/latest/download/UrgeBreaker-v1.0.0.apk)
[![Release](https://img.shields.io/github/v/release/pavens25it/Urge-Breaker?style=for-the-badge&color=2E7D32)](https://github.com/pavens25it/Urge-Breaker/releases/latest)
[![Android](https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026%2B)-brightgreen?style=for-the-badge&logo=android)](https://developer.android.com)

---

## 📥 Direct Download (Mobile)

Tap the button below directly on your Android phone to download the latest APK:

### 📲 [👉 Click Here to Download Urge Breaker APK (v1.0.0)](https://github.com/pavens25it/Urge-Breaker/releases/latest/download/UrgeBreaker-v1.0.0.apk)

#### How to install on your phone:
1. Tap the download link above in your mobile browser.
2. Once downloaded, open the `.apk` file from your notification panel or Downloads folder.
3. If prompted, allow your browser to *"Install unknown apps"*.
4. Tap **Install** and open **Urge Breaker**.
5. Grant **Usage Access** and **Display over other apps** during the short onboarding to activate protection.

---

## ✨ Features

- 🧘 **Mindful Pause Overlay** — Intercepts impulse launches with a calming, full-screen breathing exercise (5s to 90s configurable).
- ⏱️ **Progressive Awareness Check-Ins** — After pressing *Continue*, Urge Breaker checks in progressively at 10m, 20m, 30m intervals without annoying repeated interruptions.
- 🔄 **Immediate Session Reset** — Leaving or switching away from a protected app immediately resets the session timer. Returning starts fresh.
- 💳 **Automatic Payment Safety Mode** — Detects UPI and banking apps (Google Pay, PhonePe, Paytm, BHIM, Cred, YONO, iMobile, etc.) and automatically pauses monitoring and overlays to guarantee seamless, uninterrupted payments.
- 🛡️ **100% Accessibility-Free & Safe** — Built entirely on Android `UsageStatsManager` and a lightweight foreground monitor. UPI and banking security checks never flag Urge Breaker.
- 🔋 **Adaptive Battery Optimization** — Intelligent adaptive polling rates (400ms base, 600ms in-app, 300ms near threshold) ensure minimal CPU and battery consumption.
- 📊 **Real Local Dashboard Statistics** —
  - **Intercepted**: Counts genuine overlays successfully presented on screen.
  - **Resisted**: Counts conscious decisions to step away (*Take Me Back* or exiting to Home).
  - **Continued**: Counts sessions where you completed the mindful pause and chose to proceed.
  - **Mindful Pause Time**: Real elapsed seconds spent breathing and pausing, persisted locally via Android DataStore.
- 🎯 **Distraction Manager** — Automatically discovers all launchable user apps on your device with instant guard/unguard toggles.
- 🔄 **Reboot Resilience** — Built-in `BootReceiver` and `UrgeWatchdogJobService` restore focus protection automatically across phone reboots and system restarts.

---

## 🔒 Required Android Permissions

Urge Breaker requires only the essential permissions needed to protect your digital focus:

| Permission | Why It Is Needed |
| :--- | :--- |
| **Usage Access** | Mindfully detects foreground transitions without AccessibilityService. |
| **Display Over Other Apps** | Renders the full-screen breathing pause overlay above protected apps. |
| **Notifications** | Maintains persistent foreground service protection and status indicators. |
| **Run at Startup** | Resumes protection automatically when your phone reboots. |
| **Query All Packages** | Populates the Distraction Manager with launchable apps on your device. |

> **Privacy Guarantee**: Urge Breaker does not read your screen contents, messages, keystrokes, or network traffic. All preferences and usage records are stored strictly on your local device.

---

## 🛠️ Building from Source

### Prerequisites
- Android Studio Ladybug / Koala or newer
- Android SDK 35 (compileSdk 35, minSdk 26)
- JDK 17

### Steps
1. Clone the repository:
   ```bash
   git clone https://github.com/pavens25it/Urge-Breaker.git
   cd Urge-Breaker
   ```

2. Build the debug APK:
   - On Windows (PowerShell):
     ```powershell
     .\gradlew.bat assembleDebug
     ```
   - On Linux / macOS:
     ```bash
     ./gradlew assembleDebug
     ```

3. Install onto a connected device:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

---

## 📂 Project Architecture

```text
app/src/main/java/com/urgebreaker/
├── data/          PreferencesRepository, StatisticsRepository, AppDiscoveryRepository
├── model/         UrgeEvent, TargetApp, InstalledAppInfo, AppCategory
├── monitor/       UrgeMonitorService (UsageStatsManager engine & adaptive polling)
├── overlay/       UrgeOverlayManager, UrgeOverlayView (translucent conscious pause UI)
├── receiver/      BootReceiver, UrgeWatchdogJobService (crash & reboot resilience)
├── ui/            Jetpack Compose Dashboard, DistractionManager, Onboarding & Settings
└── util/          PermissionHelper, TimeFormatter
```

---

## 📄 License

This project is developed for personal mindful focus and digital wellness. Distributed under the terms of the project repository.
