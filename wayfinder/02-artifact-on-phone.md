---
id: 02
title: What can a claude.ai artifact do on Eric's Android phone?
parent: map
labels: [wayfinder:research]
status: closed
assignee: claude
blocked_by: []
---

## Question

For a private Claude artifact opened in the Claude Android app (and, failing that, Chrome on Android), what works?

1. **Saving data:**
   - Can the page save its own data so it's there between visits and across devices?
   - Any size limits?
   - Does it need a connection?
2. **Timer cues:**
   - Can it play a sound and vibrate at 1:30 left and at 0:00?
   - Does that still happen if the screen dims or locks, or if the app goes to the background?
3. **Screen awake:** can it keep the screen awake (Wake Lock) during a Session?
4. **Losing signal:** what happens to the page and to unsaved sets when the signal drops mid-gym?

Answer each with what works, what doesn't, and a workaround.

Findings: [research/artifact-on-phone.md](../research/artifact-on-phone.md).

## Resolution

The artifact works as a phone tracker, with two limits: there is no vibration, and timer cues are only reliable while the screen stays on and the page stays in front. Full findings are in [research/artifact-on-phone.md](../research/artifact-on-phone.md).

**1. Saving data: yes, high confidence.**
- The page declares the `db` and `user` capabilities. This is a server-side store, so the phone and the desktop see the same data.
- Store one document per Session, holding an array of sets, at `data/users/<uid>/workouts/<id>`.
- Limits:
  - 256 KiB per document, and 25,000 documents per artifact.
  - The last writer wins, and there are no transactions.
- Saving needs a connection. Offline writes show at once but are not guaranteed to survive a reload.

**2. Timer cues.**
- **Sound:** works, high confidence. It needs one tap to start the audio (e.g. the Start Session button). Schedule beeps on the audio clock, not with `setTimeout`.
- **Vibration:** blocked in cross-origin iframes since Chrome 55, high confidence. Use a loud sound and a full-screen colour flash instead.
- **Screen locked or page in the background:** unreliable, medium confidence.
  - Store the timer as an absolute end time and recheck it when the page comes back.
  - Use the phone's Clock app if an alert must go off with the screen locked.

**3. Screen awake.**
- **Chrome on Android:** likely works, medium confidence. The frame is granted `screen-wake-lock`. Re-request the lock on `visibilitychange`.
- **Claude Android app:** unknown.
- **Fallback:** tell Eric to raise the screen timeout in Android settings.

**4. Losing signal.**
- An open page keeps running offline, but opening or reloading it needs signal.
- `localStorage` works in the frame. Keep a local outbox of sets with a uuid per set, flush it to `db`, and show "N sets waiting to sync".

**Also unusable on the phone:** `tts` and `dictation` (both null in the mobile apps) and notifications.

**Unverified on the device:**
- Does the wake lock work?
- Is `db` non-null in the Claude Android app?
- Is a beep heard after a 2–3 minute rest with the screen locked?

These became the ticket [Check the unknowns on Eric's phone](07-phone-check.md).
