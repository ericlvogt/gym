---
id: 14
title: Convert the old log to history.json
parent: map
labels: [wayfinder:task]
status: open
assignee: claude
blocked_by: [12, 13]
---

## Question

AFK, then Eric reviews. Convert `C:\Users\ericl\Downloads\gym-routine.txt` into `history.json` at the repo root, in the shape [What shape do routine.json, history.json and the export share?](12-data-shape.md) decides, using the Exercise ids from `routine.json`.

Follow the map's history rules:
- Sessions are undated and kept in order.
- `W lbs N×(s×r)` means N Sessions of s×r at W.
- Dumbbell weight is per hand.
- One-sided reps are per side, in one entry.
- "Up" and "Could up" are Calls.
- Other remarks become notes on the Session they follow.

Tarik office sessions go to the Tarik Workout. List anything ambiguous for Eric rather than guessing silently.

## Progress

- **2026-11-29:** drafted [history.json](../history.json), built by [scripts/import_old_log.py](../scripts/import_old_log.py) (`python -I scripts/import_old_log.py`). It holds 48 undated Sessions:
  - Main Workout: Day 1 21, Day 2 16, Day 3 8.
  - Tarik: Lower 2, Upper 1.
- Every log line is placed and every Exercise matches an id in `routine.json`.
- **Ordering:** each Exercise is lined up from its *last* entry, since several Exercises were added later ("Baseline needed"). The start-aligned version is `--align left`.
- **Waiting on Eric:** the interpretations he needs to decide are listed in the conversation.
