# Winter Chime — Design & Architecture Notes

> Repo-native context for continuing development across machines (Windows / macOS) and fresh AI sessions.

---

## 1. Core Product Principles & Moats
- **100% Offline & Zero Tracking:** Never add `android.permission.INTERNET`, analytics, crash SDKs, or cloud sync. All state lives locally in Jetpack `Preferences` DataStore (`winter_chime_prefs` in `ChimePreferences.kt`).
- **Zero-Polling Battery Efficiency:** Scheduling uses `AlarmManager.setExactAndAllowWhileIdle` (falling back to `setAndAllowWhileIdle` if exact alarm permission is not granted). Never add background polling services or periodic `WorkManager` jobs.
- **Audio Ergonomics:** Synthesized 16-bit PCM tones (`ChimePlayer.kt`) routed via `USAGE_NOTIFICATION` + `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`, abandoning audio focus immediately after playback so music/podcasts duck gently instead of pausing.
- **Visual Restraint:** True `#000000` OLED black in Dark mode (even with Android 12+ Material You Dynamic Color enabled), Warm Winter Pastel fallback (`Theme.kt`), and a single glanceable screen without clutter.

---

## 2. Architecture & Key Decisions (v1.0 → v1.1.0)

### Scheduling & Timing (`ChimeScheduler.kt`, `BootReceiver.kt`)
- **Pure Trigger Calculation:** `ChimeScheduler.computeNextTrigger(now: ZonedDateTime, settings: ChimeSettings)` returns `TriggerPlan(triggerAtMs, isQuietSleeping)` deterministically at schedule time (unit-tested in `ChimeSchedulerTest.kt`).
- **`From Now` vs `With Clock` (`alignToClock`):**
  - Defaults to **`From Now`** (`alignToClock = false`) so chimes count from the moment **Start Chimes** is tapped.
  - **`With Clock`** (`alignToClock = true`) works for **all** intervals (`1m` to `23h 59m`) by anchoring to **`00:00` (midnight)** via `nextMidnightAnchoredSlot()`. If the next boundary is `< 60s` away, it skips to the following slot; slots past `24:00` reset cleanly at `00:00` the next day.
  - An in-app **`How timing works ⓘ`** link below the toggle opens an `AlertDialog` explaining both modes.
- **Quiet Hours (`quietHoursEnabled`, default `22:00 – 08:00`):**
  - Supports both same-day windows and overnight wrap-around.
  - If the candidate trigger falls inside Quiet Hours, `computeNextTrigger` fast-forwards directly to `quietEnd` (snapping to the next `00:00`-anchored slot if `With Clock` is active) and sets `isQuietSleeping = true`.
  - Lockscreen chronometer notification updates to `"Quiet Hours · Sleeping"` / `"Next chime at <time>"`.
- **Reboot & Timezone Resilience:** `BootReceiver` listens for `BOOT_COMPLETED`, `TIME_SET`, and `TIMEZONE_CHANGED` to recalculate and reschedule active chimes.

### Feedback & Audio (`ChimePlayer.kt`, `ChimeReceiver.kt`, `AndroidManifest.xml`)
- **`OutputMode`:** `SOUND`, `SOUND_AND_HAPTIC` (`"Sound + Vibrate"`), and `HAPTIC_ONLY` (`"Vibrate Only"`).
- Uses `android.permission.VIBRATE` (normal install-time permission) with a gentle double-pulse `VibrationEffect.createWaveform`.
- `"Sound + Vibrate"` pill uses proportional row weight (`1.35f`) and `labelMedium` single-line text so the full label fits cleanly.

### Custom Interval Rules & UI Polish (`ChimeScreen.kt`, `MainActivity.kt`)
- **Max Cap:** `23h 59m` (`1..1439` minutes) enforced in both `ChimePreferences` and the UI stepper (`Hours 0–23`, `Minutes 1–59` when `Hours == 0`, `0–59` when `Hours > 0`).
- **Hybrid Stepper:** `−` / `+` buttons on Minutes snap cleanly to multiples of `5` (`1 → 5 → 10 → … → 55 → 59`), while tapping the number opens a `BasicTextField` with `KeyboardType.Number` for exact single-minute input (e.g., `37`).
- **Edge-to-Edge & System Bars:**
  - `ChimeScreen` relies solely on `Scaffold`'s `innerPadding` (removed duplicate `.safeDrawingPadding()`).
  - `MainActivity` syncs `enableEdgeToEdge(statusBarStyle, navigationBarStyle)` inside `DisposableEffect(isDark)` so manual `Dark` / `Light` overrides update status bar icons and the 3-button nav bar immediately.

---

## 3. Build, Release & Cross-Machine Notes
- **Toolchain:** Android Studio (Rabbit 3 / AGP `8.7.3`, Gradle `8.9`, `compileSdk 35`, `minSdk 26`, `targetSdk 35`). Keep Gradle JDK on **JDK 17 or JDK 21**.
- **Signing Keystore:** Release APKs (`v1.1.0+`) are signed with `winterchime-release.jks` (alias `winterchime`) stored **outside** the Git repo and backed up privately on Google Drive. Copy this `.jks` file to any new machine (e.g., MacBook Neo) to ship updates over existing installs.
- **GitHub Pages:** `docs/index.html` and `docs/screenshots/{pastel-modes,wallpaper-modes}.png` power `https://silentman04.github.io/Winter_Chime/`, linked from the central portfolio hub at `https://silentman04.github.io/`.

---

## 4. Next Candidates (Post-v1.1.0)
- **Quick Settings Tile (`TileService`):** One-swipe Pause/Resume from Android's Quick Settings shade calling `ChimeScheduler.scheduleNext()` / `ChimeScheduler.cancel()`.
- **Distribution:** Add `fastlane/metadata/android/en-US/` for **IzzyOnDroid / F-Droid** indexing and an **Obtainium** install badge in `README.md` and `docs/index.html`.
