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
- **Sidelined (2026-11-29):** Eric wants workout mode shipped first. This ticket waits until [Build and install workout mode v1](16-build-workout-mode.md) has passed at the gym.
