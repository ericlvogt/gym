---
id: 16
title: Build and install workout mode v1
parent: map
labels: [wayfinder:task]
status: open
assignee: claude
blocked_by: [05, 09, 10, 11, 12, 13, 14, 15]
---

## Question

AFK build, then HITL at the gym. Build the first release of the Android app: **workout mode for the main Workout's 3 Days**. Install it on Eric's Pixel 8 Pro over wireless adb.

Everything it needs is decided:
- **Stack and install:** [How can Claude build and install a personal Android app on Eric's phone?](09-android-app-feasibility.md). Kotlin + Jetpack Compose, one module, built from the command line, `adb install`. The release keystore is backed up.
- **Data:** [ADR 0002](../docs/adr/0002-the-app-holds-gym-data.md) and [docs/data-shape.md](../docs/data-shape.md).
  - `routine.json`, `history.json` and [tips.md](../tips.md) are bundled and loaded on first install.
  - Room storage on the phone.
  - An export to `Documents/gym` after each Session.
  - A "Share my logs" button.
  - Android backup on.
  - Routine updates accepted in the app.
- **Screens:** [How should workout mode look and behave?](05-workout-mode-prototype.md). The Superset board as it stood after Eric's comments: one Exercise with an A/B switch, load and Setup first, editable Setup, inline notes and cues, Exercise notes, tap a name to do something else instead, the Superset strip, Swap before starting, Up / Could up with Next, and End workout.
- **Timer:** the map's timer notes.
  - A foreground service.
  - Cues at 1:30 and 0:00.
  - The kalimba cue rings 2 and 3 times, ducks YouTube Music, and vibrates.
  - A lock-screen countdown that is promoted to a Live Update on Android 17.
- **Colour:** periwinkle `#8F99FB`, as the map's Notes give it.

**Not in v1:**
- Progress and history views ([How should progress and history look?](06-progress-views-prototype.md) is sidelined).
- The Tarik Workout.
- Suggested Calls.

**Acceptance:**
1. **On the bench:** the research's four phone checks: YouTube Music ducks rather than pauses; cues stay on time under forced Doze; the Live Update shows the countdown; nothing breaks with Android 17 audio hardening on.
2. **At the gym:** Eric does a real Session start to finish with the screen locked between sets, and the export lands in `Documents/gym`.

## Progress

- **2026-11-29, built:** the app is in [android/](../android/). It is Kotlin + Compose, built with `android\gradlew.bat assembleDebug` (JDK 17 at `%LOCALAPPDATA%\Programs`, SDK at `%LOCALAPPDATA%\Android\Sdk`, compileSdk 37 because Compose requires it, targetSdk 36).
  - **Storage:** one JSON file in app storage, in the shape of [docs/data-shape.md](../docs/data-shape.md), written atomically after every logged set. This replaces Room: the data is small and already JSON, and the export is the same file.
  - **Cues:** [android/tools/make_cues.py](../android/tools/make_cues.py) makes `cue_first.wav` (kalimba ×2) and `cue_second.wav` (×3).
  - **Signing:** v1 is a debug build signed with `~/.android/debug.keystore`. Back that file up; updates need the same key.
  - **Not in v1 yet:** restoring a half-done Session's screen after the app is killed (its sets are already saved), and Tarik.
- **Next:** install over wireless adb, then the four bench checks and a real gym Session.
- **2026-11-29, installed** on the Pixel 8 Pro over wireless adb. It launches without errors, and notifications and promoted notifications are both granted. A **Practice** mode (nothing saved, optional 0:20 rest) was added so Eric can test without logging. The wireless adb connect port changes each time debugging is turned on, and mDNS discovery didn't find it, so Eric reads the IP:port off the Wireless debugging screen.
