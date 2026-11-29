# A Claude artifact as a gym tracker on an Android phone: research

Date: 2026-11-29 · Runtime contract checked: 0.2.99 · Question: can a private claude.ai artifact page save workouts across devices, give timer cues, keep the screen on, and survive a signal drop, when opened in the Claude Android app or Chrome on Android?

## Short answer

| Need | Verdict | Confidence |
|---|---|---|
| Save across visits and devices | **Yes**, with the `db` capability (plus `user` for a private per-person path). | High |
| Save with no connection | **Partly.** The open page shows its own write at once and the store keeps retrying, but nothing promises that a write survives a reload or app kill while offline. Keep your own outbox in `localStorage`. | Medium |
| Sound at set times | **Yes while the screen is on**, after one tap to unlock audio. | High |
| Sound with screen locked or app in background | **Unreliable.** Timers are throttled or frozen when the page is hidden. | Medium |
| Vibration | **No.** Chrome blocks `navigator.vibrate` in cross-origin iframes, and an artifact is one. | High |
| Keep screen awake | **Likely yes in Chrome**: the artifact frame is granted `screen-wake-lock`. Not verified on a phone or in the Claude Android app. | Medium |
| `localStorage` inside the frame | **Yes** (sandbox includes `allow-same-origin`), per device only, can be cleared. | High |

## How the page is hosted (observed)

On 2026-11-29 I opened one of the user's own artifacts at `claude.ai/artifact/...` in desktop Chrome and read the iframe the viewer creates:

- `src`: `https://<uuid>.frame.claudeusercontent.com/_t`, a different site from `claude.ai`, so the page is a **cross-origin iframe**.
- `sandbox="allow-scripts allow-same-origin allow-forms allow-pointer-lock allow-popups"`
- `allow="translator; language-detector; fullscreen; clipboard-write; gamepad; xr-spatial-tracking; screen-wake-lock; autoplay"`
- `iframe.featurePolicy.allowsFeature(...)`: `screen-wake-lock` true, `autoplay` true, `camera`/`microphone`/`geolocation` false (those are granted per capability or permission, not by default).

Caveats:
- This was desktop Chrome. The Claude Android app may build its frame differently. I could not inspect it.
- The `_t` document may itself nest the real page in a further frame. I could not see inside it, so the grants above are what reaches the first frame only.

The capability contract confirms the page is framed: "Inside a viewer the page is framed and `window.claude` exists before any of your script runs" (`claude.d.ts`, contract 0.2.99).

## 1. Saving data

### What works
- **`db` capability.** This is a "persistent, realtime document store for this artifact", "surviving reloads, republishes, and sessions" (`db.d.ts`). It is server-side, so the same data shows on desktop and phone.
  - Declare `capabilities: {db: {}, user: {}}`.
  - Get it with `const db = await claude.use("db")`. `null` means signed out or not served, so design for absence.
  - For data only you see, write under `data/users/<id>/...`, with `<id> = await (await claude.use("user")).id()`. That subtree "is private per viewer — including from the artifact's owner" (`db.d.ts`).
  - Calls: `db.collection(path).doc(id).set(obj)` / `.update(obj)` / `.get()` / `.onSnapshot(next, error)`, `collection.add(obj)`, `where` / `orderBy` / `limit(1..1000)`.
- **The `artifact` capability (`artifact.publish(html)`) is the wrong tool here.** It republishes the whole page as a new version and reloads every open view after each save. It is also rate-limited (`rate_limited`) and meant for the page being the record (polls, checklists). Per-set logging fits `db`.

### Limits (all from `db.d.ts`, contract 0.2.99)
- **Document size:** at most 256 KiB serialized and 32 levels deep.
- **Database size:** at most 25,000 documents per artifact, plus a total-size cap (`quota_exceeded`). Don't write one document per set forever. Use one document per workout (or per week) holding an array of sets.
- **Rate:** a per-viewer call-rate budget and a cap of 64 subscriptions per view, both reported as `resource_exhausted`. No number is published for the call rate.
- **Write discipline:**
  - One write at a time per document, awaited.
  - Last writer wins, and there are no transactions.
  - Don't build counters from read-modify-write.
  - The phone and the desktop writing the same document will overwrite each other.
