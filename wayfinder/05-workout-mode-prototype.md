---
id: 05
title: How should workout mode look and behave?
parent: map
labels: [wayfinder:prototype]
status: closed
assignee: claude
blocked_by: [02, 10]
---

## Question

Build a rough, phone-sized prototype of workout mode for Eric to react to. It should cover:
- Picking a Day
- The next set, pre-filled with today's target (tap ✓ or adjust)
- The 2:00 timer and its two cues
- A/B Swap
- The Day overview, for doing Supersets in another order
- Tips (Eric's notes first)
- Setting a Call at the end of an Exercise

Use routine v2 data. Build it for whatever the app scope ticket decides workout mode runs in; a rough throwaway artifact is fine for reacting to layout. Link the prototype from this ticket.

## Progress

- **2026-11-29:** published the prototype as a throwaway artifact: [Workout Mode Mock-up](https://claude.ai/artifact/XXp2JkabwzxgFy56P1WcvE). The source is `prototypes/workout-mode-prototype.template.html`, now on the throwaway branch `prototype/workout-mode`.
  - It has three layouts, switched from the bottom bar: A "Focus card" (one big set at a time), B "Superset board" (A and B as two columns), and C "Day checklist" (the whole Day as a list).
  - All three share the same flow: pick a Day, the next set pre-filled from last time, a 2:00 timer with cues at 1:30 and 0:00 (×10 speed for trying it out), Swap A/B before a Superset starts, the Day overview to do another Superset next, Alternatives, tips, and Up / Could up / Hold with Next after each Superset.
- **Waiting on Eric's reaction.**

## Resolution

**Eric chose B, the Superset board.**
- **Layout:**
  - One Exercise at a time, full width: the active one. A switch at the top shows A and B with their progress (Eric's comment). The board jumps back to the active Exercise after each logged set.
  - A strip of the Day's 4 Supersets runs across the top to jump between them.
  - The 2:00 timer bar sits above the columns, and one weight/reps stepper with a big ✓ logs the highlighted set.
- **Shared parts, kept:**
  - Swap A/B before a Superset starts.
  - Choosing another Superset to do next, from the strip at the top (Eric's comment: a separate Overview button is redundant on the board).
  - Tapping an Exercise's name opens **Do instead, this Session**, on every Exercise: listed Alternatives first, then a search of every Exercise (Eric's comment). It is locked once a set is logged. How-to sheets stay.
  - Up / Could up with Next after each Superset. Hold was dropped after Eric's comment: no Call means repeat.
- **Load and Setup first (Eric's comment on the mock-up):** before an Exercise's first set, its column shows the weight to load, its settings and its [Setup](15-equipment-setup.md) steps, with a **Set up ✓** button. Only then does it switch to the sets and the reps stepper.

Prototype source: branch `prototype/workout-mode`, `prototypes/workout-mode-prototype.template.html`. Live mock-up: https://claude.ai/artifact/XXp2JkabwzxgFy56P1WcvE
- **Later comments from Eric, all applied to the mock-up:**
  - The **Set up ✓** button is pinned to the bottom of the column.
  - A **Setup** button brings back the load, settings and setup steps after setup is done.
  - Eric's notes and the first cues show **inline** under the sets, using the free space.
  - A **+ Note** button saves a note to the **Exercise**, not the Session, so it shows under Your notes every time that Exercise comes up.
  - **Swap A/B** is hidden once either Exercise in the Superset has a logged set.
  - **End workout** sits in the header and takes a second tap to confirm. With sets logged, it ends the Session, saving them; with none, it goes back to the Day picker.
  - **Edit setup** in the setup column and the Setup sheet: Setup steps (one per line) and the gym settings can be changed. Edits save to the Exercise, like a small routine edit.
  - The setup column has no "A · Set up" chip; the name and A/B switch say enough.
