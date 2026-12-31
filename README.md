# Winter Chime

A minimal, battery-optimized Android application that plays gentle, customizable interval chimes—designed with a warm winter pastel palette, true OLED black dark mode, and Material 3 Dynamic Color.

> Built with **Google Antigravity**.

---

## Privacy & Safety

- **100% Offline & Privacy-Friendly:** Winter Chime does **not** request the `INTERNET` permission. It cannot send data off your device.
- **Zero Tracking:** No analytics, no crash-reporting SDKs, no ads, and no background data collection.
- **Local-Only Storage:** Your selected interval, chime sound, and theme preferences are stored locally on your device using Jetpack DataStore.

---

## Features

- **Flexible Intervals:** One-tap presets for **20m**, **30m**, and **1h**, plus a **Custom** `0–23h 59m` stepper with direct numeric keyboard input.
- **From Now & With Clock Timing:** Start chimes relative to **From Now** or aligned **With Clock** (anchored to `12:00 am` / `00:00`), with an in-app **How timing works** guide.
- **Quiet Hours:** Configurable silent window (e.g. `10:00 pm – 8:00 am`) resolved deterministically with zero background polling, showing a `"Quiet Hours · Sleeping"` countdown on the lockscreen.
- **Sound & Haptic Feedback:** Choose **Sound**, **Sound + Vibrate**, or **Vibrate Only** (gentle double-pulse waveform) alongside three synthesized 16-bit PCM tones (**Warm Bell**, **Soft Marimba**, and **Winter Frost**) with instant preview.
- **Non-Intrusive Audio:** Plays via `USAGE_NOTIFICATION` with transient audio ducking (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`), so music or podcasts gently duck instead of pausing.
- **Material 3 & Winter Pastel Theming:** Supports Android 12+ wallpaper-based **Dynamic Color** alongside a custom **Warm Winter Pastel** palette, with **Dark** (true `#000000` OLED black), **Light**, and **Auto** modes.
- **Battery-Optimized Scheduling:** Uses `AlarmManager` (`setExactAndAllowWhileIdle`) with zero background polling or foreground services, and automatically reschedules after device reboots.
- **Lockscreen Countdown:** Displays a silent, ongoing native chronometer countdown on the lockscreen and notification shade with a one-tap **Pause** action.

---

## Compatibility & Testing Disclaimer

- **Baseline:** `minSdk 26` (**Android 8.0 Oreo** and above) · `targetSdk 35` (Android 15).
- **Disclaimer:** This app has currently **only been tested on Android 17** (Google Pixel 9a). If you run it on an older version of Android (Android 8.0–16), feedback or bug reports via GitHub Issues are very welcome!

---

## Screenshots & Color Palette

### Warm Winter Pastel (Dark & Light)
![Warm Winter Pastel — Dark and Light Modes](docs/screenshots/pastel-modes.png)

| Role | OLED Dark ("Winter Night") | Warm Light ("Winter Morning") |
| --- | --- | --- |
| **Canvas / Background** | `#000000` (True OLED Black) | `#FAF6F0` (Warm Oat) |
| **Card / Surface** | `#161311` (Warm Charcoal) | `#F1E9DE` (Soft Linen) |
| **Primary Accent** | `#F4B896` (Mulled Apricot) | `#C97355` (Spiced Cinnamon) |
| **Secondary Accent** | `#A8C3A4` (Soft Pine) | `#6B8F71` (Frosted Pine) |
| **Primary Text** | `#F5EFEA` (Warm Snow) | `#2C241E` (Espresso) |

### Wallpaper Dynamic Color (Android 12+ Material You — Dark & Light)
![Wallpaper Dynamic Color — Dark and Light Modes](docs/screenshots/wallpaper-modes.png)

*(Interactive HTML mockups are also archived in [`docs/`](docs/) for local viewing.)*

---

## Download & Install (APK)

Pre-built APKs can be downloaded from the **GitHub Releases** page of this repository:
1. Download the `.apk` file from the latest Release.
2. (Optional) Verify the file's **SHA-256 checksum** against the checksum listed in the release notes.
3. Open the `.apk` on your Android device (allow installing from your browser/files app if prompted).
4. Grant **Notifications** and **Exact Alarms** permissions when prompted so chimes ring reliably in the background and appear on your lockscreen.

---

## Build From Source

### Requirements
- **Android Studio** (Koala / Ladybug / Rabbit or newer)
- **JDK 17 or JDK 21** (e.g., Eclipse Temurin JDK 21) — *Note: Gradle 8.9 does not support JDK 25+, so ensure Android Studio's Gradle JDK is set to 17 or 21.*
- **Android SDK:** `compileSdk 35` (`android-35`), `build-tools 36.0.0` (or `35.0.0`)
- **Gradle:** `8.9` (included via `./gradlew`)

### Steps
1. Clone the repository:
   ```bash
   git clone https://github.com/silentman04/Winter_Chime.git
   cd Winter_Chime
   ```
2. **In Android Studio:** Open the `chimeApp` folder, ensure **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK** is set to **JDK 17 or 21**, and click **Run ▶**.
3. **Or via Command Line:**
   ```bash
   # Debug APK (output: app/build/outputs/apk/debug/app-debug.apk)
   ./gradlew assembleDebug

   # Minified & shrunk Release APK (output: app/build/outputs/apk/release/app-release-unsigned.apk)
   ./gradlew assembleRelease

   # Run Android Lint checks
   ./gradlew lintDebug
   ```

---

## Verifying App Security

Users who want extra assurance before installing can verify the app in three ways:
1. **Inspect `AndroidManifest.xml`:** Confirm that only `SCHEDULE_EXACT_ALARM`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, and `VIBRATE` are declared—no `INTERNET`, location, contacts, or storage permissions.
2. **Build from Source:** All Kotlin source files are open and self-contained (`app/src/main/java/com/manuv/winterchime/`), with no obfuscated third-party binaries.
3. **Verify APK Checksum:** Compare the SHA-256 hash of the downloaded APK against the published release hash.