- **Path rules:** at most 16 segments and 1000 bytes. Only letters, digits and `_ - . ~ : @ +`.

### Does it need a connection?
- To reach the store, yes.
- Offline behaviour from `onSnapshot` docs:
  - "Your own writes appear immediately (`hasPendingWrites: true` until confirmed)."
  - "a returning viewer may first get a copy saved on an earlier visit (`fromCache: true`)".
  - "While the store cannot be reached (offline ...) the listener may hear nothing from it, not even an error, and keeps retrying."
- Nothing in the contract says a pending write survives a page reload, an app kill or a tab discard. Treat unconfirmed writes as lost if the page goes away. (Medium confidence: the cache exists, but its durability is not promised.)

### Other options, for completeness
- Anthropic's help docs describe a `window.storage` API for **chat** artifacts, the artifacts inside a conversation. `claude.d.ts` notes that "Chat artifacts use a different, flat `window.claude`". It does not apply to a published `claude.ai/artifact/...` page. (Not re-fetched in this pass; low relevance.)
- `localStorage` works but stays on one device (see section 4).

### Workaround / design
Use `db` as the source of truth and a `localStorage` outbox for offline (section 4). Store one doc per workout at `data/users/<id>/workouts/<date-or-uuid>` (6 segments: an even count, so it's a document).

## 2. Timer cues (sound and vibration)

### Sound
- **The frame may play sound.** It is granted `autoplay` (observed above).
- **It still needs a tap first.**
  - In Chrome, "Autoplay with sound is allowed" only after "the user has interacted with the domain" (or the Media Engagement Index on desktop, or a home-screen install on mobile).
  - "If an AudioContext is created before the document receives a user gesture, it will be created in the 'suspended' state, and you will need to call resume() after a user gesture" ([Chrome autoplay policy](https://developer.chrome.com/blog/autoplay)).
  - In practice: create the `AudioContext`, or call `ctx.resume()`, inside the Start button's click handler. One tap per page load is enough.
- **Calls:**
  - `const ctx = new AudioContext()` on tap.
  - For a beep, `const o = ctx.createOscillator(); o.connect(ctx.destination); o.start(t); o.stop(t + 0.2)`.
  - Or an `<audio>` element with a short clip, `audio.play()`.
- **Schedule on the audio clock, not with `setTimeout`.** When rest starts, schedule the end beep with `o.start(ctx.currentTime + restSeconds)`. The sound then fires on time even if JS timers are delayed, as long as the context keeps running.
- **Screen on:** works. High confidence.

### Vibration
- **Does not work.** MDN browser-compat-data for `Navigator.vibrate`, both Chrome Android and WebView Android:
  - "Beginning in Chrome 55, this is not supported in cross-origin iframes."
  - "Beginning in Chrome 60, this method requires a user gesture. Otherwise it returns `false`."
- The artifact runs in a cross-origin iframe (`*.frame.claudeusercontent.com` inside `claude.ai`). No Permissions-Policy feature turns it back on: Chrome does not expose a `vibrate` policy feature (`featurePolicy.features()` has none).
- In the Claude Android app, a WebView host would also need to hold the Android `VIBRATE` permission. (High confidence overall.)
- **Workaround:**
  - A louder, distinct sound.
  - A full-screen colour flash or countdown.
  - Phone at max media volume, or earbuds.

### Screen dims, locks, or app goes to background
- **Wake lock is lost.** A hidden page loses its wake lock (see section 3).
- **JS timers slow down.** Chrome's timer rules for hidden pages ([Chrome 88 timer throttling](https://developer.chrome.com/blog/timer-throttling-in-chrome-88)):
  - Hidden under 5 minutes: timers are checked about once per second. A rest countdown is roughly OK.
  - Hidden over 5 minutes, silent for 30 s, and the timer chained 5+ times: "intensive throttling", once per minute.
  - Pages that made sound in the last 30 s get minimal throttling. A silent track does not count.
- **The page can be frozen or discarded.** Browsers "freeze hidden tabs"; frozen pages run no timers, and discarded pages run nothing ([Page Lifecycle API](https://developer.chrome.com/docs/web-platform/page-lifecycle-api)).
  - On mobile, closing a tab from the switcher may fire none of `beforeunload`, `pagehide` or `unload`.
  - An Android app's WebView is normally paused when the app goes to the background. That is host-app behaviour I could not confirm for the Claude app.
- **Verdict:** a cue scheduled on a running `AudioContext` may still play if the screen locks briefly in Chrome. Don't count on it. Medium confidence, untested on device.
- **Workaround:**
  1. Keep the screen on (section 3) and keep the page in front.
  2. Store the timer as an absolute end time (`Date.now() + ms`), never as a decrementing counter. On `visibilitychange` to visible, recompute and beep at once if the time has passed.
  3. For guaranteed alerts with the phone locked, use the phone's own Clock timer.

## 3. Keeping the screen awake

- **API:** `navigator.wakeLock.request("screen")` resolves a `WakeLockSentinel`. Release it with `sentinel.release()` and watch `sentinel.addEventListener("release", ...)`.
- **Rules (MDN Screen Wake Lock API):**
  - It needs a secure context. The frame is HTTPS.
  - It is gated by the `screen-wake-lock` Permissions-Policy. The default allowlist is `self`, so a cross-origin iframe needs `allow="screen-wake-lock"`, which the claude.ai viewer sets (observed).
  - "Only visible, active documents can hold a lock": it is released automatically when the page is hidden. Reacquire it on `visibilitychange`.
  - The system may refuse or release it, for example on low battery. Wrap the call in try/catch.
- **Support:** Chrome 84+. Chrome Android and WebView Android mirror Chrome (MDN browser-compat-data `api/WakeLock.json`, no notes for Android).
- **Verdict:**
  - In Chrome on Android, likely works. Medium confidence: the frame grant was seen on desktop Chrome, and I could not see whether `_t` passes it to a nested frame.
  - In the Claude Android app, unknown. It depends on how the app frames artifacts. The Anthropic contract says wake locks are refused in the Claude **desktop** app's installed-app windows ("wake locks and idle detection are refused", `desktop.d.ts`), so a host may block them. Low confidence either way.
- **Workaround:**
  - Feature-test it. Call `request` from the Start tap and catch `NotAllowedError`.
  - On failure, show a banner: "Screen may sleep: raise your screen timeout in Android Settings > Display."
  - A quick check on the phone settles it: open the page, tap Start, wait past the normal timeout.

## 4. Losing signal mid-gym

### What happens to the page
- **Already open:** it keeps running. JS, the UI, the audio and `localStorage` don't need the network.
- **`db` while offline:** `db` calls hang or retry quietly. Your own writes show locally with `hasPendingWrites: true`, and the listener "keeps retrying until it answers" (`db.d.ts`).
- **Opening or reloading with no signal:** this fails. The artifact is served from `claude.ai` and `*.frame.claudeusercontent.com`, and there is no service worker or offline install the page can count on. Open it in the locker room while you still have signal, and don't reload during the session.
- **Visibility gaps:** if Android discards the backgrounded app or tab during the dead zone, a reload is needed, and that fails until signal returns.

### Can sets queue locally?
**Yes.** The frame sandbox has `allow-same-origin`, so `localStorage` and IndexedDB work on the frame's own origin (observed sandbox; the Artifact tool's docs also say browser storage works per artifact origin but "can come back empty, or the accessor can throw" in private windows or with cleared site data).

Limits:
- **Per device and per browser.** Chrome partitions third-party storage by top-level site, so the Claude Android app and Chrome are separate stores. This is general Chrome storage-partitioning behaviour, not re-fetched here.
- Small: about 5 MB for `localStorage`.
- Wrap every access in try/catch.

### Recommended pattern
1. **On every logged set:** append it to an outbox in `localStorage` (`gym.outbox` = JSON array of `{id: crypto.randomUUID(), workoutId, set...}`) *before* calling `db`.
2. **Flush:** write the outbox to `db`. One awaited `set` of the whole workout document holds all its sets, and keying sets by `id` makes a retried write idempotent.
3. **When to flush:**
   - after each set;
   - on `window` `online`;
   - on `visibilitychange` to visible;
   - when an `onSnapshot` arrives with `fromCache: false`.
4. **Clear the outbox only after** the `set` promise resolves, or a snapshot shows the data with `hasPendingWrites: false`.
5. **Show sync status:** "3 sets waiting to sync" from the outbox length. Use a ~10 s loading timer as `db.d.ts` advises.
6. **Save on hide:** on `visibilitychange` to hidden, save the outbox and timer state at once. Mobile may never fire `unload` ([Page Lifecycle API](https://developer.chrome.com/docs/web-platform/page-lifecycle-api)).

Confidence: high that the outbox works on one device; medium on exactly when `db` confirms after reconnecting.

## Capability declaration and calls the page would use

```js
// publish with: capabilities: { db: {}, user: {} }
const [db, user] = await Promise.all([claude.use("db"), claude.use("user")]);
const uid = user && await user.id();               // null -> local-only mode
const workouts = db && uid ? db.collection(`data/users/${uid}/workouts`) : null;
// save:   await workouts.doc(workoutId).set({ date, sets: [...] });
// live:   workouts.orderBy("date", "desc").limit(50).onSnapshot(render, onErr);
// audio:  startBtn.onclick = () => { ctx ??= new AudioContext(); ctx.resume(); };
// awake:  lock = await navigator.wakeLock.request("screen")  // try/catch; redo on visible
// queue:  localStorage "gym.outbox" (try/catch), flushed on 'online' / visible
```

Not usable: `navigator.vibrate` (cross-origin iframe), `tts` and `dictation` (both resolve `null` in the Claude mobile apps per `tts.d.ts` / `dictation.d.ts`), Notifications.

## Open items to verify on the phone
1. In the Claude Android app, does `navigator.wakeLock.request("screen")` resolve?
2. Does `claude.use("db")` resolve non-null in the Claude Android app?
3. With the screen locked for a 2–3 min rest, does an `AudioContext`-scheduled beep play (Chrome vs app)?

A 20-line test page answers all three in one gym visit.

## Sources
- Artifact runtime contract 0.2.99 type definitions, served by the `artifact-capabilities` skill: `claude.d.ts`, `db.d.ts`, `artifact.d.ts`, `desktop.d.ts`, `tts.d.ts`, `dictation.d.ts`, `downloads.d.ts`.
- Live inspection of a claude.ai artifact viewer iframe (desktop Chrome, 2026-11-29).
- MDN: [Screen Wake Lock API](https://developer.mozilla.org/en-US/docs/Web/API/Screen_Wake_Lock_API), [Navigator.vibrate()](https://developer.mozilla.org/en-US/docs/Web/API/Navigator/vibrate).
- MDN browser-compat-data: [`api/WakeLock.json`](https://github.com/mdn/browser-compat-data/blob/main/api/WakeLock.json), [`api/Navigator.json`](https://github.com/mdn/browser-compat-data/blob/main/api/Navigator.json) (`vibrate`).
- Chrome for Developers: [Autoplay policy](https://developer.chrome.com/blog/autoplay), [Timer throttling in Chrome 88](https://developer.chrome.com/blog/timer-throttling-in-chrome-88), [Page Lifecycle API](https://developer.chrome.com/docs/web-platform/page-lifecycle-api), [Screen Wake Lock](https://developer.chrome.com/docs/capabilities/web-apis/wake-lock).
