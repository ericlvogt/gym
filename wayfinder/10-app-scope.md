---
id: 10
title: What does the Android app own, and where do the logs live?
parent: map
labels: [wayfinder:grilling]
status: closed
assignee: claude
blocked_by: [09]
---

## Question

With a native app now the destination, what does the app do, and where do the routine and logs live? Candidates:
- **The app does everything.** Routine, logs and history are stored on the phone, with an occasional backup export to this repo.
- **The app is only the timer.** Logging stays in the Claude artifact, and Eric switches between the two.
- **The app wraps the artifact.** A native timer service, with the artifact shown inside the app.

**Also decide:**
- The tech stack, from the research in [How can Claude build and install a personal Android app on Eric's phone?](09-android-app-feasibility.md).
- How Claude gets the data back for progression and routine work.
- Whether [ADR 0001](../docs/adr/0001-artifact-holds-gym-data.md) is superseded.

## Resolution

Eric decided, in [ADR 0002](../docs/adr/0002-the-app-holds-gym-data.md):
- **The app does everything,** stored on the phone: the routine, Sessions, Sets, Calls and history. The phone's copy is the master.
- **The repo holds the defaults:**
  - `routine.json` is the default routine the app is built with and loads on first install.
  - `routine-v2.md` stays as the readable write-up.
  - `history.json` is the old text log, converted once and reviewed by Eric, and imported on first install. History follows each Exercise; face pulls and Russian twists are archived Exercises.
- **Routine changes:**
  - Small edits happen in the app.
  - Bigger ones usually come from a Claude session on the laptop. They update `routine.json` and are sent to the phone over wireless adb, or shared to the app from a phone chat as a file.
  - The app shows what's changing and Eric taps Accept. Nothing on the phone holds a GitHub or claude.ai link.
- **Exports:**
  - After each Session the app writes an export to `Documents/gym`.
  - Claude copies it into the repo over wireless adb when needed.
  - A "Share my logs" button attaches it to a phone chat.
  - Android backup to Eric's Google account is on.
- **Stack:** Kotlin + Jetpack Compose, one module, built from the command line and installed over wireless adb.
- **Office:** the same app, as a separate Workout. It has no fixed weekly routine: its Days are done whenever, with no weekly target or streak. The rest is decided later.
- **The Gym Phone Check artifact is retired.** ADR 0001 is superseded.

New tickets: [What shape do routine.json, history.json and the export share?](12-data-shape.md), [Write routine.json from routine v2](13-routine-json.md) and [Convert the old log to history.json](14-history-json.md).
