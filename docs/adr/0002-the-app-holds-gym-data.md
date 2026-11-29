# 2. The app on the phone holds the gym data; the repo holds the defaults and copies

Date: 2026-11-29 · Status: accepted · Supersedes [ADR 0001](0001-artifact-holds-gym-data.md)

## Context
ADR 0001 put the routine and logs in a Claude artifact. Testing on Eric's phone showed an artifact can't cue with the screen locked or play over YouTube Music, so the map moved to a native Android app. The research found no public API for a native app to reach an artifact's data.

## Decision
- **The app stores everything on the phone:** the routine, Sessions, Sets, Calls and history. The phone's copy is the master.
- **The repo holds `routine.json` and `history.json`.** `routine.json` is the default routine the app is built with. `history.json` is the old text log, converted once. The app loads both on first install.
- **Routine changes:**
  - Small edits happen in the app.
  - Bigger changes are written to `routine.json`, usually from a Claude session on the laptop. They are sent to the phone over wireless adb, or shared to the app from a phone chat.
  - The app shows what's changing, and Eric accepts it before anything is replaced.
- **Exports:**
  - After every Session, the app writes an export (a JSON file) to `Documents/gym` on the phone.
  - Claude copies it into the repo over wireless adb when it needs the data.
  - A "Share my logs" button sends it to a phone chat.
  - Android backup to Eric's Google account is on.

## Consequences
- No link to GitHub or claude.ai is stored on the phone.
- The repo's copy of the logs is only as fresh as the last export Claude copied over. The phone wins.
- The Gym Phone Check artifact is retired. Its data is not migrated.
- Losing the phone with Android backup off would lose everything since the last copied export.
