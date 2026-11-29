---
id: 09
title: How can Claude build and install a personal Android app on Eric's phone?
parent: map
labels: [wayfinder:research]
status: open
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
