<p align="center">
  <img src="https://monocue.pages.dev/assets/logo.svg" width="88" height="88" alt="MonoCue Logo" />
</p>

<h1 align="center">MonoCue</h1>

<p align="center">
  <strong>Full-screen lock-screen alarms, Flux typography clocks, plain-English scheduling, and offline calendar sync for Android 8.0+.</strong>
</p>

<p align="center">
  <a href="https://monocue.pages.dev">Website</a> •
  <a href="https://github.com/Shazin157/MonoCue/releases/download/v1.0.0/MonoCue-v1.0.0.apk">Download APK (v1.0.0)</a> •
  <a href="https://github.com/Shazin157/MonoCue/releases/tag/v1.0.0">Releases</a>
</p>

---

## Overview

Standard notifications disappear quickly into a crowded shade. **MonoCue** wakes your screen and launches an unmistakable full-screen takeover using Android's `AlarmManager.setAlarmClock()` pipeline, foreground alarm audio, and strict dismiss controls — while storing your entire schedule locally on your device in SQLite.

<p align="center">
  <img src="https://raw.githubusercontent.com/Shazin157/MonoCue/4663010/website/assets/screen-alert.png" width="230" alt="MonoCue Full-Screen Alert" />
  &nbsp;&nbsp;
  <img src="https://raw.githubusercontent.com/Shazin157/MonoCue/4663010/website/assets/screen-home.png" width="230" alt="MonoCue Home Screen" />
  &nbsp;&nbsp;
  <img src="https://raw.githubusercontent.com/Shazin157/MonoCue/4663010/website/assets/screen-sync.png" width="230" alt="MonoCue Calendar Sync" />
</p>

## Download & Install

