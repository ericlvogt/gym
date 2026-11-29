---
id: 11
title: Get Eric's phone ready for a sideloaded app
parent: map
labels: [wayfinder:task]
status: closed
assignee:
blocked_by: []
---

## Question

HITL. The build needs a few facts and settings from Eric's phone. The browser reports "Android 10" for every phone, so the real version is unknown.

- [x] Phone model, and Android version: Settings → About phone. **Pixel 8 Pro, Android 17** (2026-11-29). (Unsourced: Pixels are thought to lack the aggressive battery savers of some brands.)
- [x] Turn on Developer options: tap Build number 7 times. Done 2026-11-29.
- [x] Choose how to install: **wireless debugging, turned on 2026-11-29.** Paired with this PC on 2026-11-29. The option was wireless debugging (recommended by the research: a one-time pairing, then installs over Wi-Fi) or USB debugging with a cable to this PC.
- ~~Allow installing unknown apps~~: not needed if installing through `adb`, which also skips Google's developer verification.

Record the answers here. [How can Claude build and install a personal Android app on Eric's phone?](09-android-app-feasibility.md) may refine this list.

## Resolution

The phone is ready for a sideloaded app.
- **Phone:** Pixel 8 Pro (`husky`), Android 17, with Developer options and wireless debugging on.
- **adb:** platform-tools are installed at `%LOCALAPPDATA%\Android\Sdk\platform-tools`. The phone is paired over Wi-Fi and shows up in `adb devices` (connection discovered by mDNS).
- **No unknown-apps permission is needed,** because installs go through adb.
- **Not yet installed for the build:** JDK 17 and the rest of the SDK.
