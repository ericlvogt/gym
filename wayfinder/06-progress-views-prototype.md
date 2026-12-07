---
id: 06
title: How should progress and history look?
parent: map
labels: [wayfinder:prototype]
status: open
assignee: claude
blocked_by: [05, 16]
---

## Question

Prototype the views outside a Session. Cover:
- **Progress per Exercise:** weight and reps over time, including the undated imported history.
- **Weekly view:** 3 sessions with a gentle week streak.
- **Routine view:** read and edit Days, Supersets and settings per Location.

Link the prototype from this ticket.

## Progress

- **2026-11-29:** published [Gym Progress Mock-up](https://claude.ai/artifact/QdqKEQAB2yGoxsZn3jSMPu). The source is on branch `prototype/progress-views`.
  - It uses Eric's real `history.json`, with Sessions in order, oldest to latest, and no dates.
  - **Progress, three layouts:**
    - A "Exercise list": grouped by Day, each with a sparkline, its latest top set, and a chip for a pending Up or for "Same N Sessions".
    - B "Charts by Day": small charts per Exercise, with a Day picker.
    - C "Session feed": newest Session first, with a Day filter.
  - **Shared by all three:**
    - An Exercise detail sheet: a top-set chart with a crosshair readout, a table view, and notes.
    - A Week tab: an example week and a gentle 8-week streak.
    - A Routine tab: sets and rep ranges editable in place, with settings and Alternatives shown.
- **Waiting on Eric's reaction.**
- **2026-12-06, simplified (Eric):** all three layouts were too complex. New direction, republished to the same mock-up with the phone's real data:
  1. **Sessions:** every logged Session, newest first, each led by its routine and Day ("Full body · Day 3"), then date and counts. No weekly count here; that lives on the routine card. Opening one shows it as the workout board, read-only (Superset strip, A/B switch, sets, Up), instead of a separate way to view Exercises.
  2. **Catalogs:** an Exercise catalog (one A–Z list with search, not grouped or labelled by routine; each row shows the planned sets and rep range at the weight last used, e.g. "3 sets · 45 lb × 5–8", and the Session count) and a Routine catalog whose cards show this week against the target, all-time count, last done, and which Days are done this week.
  3. **Trends:** tapping an Exercise shows it over time with its Sessions: a Weight chart (heaviest set each Session), then a Reps per set chart with a line per set (Eric's comment: total reps and volume dropped).
  - **Home (Eric, 2026-12-06):** the bottom tabs are Home · Sessions · Exercises. Home is the routines, one wide card each with no page scroll (Eric preferred this to Day tiles) and no summary figures: one full-width row per Day that starts workout mode (✓ if done this week, last done). The Day after the last one done is filled in as Up next. One subtle Edit link beside the routine name opens the routine editor (at the Up next Day; the editor's Day picker switches Days).
  - **Routine editor looks like workout mode (Eric's comment):** a routine opens as the board (Day picker, Superset strip, A/B switch), and the plan is edited on the Exercise card with steppers for sets and the rep range. Also in edit mode (Eric's comment): add a Superset (+ on the strip, at most 4 per Day) or remove one (second tap confirms), add or remove an Exercise in a Superset, and swap an Exercise by tapping its name, which opens a searchable dropdown in the card (sets and reps kept), as in workout mode. A new Exercise starts at 3 × 8–12.
  - **History button (Eric's comment):** the Exercise card has a History › button that opens these trends, in the live workout mode too, not only in a past Session.
- **Sidelined (2026-11-29):** Eric wants workout mode shipped first. This ticket waits until [Build and install workout mode v1](16-build-workout-mode.md) has passed at the gym.