- **Live Website:** https://monocue.pages.dev
- **Direct APK Download:** [`MonoCue-v1.0.0.apk`](https://github.com/Shazin157/MonoCue/releases/download/v1.0.0/MonoCue-v1.0.0.apk) (`12.35 MB`)
- **All Releases:** https://github.com/Shazin157/MonoCue/releases

### Sideloading on Android
1. Download [`MonoCue-v1.0.0.apk`](https://github.com/Shazin157/MonoCue/releases/download/v1.0.0/MonoCue-v1.0.0.apk) from GitHub Releases (or via https://monocue.pages.dev/download).
2. Open the `.apk` file and allow **Install unknown apps** for your browser or file manager if prompted.
3. Open **MonoCue** and grant permissions from the Home banner (or dismiss the banner with `×` and configure them anytime inside **Settings**).

---

## Key Features

### Full-Screen Lock-Screen Takeover
- **Doze & Lock-Screen Wake:** Uses `AlarmScheduler` (`setAlarmClock()` for full-screen alerts, exact alarms for gentle reminders) alongside `AlarmAudioService` (foreground `mediaPlayback` looping alarm audio with custom `RingtoneManager` sound support).
- **Reboot & Timezone Safe:** `BootCompletedReceiver` automatically restores pending alarms after `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, and `MY_PACKAGE_REPLACED`.
- **Strict Dismiss Controls:** Prevent half-asleep dismissals with **Tap**, **Hold 3s**, **Slide**, or **Type Phrase**, paired with customizable snooze pills (`5m`, `10m`, `15m`, `30m`, `1h`, `1d`).

### ColorOS 17–Inspired Flux Clock Styles & Themes
Switch clock styles and visual themes in **Settings**:
- **Tall Fluid:** 107% scaled condensed `Six Caps` `HHmm` numerals paired with a **Depth Overlap** reminder card.
- **Living Flow Capsule:** Frosted translucent capsule framing `Plus Jakarta Sans ExtraBold` `HH:mm` numerals at 107% scale.
- **Liquid Glass Engine:** Toggle translucent glass surfaces, specular bevel borders, and radial ambient glow ON or switch to crisp solid Material 3 surfaces (OFF), in **System**, **Dark**, or **Light** appearance.
- **4 Color Themes:** **Emerald Mint**, **Royal Indigo**, **Cyber Volt**, and **Arctic Pop**.

<details>
<summary>Hidden Clock Style Easter Egg</summary>

Press and hold the **Tall Fluid** card inside **Settings → Clock Style** continuously for **7 seconds** to permanently unlock the combined **Tall Fluid Capsule** clock style.

</details>

### Plain-English Quick Add
Type schedules naturally in the rounded Quick-Add bar (`MainScreen`), then pick **Full-Screen / Gentle** and **Tap / Hold 3s / Slide** with one-tap chips:

| Pattern | Example | Result |
|---|---|---|
| Relative offset | `Check oven in 25m` | Fires 25 minutes from now |
| Named day + time | `Call Alex tomorrow 4:15pm` | Schedules for tomorrow at 4:15 PM |
| Weekday / interval repeat | `Standup every weekday 9:30am` | Repeats Mon–Fri at 9:30 AM |
| Hourly / minute repeat | `Drink water every 2h` | Repeats every 2 hours |
| ISO date & keywords | `Rent due 2026-12-31 noon` | Schedules Dec 31, 2026 at 12:00 PM |

### Device Calendar & `.ics` Feed Sync
- **Local Calendars:** `DeviceCalendarReader` mirrors selected Android `CalendarContract` calendars.
- **`.ics` Subscriptions & Files:** `IcsParser` + `IcsSyncWorker` (`WorkManager`) import local `.ics` files and periodically sync remote `https://` / `webcal://` feeds including `RRULE` recurrences, per-calendar urgency, and configurable lead times (`At start`, `5m`, or `15m` before).

---

## Permissions Explained

| Permission | Purpose | Required? |
|---|---|---|
| `POST_NOTIFICATIONS` | Show reminder & foreground alarm notifications on Android 13+ | Recommended |
| `SCHEDULE_EXACT_ALARM` | Fire reminders at exact second without Doze delay | Required for exact timing |
| `USE_FULL_SCREEN_INTENT` | Launch `FullScreenAlertActivity` directly over lock screen | Required for takeovers |
| `SYSTEM_ALERT_WINDOW` | Optional overlay assist while device is unlocked | Optional |
| `READ_CALENDAR` | Mirror events from local Android calendars | Optional (Calendar Sync) |
| `INTERNET` | Fetch subscribed `.ics` URL feeds in `IcsSyncWorker` | Optional (Remote `.ics`) |

Core reminders, SQLite persistence, Quick-Add parsing, and alarms operate **100% offline**; `INTERNET` is only used if you subscribe to a remote `.ics` feed.

---

## Project Architecture & Tech Stack

- **Language & UI:** Kotlin `2.3.20`, Jetpack Compose Material 3 (`2026.03.01` BOM), Navigation 3 (`1.0.1`), `kotlinx-serialization-json` (`1.8.1`).
- **Build & SDK:** AGP `9.0.1`, `minSdk = 26` (Android 8.0), `compileSdk = 36`, `targetSdk = 36`, JVM 17 target (requires JDK 17/21 to build).
- **Local Storage:** WAL-mode SQLite (`ReminderDatabaseHelper`, `SqliteReminderRepository`) + `SharedPreferences` (`ThemePreferences`).
- **Background & Scheduling:** `AlarmManager`, Foreground `Service`, `BroadcastReceiver`, `WorkManager` (`2.10.1`).

```text
├── .github/workflows/release.yml      # Builds, tests & attaches APK on v* tags
├── gradle/libs.versions.toml          # Version catalog
└── app/src/
    ├── main/
    │   ├── AndroidManifest.xml
    │   ├── kotlin/com/fullscreenreminders/
    │   │   ├── AppContainer.kt        # Manual singleton wiring
    │   │   ├── MainActivity.kt        # Edge-to-edge themed entry host
    │   │   ├── Navigation.kt          # Navigation 3 routes
    │   │   ├── alarm/                 # AlarmScheduler, AudioService & Receivers
    │   │   ├── alert/                 # FullScreenAlertActivity + Flux Clock UI
    │   │   ├── data/                  # SQLite WAL database & ThemePreferences
    │   │   ├── domain/                # Models, NLP parser, RRULE & .ics parsers
    │   │   ├── sync/                  # DeviceCalendarReader & WorkManager ICS sync
    │   │   └── ui/                    # Main, Editor Sheet, Settings & Calendar Sync
    │   └── res/
    │       ├── drawable/              # Adaptive Option 3 icon (foreground/background)
    │       └── font/                  # Bundled six_caps.ttf & plus_jakarta_extrabold.ttf
    └── test/kotlin/com/fullscreenreminders/
        ├── domain/                    # NaturalLanguageParser & Recurrence/ICS tests
        └── ui/theme/                  # Theme tokens & clock style default tests
```

---

## Building from Source

### Prerequisites
- JDK 21 (recommended) or JDK 17
- Android SDK Platform 36

### Commands
```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK (app/build/outputs/apk/debug/app-debug.apk)
./gradlew assembleDebug

# Build signed release APK (app/build/outputs/apk/release/app-release.apk)
./gradlew assembleRelease

# Install debug build onto connected device/emulator
./gradlew installDebug
```

> **Note on Release Signing:** `buildTypes.release` currently signs with the default debug keystore in `app/build.gradle.kts` so sideloaded releases upgrade existing installs without signature conflicts. Swap in your own upload/release keystore before Play Store distribution.

### Automated GitHub Releases
Pushing any `v*` tag triggers [`.github/workflows/release.yml`](.github/workflows/release.yml), which runs `./gradlew testDebugUnitTest assembleRelease` on `ubuntu-latest` and publishes `MonoCue-<tag>.apk` to GitHub Releases.
