---
id: 09
title: How can Claude build and install a personal Android app on Eric's phone?
parent: map
labels: [wayfinder:research]
status: closed
assignee: claude
blocked_by: []
---

## Question

Eric wants a native Android app, for his phone only, that runs workout mode. Use high-trust sources only, such as Android developer docs and official tool docs. Answer:

1. **Toolchain from this Windows 11 machine:**
   - What does Claude Code need installed to build an APK: JDK, Android SDK command-line tools, Gradle?
   - Which stack is simplest for Claude to write and maintain: Kotlin with Jetpack Compose, Flutter, React Native, or Capacitor wrapping a web page? Weigh how well each handles the timer needs in point 2.
2. **The timer with the screen locked:**
   - A foreground service, or exact alarms, so cues fire at 1:30 and 0:00 with the screen locked.
   - A lock-screen notification showing the time to go: a countdown `Chronometer` in an ongoing notification, or Android's newer live or progress notifications.
   - Ducking YouTube Music while a cue plays (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`), and playing a short custom sound (the kalimba cue, generated or bundled).
   - Vibration as a second cue.
   - Permissions and Android-version limits on each: POST_NOTIFICATIONS, foreground service types, SCHEDULE_EXACT_ALARM, and battery optimisation.
3. **Installing it without the Play Store:**
   - Sideloading an APK, signing, and updating it later.
   - Enabling installs from unknown sources, or using `adb` over USB or Wi-Fi.
4. **Where data could live:**
   - On-phone storage (Room or SQLite) plus an export to the repo.
   - Whether an Android app can read or write a Claude artifact's `db` at all. Is there a public API, or only the page runtime?
   - A WebView wrapping the existing artifact: does claude.ai sign-in work inside one, and does it inherit the same locked-screen limits?

**Output:** facts and trade-offs for [What does the Android app own, and where do the logs live?](10-app-scope.md), not decisions.

Findings: branch `research/android-app`, in `gym/research/android-app.md` (commit 53f3467). Written for the Pixel 8 Pro on Android 17 (API 37). Nothing was tested on the phone.

## Resolution

1. **Toolchain:**
   - No Android Studio is needed: JDK 17, the SDK command-line tools (platform-tools, platform 36, build-tools 36) and a Gradle wrapper. Build with `gradlew assembleDebug`.
   - Flutter and Capacitor need Android Studio. Flutter, React Native and Capacitor would all need native Kotlin or plugins for the timer anyway.
2. **The locked-screen timer is doable:**
   - **Running:** a `specialUse` or `health` foreground service, started when Eric taps Start, with a partial wake lock. Cues are timed from `elapsedRealtime`.
   - **Android 17 audio rule:** it only allows background audio from a foreground service that isn't `shortService`, and when targeting API 37 that service must have been started while the app was visible.
   - **Exact alarms don't fit:** in Doze they're capped at about one every 9 minutes.
   - **Lock screen:** an ongoing public notification with a countdown chronometer. On Android 17 it can become a Live Update with a status-bar countdown chip (`POST_PROMOTED_NOTIFICATIONS`, a normal permission, so a sideloaded app can use it).
   - **Cues:** bundled OGG files through `SoundPool`, looped to ring 2 or 3 times, with `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` so YouTube Music should dip. `USAGE_ALARM` plays through Do Not Disturb on the alarm volume.
   - **Vibration:** granted at install, and a waveform can pulse 2 or 3 times.
   - **Permissions:** Eric allows notifications once. A battery-optimisation exemption is optional.
3. **Install:**
   - A release keystore that is backed up, because updates need the same key.
   - `adb install` over USB, or wireless debugging after a one-time pairing.
   - Google's developer-verification rules don't apply to adb installs, now or after 2027.
4. **Data:**
   - Room/SQLite on the phone works, exported as JSON through the save picker or `adb pull`.
   - **The artifact's `db` has no public API for a native app.** Only the page in claude.ai and Claude's own tools can reach it, so Claude on the PC could act as a bridge.
   - **A WebView wrapper fails:** Google sign-in is blocked in WebViews, and the page still wouldn't get the timer powers.

**Recommended stack (a proposal):** Kotlin + Jetpack Compose in one module, built from the command line and installed over wireless adb.

**To check on the phone:**
- Does YouTube Music duck rather than pause?
- Do cues stay on time under Doze?
- Does the Live Update chip show the countdown?
- Does anything fail with Android 17's audio hardening on?

Decisions go to [What does the Android app own, and where do the logs live?](10-app-scope.md).
