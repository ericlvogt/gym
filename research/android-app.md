# A personal Android app for workout mode: research

Date: 2026-11-29 · Ticket: [09 How can Claude build and install a personal Android app on Eric's phone?](../wayfinder/09-android-app-feasibility.md) · Feeds: [10 What does the Android app own, and where do the logs live?](../wayfinder/10-app-scope.md)

Target phone: **Google Pixel 8 Pro on Android 17 (API level 37)**, sideloaded, never on the Play Store. Builder: Claude Code on a Windows 11 PC.

This file gives facts and trade-offs, not decisions. Each claim links its source. Where a claim comes from Android source (AOSP), the link points at the file on `android.googlesource.com` (main branch, read 2026-11-29). Lines marked **(inference)** are my reading, not a quote.

Background: an earlier test found that a claude.ai artifact page, in both the Claude Android app and Chrome, stops cueing once the screen locks and cannot duck YouTube Music. See [artifact-on-phone.md](artifact-on-phone.md) on branch `research/artifact-on-phone`.

---

## 1. Toolchain on Windows 11

### What to install (no Android Studio)

| Piece | What the docs say | Source |
|---|---|---|
| **JDK 17** | Android Gradle plugin (AGP) 9.5, the current release, needs JDK 17 (minimum and default). | [AGP 9.5 release notes](https://developer.android.com/build/releases/gradle-plugin) |
| **Gradle 9.6.0** (through the wrapper) | AGP 9.5 needs Gradle 9.6.0 or later. You run builds with the wrapper (`gradlew.bat` on Windows, `./gradlew` in PowerShell). | [AGP 9.5](https://developer.android.com/build/releases/gradle-plugin), [Build from the command line](https://developer.android.com/build/building-cmdline) |
| **Android SDK Command-Line Tools** | Download the "command line tools only" package and unzip it to `android_sdk/cmdline-tools/latest/`, keeping `bin`, `lib`, `NOTICE.txt` and `source.properties` inside. | [sdkmanager](https://developer.android.com/tools/sdkmanager) |
| **SDK packages** | `sdkmanager "platform-tools" "platforms;android-36"`, plus `"build-tools;36.0.0"`. Accept licences with `sdkmanager --licenses`. AGP 9.5's default Build Tools are 36.0.0, and it supports up to API 37 (Android 17). | [sdkmanager](https://developer.android.com/tools/sdkmanager), [AGP 9.5](https://developer.android.com/build/releases/gradle-plugin) |
| **adb** | Comes in the Platform Tools package (`android_sdk/platform-tools/`). | [adb](https://developer.android.com/tools/adb) |

Notes:
- The `sdkmanager` page now says "The `sdkmanager` tool is deprecated" and points to the **Android CLI** (`android sdk install|list|update|remove`) ([sdkmanager](https://developer.android.com/tools/sdkmanager)).
- **Android CLI for agents.** Google offers an `android` CLI with commands such as `android create`, `android sdk install`, `android build`, `android install` and `android run`. It ships as a plugin for "Antigravity, Claude Code, and OpenAI's Codex" that adds an `android-cli` skill. The page does not say whether Windows is supported or whether the tool is preview or stable ([Android CLI](https://developer.android.com/tools/agents)). Not tried here.
- The Gradle wrapper files (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`) have to come from somewhere the first time: a project template, `android create`, or a one-off Gradle install running `gradle wrapper`. **(inference)**
- Build commands: `gradlew assembleDebug` writes `app/build/outputs/apk/debug/app-debug.apk`, already signed with the debug key. `gradlew installDebug` builds and installs it on a connected device ([Build from the command line](https://developer.android.com/build/building-cmdline)).

### Stack options against the timer needs

The timer in point 2 needs a **foreground service**, an **ongoing notification with a countdown**, **audio focus with ducking**, a **custom sound** and **vibration**. These are all Android framework APIs, so how easy each stack is mostly comes down to how much Kotlin you end up writing anyway.

| Stack | Build without Android Studio? | Timer needs | Sources |
|---|---|---|---|
| **Kotlin + Jetpack Compose** | Yes. JDK, command-line tools and Gradle are enough. | Every API in point 2 is called directly, with no bridge. Compose is "Android's recommended modern toolkit for building native UI". One language and one build system. | [Compose](https://developer.android.com/compose) |
| **Flutter** | The Android setup guide tells you to "install and set up the latest stable version of Android Studio" and to install the SDK components through it. | The Flutter background-processes page covers isolates and a community WorkManager plugin. It offers no first-party foreground-service, notification or audio-focus API, so you need pub.dev plugins or your own platform-channel Kotlin. | [Flutter Android setup](https://docs.flutter.dev/platform-integration/android/setup), [Background processes](https://docs.flutter.dev/packages-and-plugins/background-processes) |
| **React Native** | The manual setup asks for Node 22.11+, JDK 17 and Android Studio for the SDK. It says a framework such as Expo avoids that setup. | Headless JS "does still require some native code": you subclass `HeadlessJsTaskService` in Java or Kotlin. After a task finishes, React Native "will go into 'paused' mode". Foreground-service rules are left to the Android docs. | [RN environment](https://reactnative.dev/docs/set-up-your-environment?os=windows&platform=android), [Headless JS](https://reactnative.dev/docs/headless-js-android) |
| **Capacitor (web page in a WebView)** | Capacitor 8 needs Android Studio 2025.2.1 or later. | Background Runner runs JS outside the WebView, with repeats at least 15 minutes apart and tasks capped at 10 minutes. It cannot do second-level timing. Local Notifications can schedule exact alarms, but `allowWhileIdle` ones "can only fire once per 9 minutes, per app". For timing you'd need custom native plugins. | [Capacitor setup](https://capacitorjs.com/docs/getting-started/environment-setup), [Background Runner](https://capacitorjs.com/docs/apis/background-runner), [Local Notifications](https://capacitorjs.com/docs/apis/local-notifications) |

Trade-off **(inference)**: Flutter, React Native and Capacitor would all need hand-written Kotlin, or third-party plugins, for exactly the parts that broke in the web test: the locked-screen timer, ducking and vibration. That puts two languages and a bridge between Claude and the bug. Kotlin + Compose has the smallest surface, and it is the only option whose official docs show a build path with no Android Studio.

---

## 2. Rest timer with the screen locked

Behaviour wanted: a 2:00 countdown, a cue that rings twice at 1:30 left, a different cue that rings three times at 0:00, repeated over a 60–75 minute session.

### 2a. Foreground service vs exact alarms

**Foreground service (FGS) types (Android 14+ requires one):**
- Since Android 14 you must declare a type in the manifest, request that type's `FOREGROUND_SERVICE_*` permission and hold `FOREGROUND_SERVICE` ([FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types)).
- `shortService`: "about 3 minutes", no sticky restart, and it ANRs if it runs past its timeout ([FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types)). Android 17 also excludes it from background audio: audio needs "a foreground service that is not of type `SHORT_SERVICE`" ([Android 17 background audio](https://developer.android.com/about/versions/17/changes/bg-audio)). **Does not fit.**
- `specialUse`: needs `FOREGROUND_SERVICE_SPECIAL_USE` (protection level normal, so granted at install) and a `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" …/>` explaining the use. Only the Play Console reviews that text. No runtime prerequisite ([FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types), [Manifest.permission](https://developer.android.com/reference/android/Manifest.permission#FOREGROUND_SERVICE_SPECIAL_USE)).
- `health`: "Any long-running use cases to support apps in the fitness category such as exercise trackers." Needs `FOREGROUND_SERVICE_HEALTH` and either `HIGH_SAMPLING_RATE_SENSORS` declared in the manifest or a granted runtime permission such as `ACTIVITY_RECOGNITION` ([FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types)). The description fits a workout. The prerequisite is a small extra.
- `mediaPlayback`: "Continue audio or video playback from the background", with no runtime prerequisite. Android 17's guidance for apps that don't use media3 is to "manually start a `mediaPlayback` FGS" while in the foreground ([FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types), [bg-audio](https://developer.android.com/about/versions/17/changes/bg-audio)). The cue is short, intermittent audio, not continuous playback, so this type is a loose fit **(inference)**.
- No time limit is documented for `specialUse`, `health` or `mediaPlayback`. Only `shortService`, `dataSync` and `mediaProcessing` have timeouts ([FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types)).
- **Start it from the visible app.** Since Android 12, an app in the background "can't start foreground services", with a few exceptions ([Background start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)). Starting it when the user taps "Start workout" also gives it while-in-use (WIU) capability, which Android 17 needs for audio (below).

**Does an FGS keep running under Doze with the screen off?**
- Doze "ignores wake locks" and defers jobs and standard alarms ([Doze](https://developer.android.com/training/monitoring-device-state/doze-standby)).
- In AOSP, the Doze wake-lock block applies only to apps whose process state is worse than `PROCESS_STATE_BOUND_FOREGROUND_SERVICE`. A running FGS is `FOREGROUND_SERVICE` = 4, ahead of `BOUND_FOREGROUND_SERVICE` = 5, so **an FGS's partial wake lock is honoured during Doze** ([PowerManagerService.java `setWakeLockDisabledStateLocked`](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/services/core/java/com/android/server/power/PowerManagerService.java), [ProcessStateEnum.aidl](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/core/java/android/app/ProcessStateEnum.aidl)).
- App Standby does not mark an app idle while it "has a process currently in the foreground, either as an activity or foreground service" ([Doze & App Standby](https://developer.android.com/training/monitoring-device-state/doze-standby)).
- Clock pitfall: `Handler.postDelayed`/`postAtTime` "rely on system uptime and not real time" ([Alarms](https://developer.android.com/develop/background-work/services/alarms/schedule)). Uptime stops while the CPU is in deep sleep, so an in-process timer needs a `PARTIAL_WAKE_LOCK` held for the session. Compute the time left from `SystemClock.elapsedRealtime()`, not from tick counts **(inference)**.

**AlarmManager exact alarms:**
- `setExact()` is deferred in Doze. `setExactAndAllowWhileIdle()` fires during Doze, but "Neither `setAndAllowWhileIdle()` nor `setExactAndAllowWhileIdle()` can fire alarms more than once per nine minutes, per app" ([Doze](https://developer.android.com/training/monitoring-device-state/doze-standby)). The power-limits table says "While-idle alarms: Limited to 7 per hour" with the screen off and Doze on ([Power details](https://developer.android.com/topic/performance/power/power-details)). Cues every 30–90 s, about 50 an hour, **exceed that** once Doze is active.
- `setAlarmClock()`: "the system never adjusts their delivery time… leaves low-power modes if necessary". Doze: "The system exits Doze shortly before those alarms fire" ([Alarms](https://developer.android.com/develop/background-work/services/alarms/schedule), [Doze](https://developer.android.com/training/monitoring-device-state/doze-standby)). This is the most reliable alarm, but it is "highly visible to users", as an upcoming alarm clock in the system UI **(inference from the doc's wording)**, and the docs caution about battery cost.
- Permissions: `SCHEDULE_EXACT_ALARM` is "not pre-granted to fresh installs of apps targeting Android 13 (API level 33) and higher". The user grants it under Settings › Alarms & reminders and can revoke it, so check `canScheduleExactAlarms()`. `USE_EXACT_ALARM` (API 33+) is "Granted automatically" and "Cannot be revoked by the user", but is meant for apps whose *core* function is exact alarms. Only Play policy enforces that ([Alarms](https://developer.android.com/develop/background-work/services/alarms/schedule), [Manifest.permission USE_EXACT_ALARM](https://developer.android.com/reference/android/Manifest.permission#USE_EXACT_ALARM)). On a sideloaded app either one installs.
- An exact alarm also exempts the app from FGS background-start limits ("Your app invokes an exact alarm to complete an action that the user requests") ([Background start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)).

**Trade-off (inference):** an FGS started from the UI, holding a partial wake lock and scheduling cues against `elapsedRealtime`, is the documented-safe path for cues every minute or so: wake locks are honoured for FGS processes in Doze, and no alarm quota applies. Exact alarms, especially `setAlarmClock`, are a backstop if the process is killed. On their own they hit the 9-minute idle quota or show alarm-clock UI. Doze needs the phone stationary with the screen off ([Doze](https://developer.android.com/training/monitoring-device-state/doze-standby)), which can happen when the phone sits on a bench.

### 2b. Lock-screen countdown

- **Ongoing notification with a countdown chronometer:** `setUsesChronometer(true)` (API 16) shows `when` as a live timer, and `setChronometerCountDown(true)` (API 24) counts down to `when`. Set `setWhen(System.currentTimeMillis() + remainingMs)` ([Notification.Builder](https://developer.android.com/reference/android/app/Notification.Builder)). The system updates the display itself, so the app doesn't repost every second **(inference from "automatically updating display")**.
- `setOngoing(true)`: "Ongoing notifications cannot be dismissed by the user on locked devices" ([Notification.Builder](https://developer.android.com/reference/android/app/Notification.Builder#setOngoing(boolean))).
- `setVisibility(VISIBILITY_PUBLIC)`: "Show this notification in its entirety on all lockscreens". `VISIBILITY_PRIVATE` hides sensitive content on secure lock screens ([Notification](https://developer.android.com/reference/android/app/Notification#VISIBILITY_PUBLIC)). The user's own lock-screen notification setting still applies **(inference)**.
- `setOnlyAlertOnce(true)` stops updates from re-sounding ([Notification.Builder](https://developer.android.com/reference/android/app/Notification.Builder#setOnlyAlertOnce(boolean))). `setForegroundServiceBehavior(FOREGROUND_SERVICE_IMMEDIATE)` (API 31) stops the FGS notification from being delayed ([Notification.Builder](https://developer.android.com/reference/android/app/Notification.Builder#setForegroundServiceBehavior(int))).
- **Live Updates (promoted ongoing notifications), which apply to the Pixel on Android 17:**
  - Requirements: Standard, `BigTextStyle`, `CallStyle`, `ProgressStyle` or `MetricStyle`; `POST_PROMOTED_NOTIFICATIONS` in the manifest; `setRequestPromotedOngoing(true)`; ongoing; a `contentTitle`; no custom `RemoteViews`; not a group summary; not colorized; channel not `IMPORTANCE_MIN` ([Live Updates](https://developer.android.com/develop/ui/views/notifications/live-update)).
  - `POST_PROMOTED_NOTIFICATIONS` was added in "version 36.1" (Android 16 QPR2), protection level `normal|appops`, required "in addition to (not instead of)" `POST_NOTIFICATIONS` ([Manifest.permission](https://developer.android.com/reference/android/Manifest.permission#POST_PROMOTED_NOTIFICATIONS)). A normal permission is granted at install. Nothing in the docs ties it to Play distribution, so **a sideloaded app can use it**. The user can turn promotion off per app: check `NotificationManager.canPostPromotedNotifications()` and send them to `Settings.ACTION_MANAGE_APP_PROMOTED_NOTIFICATIONS` ([Live Updates](https://developer.android.com/develop/ui/views/notifications/live-update)). "OEMs can enforce additional criteria." On a Pixel that means Google's own rules.
  - Promoted notifications appear "at the top of the notification drawer and the lock screen, and as a chip in the status bar". The chip shows a countdown when the notification uses the chronometer ("The Chronometer timer is shown in the chip as long as it is positive"), or short text via `setShortCriticalText` (API 36, about 7 characters) ([Live Updates](https://developer.android.com/develop/ui/views/notifications/live-update), [Notification.Builder#setShortCriticalText](https://developer.android.com/reference/android/app/Notification.Builder#setShortCriticalText(java.lang.String))).
  - The usage guidance names "starting a workout" as a user-initiated example ([Live Updates](https://developer.android.com/develop/ui/views/notifications/live-update)).
- **`Notification.ProgressStyle`** (Android 16) adds segments and points for start-to-end journeys ([Progress-centric notifications](https://developer.android.com/develop/ui/views/notifications/progress-centric)). It could draw the 2:00 rest as a bar with a point at 1:30, or the session's sets as segments. The documented examples are rideshare and delivery. None is a timer.

### 2c. Cue sound while YouTube Music keeps playing

**Audio focus and ducking:**
- If app A (YouTube Music) holds focus and app B requests `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`, "the audio system ducks all the active players of the first app while the second app has focus. When the second app abandons focus, it unducks them." This holds only if A did not set `setWillPauseWhenDucked(true)` and isn't playing `CONTENT_TYPE_SPEECH` ([Audio focus](https://developer.android.com/media/optimize/audio-focus)). Whether YouTube Music opts out can't be checked from the docs. Test it on the phone.
- "Automatic ducking also occurs when an audio notification grabs the focus from a playing app" ([Audio focus](https://developer.android.com/media/optimize/audio-focus)).
- Call `abandonAudioFocusRequest()` with the same `AudioFocusRequest` after each cue ([Audio focus](https://developer.android.com/media/optimize/audio-focus)).
- **Android 15+ rule:** an app targeting API 35+ "cannot request audio focus unless it's the top app or running a foreground service" ([Audio focus](https://developer.android.com/media/optimize/audio-focus)).
- **Android 17 background audio hardening (applies to this phone):**
  - For all apps on Android 17, background playback, focus and volume calls need "a visible activity" or "a foreground service that is not of type `SHORT_SERVICE`".
  - Apps that *target* API 37 also need that FGS to have WIU capability, which it gets when "started in response to a user-initiated operation or while the app is visible". That requirement is waived for apps holding the exact-alarm permission that play `USAGE_ALARM` audio.
  - When these rules aren't met, playback "fail[s] silently" and focus returns `AUDIOFOCUS_REQUEST_FAILED`. Test with `adb shell cmd audio set-enable-hardening throw` and look for `AudioHardening` in `adb dumpsys audio` ([Android 17 background audio](https://developer.android.com/about/versions/17/changes/bg-audio), [Android 17 changes, all apps](https://developer.android.com/about/versions/17/behavior-changes-all)).
  - An FGS started from the "Start workout" tap meets every one of these rules.

**`AudioAttributes` usage: stream and Do Not Disturb (DND)**

| Usage | Meaning (reference) | Legacy stream / volume slider | DND behaviour (AOSP) |
|---|---|---|---|
| `USAGE_ASSISTANCE_SONIFICATION` | "sonification, such as with user interface sounds" | `STREAM_SYSTEM` | Muted in "Alarms only", and in Priority mode unless "system" sounds are allowed (default `allowSystem = false`) |
| `USAGE_NOTIFICATION` / `USAGE_NOTIFICATION_EVENT` | "notification" / "to attract the user's attention, such as a reminder" | `STREAM_NOTIFICATION` | Muted whenever DND is on (`muteNotifications = zenOn`) |
| `USAGE_ALARM` | "an alarm (e.g. wake-up alarm)" | `STREAM_ALARM` (own volume slider, separate from media) | Allowed by default in Priority mode (`DEFAULT_ALLOW_ALARMS = true`). Muted only in total silence or if the user turns alarms off |
| `USAGE_MEDIA` | media | `STREAM_MUSIC` (same slider as YouTube Music) | Allowed by default (`DEFAULT_ALLOW_MEDIA = true`) |

Sources: [AudioAttributes](https://developer.android.com/reference/android/media/AudioAttributes). Stream mapping from [AOSP Audio attributes](https://source.android.com/docs/core/audio/attributes), which warns "the framework does not enforce or guarantee this mapping". DND from [ZenModeHelper.java](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/services/core/java/com/android/server/notification/ZenModeHelper.java) (`applyRestrictions` loop) and [ZenModeConfig.java](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/core/java/android/service/notification/ZenModeConfig.java).

Trade-off **(inference)**: `USAGE_ALARM` plays through DND and on its own volume, but it is loud by design and goes through the alarm slider. `USAGE_ASSISTANCE_SONIFICATION` is the "right" meaning for a UI cue, but it is quiet and muted by DND. Any of them can request `MAY_DUCK` focus, so ducking does not depend on the usage you pick.

**Bundled file vs synthesis:**
- Android decodes Vorbis and Opus in `.ogg` (Opus decode on Android 5.0+) ([Supported formats](https://developer.android.com/media/platform/supported-formats)).
- `SoundPool` loads short samples "from a resource inside the APK", predecodes them to PCM for low-latency playback, and caps each decoded sound at 1 MB (about 5.6 s stereo at 44.1 kHz). `loop = 1` plays a sound twice and `loop = 2` three times ("a value of 3 causes the sound to play a total of 4 times") ([SoundPool](https://developer.android.com/reference/android/media/SoundPool)). That matches "rings twice / three times" with one file each.
- Synthesising (generating PCM into an `AudioTrack`) also works. `AudioTrack.write()` is one of the calls Android 17 silences in the background, so the same FGS rules apply ([bg-audio](https://developer.android.com/about/versions/17/changes/bg-audio)).
- Alternative: post a notification on a channel with a custom sound in `res/raw`. On Android 8+ the channel's sound "can't be changed unless the app is uninstalled", per Capacitor's wording of the platform rule ([Capacitor Local Notifications](https://capacitorjs.com/docs/apis/local-notifications)). Notification sounds are muted by DND (table above).

### 2d. Vibration

- `VIBRATE` is a normal permission ("Allows access to the vibrator", protection level normal), granted at install ([Manifest.permission](https://developer.android.com/reference/android/Manifest.permission#VIBRATE)).
- `VibrationEffect.createOneShot(ms, amplitude)` and `createWaveform(timings, …)` date from API 26 ([VibrationEffect](https://developer.android.com/reference/android/os/VibrationEffect)). A waveform can encode two pulses and three pulses.
- AOSP rules ([VibrationSettings.java](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/services/core/java/com/android/server/vibrator/VibrationSettings.java)):
  - Background apps' vibrations are ignored unless their usage is in `BACKGROUND_PROCESS_USAGE_ALLOWLIST` (`RINGTONE`, `ALARM`, `NOTIFICATION`, `COMMUNICATION_REQUEST`, `HARDWARE_FEEDBACK`, `PHYSICAL_EMULATION`).
  - "Foreground" there means process state at or above `IMPORTANT_FOREGROUND` (6). An FGS (4) qualifies.
  - In silent mode only `RINGTONE` and `NOTIFICATION` vibrations are dropped. `ALARM` vibrations still play.
  - Battery Saver keeps only `RINGTONE`, `ALARM`, `COMMUNICATION_REQUEST`, `PHYSICAL_EMULATION` and `HARDWARE_FEEDBACK`.
  - Vibrations that start *after* the screen goes off are not cancelled by the screen-off rule.
- Trade-off **(inference)**: tag the vibration `USAGE_ALARM` (via `VibrationAttributes`) to survive silent mode and Battery Saver.

### 2e. Permissions and limits the user must allow

| Item | Rule | Source |
|---|---|---|
| `POST_NOTIFICATIONS` | Runtime permission on Android 13+. New installs have notifications off until granted. Apps "don't need to request the `POST_NOTIFICATIONS` permission in order to launch a foreground service", but if it's denied the FGS notice appears only in Task Manager, not in the drawer or on the lock screen. | [Notification permission](https://developer.android.com/develop/ui/views/notifications/notification-permission) |
| `FOREGROUND_SERVICE` + type permission | Normal permissions, granted at install. | [FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types) |
| `POST_PROMOTED_NOTIFICATIONS` | Normal and appop. The user can switch Live Updates off per app. | [Manifest.permission](https://developer.android.com/reference/android/Manifest.permission#POST_PROMOTED_NOTIFICATIONS), [Live Updates](https://developer.android.com/develop/ui/views/notifications/live-update) |
| Exact alarms (only if used) | `SCHEDULE_EXACT_ALARM`: the user grants it under Alarms & reminders. `USE_EXACT_ALARM`: auto-granted. | [Alarms](https://developer.android.com/develop/background-work/services/alarms/schedule) |
| Battery | The user can exempt the app under Settings › Battery › Battery Optimization, or the app can open `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`. The direct-request intent is limited by Play policy, which doesn't apply to a sideloaded app. If the user sets the app's battery use to *Restricted*, "Execution is restricted" for jobs and alarms. Turning battery optimisation off also lets the app start an FGS from the background. | [Doze](https://developer.android.com/training/monitoring-device-state/doze-standby), [Power details](https://developer.android.com/topic/performance/power/power-details), [Background start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start), [Pixel battery help](https://support.google.com/pixelphone/answer/7015477) |
| OEM limits | The Live Updates page notes that OEMs can add rules. On a Pixel, Google is the OEM. Claim from the coordinator: "Pixel has no OEM battery-killer quirks". **I found no first-party page that says so.** Pixel's Adaptive Battery is "on by default" ([Pixel help](https://support.google.com/pixelphone/answer/7015477)). | as listed |

---

## 3. Installing without the Play Store

- **Debug build:** "automatically signed with a debug key provided by the SDK tools". The debug certificate lasts 30 years and lives in `C:\Users\<user>\.android\debug.keystore` ([Build from the command line](https://developer.android.com/build/building-cmdline), [App signing](https://developer.android.com/studio/publish/app-signing)).
- **Release build:** make a key with `keytool -genkey -v -keystore my-release-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias my-alias`, then either sign with `zipalign` + `apksigner sign`, or add a Gradle `signingConfigs` block (keep passwords in an untracked `keystore.properties`). After that, `installRelease` works ([Build from the command line](https://developer.android.com/build/building-cmdline), [App signing](https://developer.android.com/studio/publish/app-signing)).
- **Updates need the same key:** "The system allows the update if the certificates match. If you sign the new version with a different certificate, you must assign a different package name." If you lose the key, "you will not be able to publish updates". Apps not on Play can't use Play's key reset ([App signing](https://developer.android.com/studio/publish/app-signing)). A debug key is tied to the PC's `.android` folder, so a new PC or a deleted keystore means uninstalling the app and losing its data **(inference)**.
- **USB:** enable Developer options (tap Build number seven times) and USB debugging, then run `adb -d install path/to/app.apk` ([Build from the command line](https://developer.android.com/build/building-cmdline)). `adb install -r` replaces an installed app **(standard adb flag; not quoted from the page I read)**.
- **Wireless (Android 11+):** same Wi-Fi network, current Platform Tools, Developer options › Wireless debugging › "Pair using pairing code", then `adb pair ip:port` and enter the code. "You only need to pair your device to your workstation once" ([adb](https://developer.android.com/tools/adb)).
- **Sideloading the file:** on Android 8.0+, "users must navigate to the *Install unknown apps* system settings screen to enable app installations from a particular location" (per source app, e.g. Files or Chrome) ([Alternative distribution](https://developer.android.com/distribute/marketing-tools/alternative-distribution)).
- **Developer verification (2026–2027):**
  - From September 30, 2026, protections cover installs "from participating stores in Brazil, Indonesia, Singapore, and Thailand". The global rollout comes in 2027 for "all apps on certified Android devices", Android 8+, delivered through Google Play services ([Developer verification](https://developer.android.com/developer-verification), [FAQ](https://developer.android.com/developer-verification/guides/faq)).
  - **adb:** "Apps installed using ADB won't require verification", and "there are no changes to how ADB works… The waiting period does not apply to ADB installs" ([FAQ](https://developer.android.com/developer-verification/guides/faq)).
  - **Sideloaded APK files after the 2027 rollout:** an unregistered app needs the one-time "advanced flow". You turn on developer mode, confirm nobody is coaching you, restart, wait one day, re-authenticate, then allow unverified installs for 7 days or indefinitely. "Unregistered apps can only be installed or updated when the advanced flow is enabled or by using ADB" ([FAQ](https://developer.android.com/developer-verification/guides/faq), [Blog, Mar 2026](https://android-developers.googleblog.com/2026/03/android-developer-verification.html)).
  - A free **limited distribution account** (no ID, no fee) can register apps for up to 20 devices "for testing and personal use" ([FAQ](https://developer.android.com/developer-verification/guides/faq)).
  - In Canada in late 2026, nothing changes yet: the first phase covers only the named stores and countries ([FAQ](https://developer.android.com/developer-verification/guides/faq)).

---

## 4. Where data could live

### On the phone
- **Room** "provides an abstraction layer over SQLite" ([Room](https://developer.android.com/training/data-storage/room)).
- **Export by share or save:** `ACTION_CREATE_DOCUMENT` opens the system "save as" picker. It "can't overwrite an existing file" and appends `(1)` instead ([Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files)). Saving JSON to Downloads or Drive and then copying it into the repo works with no extra permissions **(inference)**.
- **`adb pull remote local`** copies a file to the PC ([adb](https://developer.android.com/tools/adb)). App-private `data/data/` is only readable for **debuggable** apps ("entries corresponding to apps on the device that are not debuggable can't be expanded") ([Device Explorer](https://developer.android.com/studio/debug/device-file-explorer)). For a release build, export to shared storage first, then `adb pull` it. With a debug build, `adb shell run-as <package>` can read the database **(standard adb; not quoted)**.

### A claude.ai artifact's `db`
- The `db` capability is "a persistent, realtime document store for this artifact, shared by its viewers". The page reaches it through `await claude.use("db")` inside the claude.ai viewer, and `null` means signed out or not served ([runtime contract 0.2.99 `db.d.ts`, `claude.d.ts`], the platform type definitions shipped with the Artifact tooling).
- **Public API:** I found none in Anthropic's docs. Searching support.claude.com, claude.com, docs/platform.claude.com and anthropic.com turned up the persistent-storage announcement, but no endpoint for artifact storage outside claude.ai. The Team/Enterprise admin guide says "Artifacts aren't available through third-party cloud platforms" and mentions no API for artifact content ([Artifacts admin guide](https://support.claude.com/en/articles/16994751-artifacts-admin-guide-for-team-and-enterprise-plans)).
- **Claude-side path (observed, not a public API):** Claude Code in this session has an `ArtifactData` tool that reads and writes an artifact's `db` "as the person" (get/list/query/set/update/delete/batch). So **Claude on the PC** could pull the rows into the repo, or push them, but a native Android app has no documented way in. (Source: this session's tool definitions.)

### A WebView wrapping the artifact
- **Sign-in:** claude.ai sign-in is "Continue with Google", an emailed login link (a code if opened on another device), or SSO, and sessions last 28 days ([Log in to Claude](https://support.claude.com/en/articles/13189465-log-in-to-your-claude-account)). Google's OAuth policy: "A developer must not direct a Google OAuth 2.0 authorization request to an embedded user-agent under the developer's control" ([OAuth 2.0 policies](https://developers.google.com/identity/protocols/oauth2/policies)). Requests from such a user agent return `disallowed_useragent` ([OAuth for native apps](https://developers.google.com/identity/protocols/oauth2/native-app)). So "Continue with Google" inside your own WebView would be refused. The email link or code is the path that might work **(inference; untested)**.
- **Lock-screen limits:**
  - `WebView.onPause()` "does not pause JavaScript". `pauseTimers()` "Pauses all layout, parsing, and JavaScript timers for all WebViews" ([WebView](https://developer.android.com/reference/android/webkit/WebView)). The host app controls both, so a wrapper could choose not to pause.
  - The page's JS still can't take audio focus, vibrate (blocked in cross-origin iframes, per the earlier research) or run an FGS. Those have to be native code in the wrapper, exposed to the page through a JS bridge, while the artifact itself lives inside claude.ai's cross-origin frame **(inference)**.
  - Without an FGS, the wrapper's process is subject to the same Doze and Android 17 audio rules as any background app ([bg-audio](https://developer.android.com/about/versions/17/changes/bg-audio), [Doze](https://developer.android.com/training/monitoring-device-state/doze-standby)).
  - Net: a wrapper inherits the locked-screen limits unless it adds the native timer anyway.

---

## Summary

**1. Toolchain.** Install JDK 17, the SDK command-line tools (`platform-tools`, `platforms;android-36`, `build-tools;36.0.0`) and use a Gradle 9.6 wrapper, then run `gradlew assembleDebug` / `installDebug`. No Android Studio needed. Google's Android CLI has a Claude Code plugin but no stated Windows support. Flutter and Capacitor docs assume Android Studio. Every non-Kotlin stack needs native Kotlin or third-party plugins for the FGS, ducking and vibration.

**2. Locked-screen timer.** Start a `specialUse` or `health` FGS from the "Start workout" tap, hold a partial wake lock, and time cues from `elapsedRealtime`. FGS wake locks survive Doze, and Android 17 needs a non-short FGS with while-in-use capability for any background audio. `setExactAndAllowWhileIdle` is capped at about once per 9 minutes in Doze. `setAlarmClock` is exact but shows as an alarm. For the lock screen, use an ongoing `VISIBILITY_PUBLIC` notification with a countdown chronometer, promoted to a Live Update on Android 17 (normal permission, works sideloaded) for the status-bar chip. For the cues, use `SoundPool` with bundled OGGs (`loop = 1` / `2`) and transient may-duck focus, which ducks YouTube Music automatically unless it opts out. `USAGE_ALARM` gets through DND and silent mode, `SONIFICATION` and `NOTIFICATION` don't. Vibrate with `USAGE_ALARM`. The user must grant notifications, and can exempt the app from battery optimisation.

**3. Install.** Sign with a release keystore you keep (back it up; updates need the same key), install by `adb install` over USB or Wi-Fi pairing (Android 11+). Developer verification never applies to adb installs. Installing the APK file by hand would need the one-time advanced flow after the 2027 global rollout, or a free limited-distribution registration.

**4. Data.** Room/SQLite on the phone, with a JSON export through the save-as picker or `adb pull`, then copied into the repo. No public API lets a native app reach an artifact's `db`. Only the page runtime and Claude's own tools do. A WebView wrapper would hit Google's block on sign-in inside WebViews (the email login might work), and it still needs native code for everything the timer needs.

**Recommended stack: Kotlin + Jetpack Compose, one module, built with the Gradle wrapper from the command line, installed over wireless adb.** Reasons: every requirement in point 2 is a framework API that Kotlin calls directly. It is the only stack whose official docs show a build with no Android Studio. Claude Code has one language and one build system to keep right. And adb install avoids developer verification now and later. Store logs in Room on the phone and export JSON for the repo. Claude can bridge to an artifact's `db` from the PC if that's ever wanted.

## Open checks on the phone
1. Does YouTube Music duck (not pause) when the app requests `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`?
2. With `adb shell dumpsys deviceidle force-idle`, do cues stay within about 100 ms over 10 rounds?
3. Does the Live Update chip show the countdown on the Pixel's lock screen and status bar?
4. Run with `adb shell cmd audio set-enable-hardening throw` to confirm no Android 17 audio failures.
