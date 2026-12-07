---
title: Gym tracker and routine v2
labels: [wayfinder:map]
status: open
---

# Gym tracker and routine v2

## Destination

Eric runs every Session from a personal Android app installed only on his phone. It runs workout mode on routine v2: the next set, the 2:00 superset timer, A/B Swap, tips, an overview of the Day and Calls. The timer keeps cueing with the screen locked, shows the time to go on the lock screen, and is heard over YouTube Music. The app is built last, once the routine and its behaviour are decided.

*Redrawn 2026-11-29.* The first destination was a Claude artifact. [Check the unknowns on Eric's phone](07-phone-check.md) showed an artifact can't cue with the screen locked, so Eric chose a native app. The app holds the data, and the repo holds the defaults and copies ([ADR 0002](../docs/adr/0002-the-app-holds-gym-data.md)).

## Notes

- **Repo:** this is the `gym` repo, split out of `home` on 2026-11-29 with its history. Research findings that lived on `research/*` branches in `home` are copied into [research/](../research/). The app code goes here too.
- **Domain:** the gym context. Vocabulary is in [GLOSSARY.md](../GLOSSARY.md) and decisions in [docs/adr/](../docs/adr/).
- **Execution is in scope:** this map carries the build through to a working app on Eric's phone, not only a spec (Eric chose this). Keep the build until the routine and behaviour tickets have closed.
- **Skills:** call `mattpocock-skills:grilling` and `mattpocock-skills:domain-modeling` for grilling tickets. Rough UI prototypes can still be throwaway artifacts; load `artifact-design` first.
- **Tracker:** local markdown. This file is the map, and each `NN-*.md` beside it is a child ticket. Ticket frontmatter holds `labels`, `status` (open/closed), `assignee` (the claim) and `blocked_by` (ticket ids). The frontier is every open, unassigned ticket whose `blocked_by` tickets are all closed.
- **Standing preferences:**
  - Phone first.
  - **App colour: periwinkle blue `#8F99FB`** (Eric, 2026-11-29). It is used for fills, buttons and highlights, with dark text on top (`#12163a`). Coloured text and the chart line use deeper periwinkles so they stay readable: `#4652c9` and `#5b66e6` on light, `#aab2ff` and `#7f8af5` on dark.
  - Exactly 3 full-body days a week, with at most 4 Supersets per Day; fewer is fine.
  - Muscle size first, with strength and general fitness also valued. The routine exists for confidence and mental health: following it is what pulls Eric out of ruts, so consistency beats optimisation.
  - Routine changes are proposals Eric approves.
- **Timer, agreed:**
  - After the second Exercise of a Superset, the timer counts down from 2:00. No rest runs after a Superset's last set; the next Superset starts with setup.
  - At 1:30 left it cues the first Exercise; Eric does it and logs it.
  - At 0:00 it cues the second Exercise; Eric does it and logs it, and the timer restarts at 2:00.
  - Rest is always 2:00.
  - The timer must keep running and still cue with the phone's screen locked; keeping the screen on is not needed.
  - Cues ring twice at 1:30 and three times at 0:00, and buzz to match. Eric picks the sound in the app: kalimba, soft chime, low bell, wood tok, short tick, or vibrate only.
  - With the screen locked, the lock screen shows the time to go.
  - Eric usually has YouTube Music playing. The timer must not pause it, and its cues must be heard over it (the music dips while a cue rings).
- **Ordering, agreed:**
  - Supersets can be done in any order when equipment is busy, but are never split up.
  - Whichever Exercise is set up first goes first in that Superset, for that Session (this replaced the Swap button).
  - Alternatives: any Exercise can list Alternatives that Eric picks instead for one Session; each keeps its own history. Stand-ins came into scope with [What shape do routine.json, history.json and the export share?](12-data-shape.md).
- **Logging, agreed:** each set is pre-filled with today's target; tap ✓ or adjust it.
- **Progression, agreed:**
  - Every set aims for the top of the rep range, to failure (Eric, 2026-11-29); the app pre-fills the top of the range.
  - After each Superset the app offers Up for each Exercise, with Next. It suggests Up (★) only when every set reached the top of the range. Up asks for next time's starting weight: +5 lb for per-side and per-hand lifts, +10 lb where one weight covers both sides, and adjustable. No Up means repeat. Could up and Hold are gone. Eric can also set any Call at any time.
- **Consistency view, agreed:** a weekly 3-session view and a gentle week streak, with no badges.
- **Tips, agreed:** Eric's notes come first, then researched form cues.
- **History, agreed:**
  - The source is `C:\Users\ericl\Downloads\gym-routine.txt`, imported undated and in order.
  - `W lbs N×(s×r)` means N Sessions of s×r at W.
  - Dumbbell weight is per hand.
  - One-sided reps are per side, in one entry.
  - "Up" and "Could up" in the notes are Calls. Other remarks become notes on the Session they follow.

## Decisions so far

- Where the data lives: the artifact holds the routine and logs, and the repo gets a backup export. See [ADR 0001](../docs/adr/0001-artifact-holds-gym-data.md). *Superseded by ADR 0002 below.*
- [What can a claude.ai artifact do on Eric's Android phone?](02-artifact-on-phone.md): yes to saving data (`db`, synced across devices, plus a local outbox for dead zones) and to sound after one tap. No vibration; use a loud sound and a colour flash. Cues are reliable only with the screen on.
- [What does the evidence say about the routine?](01-routine-evidence.md): the routine is already well balanced and well ordered. Proposals: swap face pull for reverse pec deck, Russian twist for cable woodchop, and the hanging raise for a captain's-chair raise; go back to the overhead triceps extension; add a 4th set of lateral raises and leg curls.
- [Approve routine v2](03-approve-routine-v2.md): [routine v2](../routine-v2.md) is 3 Days × 4 Supersets, all at 3 sets. Face pull → cable reverse fly, Russian twist → woodchop, dumbbells on split squats. Day 2 regrouped by station. Pushdown and hanging knee raise stay.
- **Destination redrawn:** from a Claude artifact to a native Android app, because of the phone check below.
- [Check the unknowns on Eric's phone](07-phone-check.md): saving works on the phone. With the screen locked, neither the Claude app nor Chrome keeps cueing, a page can't make YouTube Music dip, and the lock screen can't show the time to go. Sound pick: kalimba, ringing at least twice.
- [How can Claude build and install a personal Android app on Eric's phone?](09-android-app-feasibility.md): a native app can do every timer need: a foreground service, a lock-screen countdown (a Live Update on Android 17), cues that duck YouTube Music, and vibration. Build from the command line and install with adb. No native access to the artifact's data. Proposed stack: Kotlin + Compose.
- [Get Eric's phone ready for a sideloaded app](11-phone-details.md): Pixel 8 Pro on Android 17, paired with this PC over wireless adb.
- [What does the Android app own, and where do the logs live?](10-app-scope.md): the app holds everything on the phone, and the repo keeps `routine.json` and `history.json` as defaults plus copied Exports ([ADR 0002](../docs/adr/0002-the-app-holds-gym-data.md)). Routine updates are accepted in the app. Kotlin + Compose. The Office Workout is a separate one with no weekly schedule.
- [Write the form tips for each routine v2 Exercise](08-form-tips.md): [tips.md](../tips.md) has Eric's notes, 2–3 sourced cues and settings by Location for all 23 Exercises.
- [What shape do routine.json, history.json and the export share?](12-data-shape.md): [docs/data-shape.md](../docs/data-shape.md). Permanent Exercise ids that history follows, one Exercise per movement, a weight and reps per Set, Alternatives instead of archiving, and undated imported Sessions numbered in order.
- [Write routine.json from routine v2](13-routine-json.md): [routine.json](../routine.json) has 38 Exercises across the main and Office Workouts, with Alternatives and settings by Location. Eric reviewed it.
- [When should the app suggest Up or Could up?](04-progression-rule.md): it doesn't, for now. After each Exercise the app always offers Up / Could up with a Next button.
- [Convert the old log to history.json](14-history-json.md): [history.json](../history.json) holds 71 undated Sessions, rebuilt by `scripts/import_old_log.py`. Eric reviewed every interpretation.
- [How should workout mode look and behave?](05-workout-mode-prototype.md): B, the Superset board: the active Exercise full width with an A/B switch on top, its sets, inline notes and cues, and Exercise notes, a strip of the Day's Supersets on top, the timer bar above, and one stepper with ✓. Each Exercise first shows its load weight and Setup with a Set up ✓ button, then its reps.
- [Write the equipment setup for each Exercise](15-equipment-setup.md): every Exercise in [tips.md](../tips.md) has numbered Setup steps, and the four Alternatives have full entries.

## Not yet specified

- **The Office Workout:** what its Days hold, and whether it gets workout mode or only logging. It has no fixed weekly schedule; its Days are done whenever.
- **After v1:** the progress and history views (sidelined), the Office Workout's workout mode, and later releases.

## Out of scope

- **Suggested Calls (for now):** Eric picks every Call himself ([When should the app suggest Up or Could up?](04-progression-rule.md)). Suggestions could come back as a later effort.
- **Installable web app (PWA):** it would hit the same locked-screen limits as a web page, so it doesn't help.
- **Publishing the app for anyone else**, including the Play Store. It's for Eric's phone only.
- *(A native app was out of scope until the 2026-11-29 redraw.)*
- **Splits other than 3-day full body.**
