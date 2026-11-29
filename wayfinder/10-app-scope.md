---
id: 10
title: What does the Android app own, and where do the logs live?
parent: map
labels: [wayfinder:grilling]
status: open
assignee:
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
