---
id: 12
title: What shape do routine.json, history.json and the export share?
parent: map
labels: [wayfinder:grilling]
status: open
assignee: claude
blocked_by: [10]
---

## Question

[ADR 0002](../docs/adr/0002-the-app-holds-gym-data.md) gives the app three files to read or write: `routine.json` (the default routine), `history.json` (the old log) and the export written after each Session. What JSON shape do they share?

Decide:
- **How things are identified:** how Workouts, Days, Supersets and Exercises get stable ids, so history follows an Exercise across routine changes and archived Exercises keep their history.
- **What a Session holds:** Sets, Swap, Location, notes, Calls, and the order Supersets were done in.
- **Undated history:** how imported history is marked when it has an order but no dates.
- **Per-Location settings:** where machine settings live.
- **Versioning:** a schema version, and how a routine update is matched to the current routine so the app can show what's changing.
- **Tarik:** whether its Days fit the same shape with no weekly schedule.
