---
id: 12
title: What shape do routine.json, history.json and the export share?
parent: map
labels: [wayfinder:grilling]
status: closed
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
- **Office:** whether its Days fit the same shape with no weekly schedule.

## Resolution

Written up in [docs/data-shape.md](../docs/data-shape.md), with example JSON. Eric decided:
- **Ids:** one permanent id per Exercise. History follows it, and renaming keeps the id.
- **One Exercise per movement,** shared across Days and Workouts, with Location on every Session.
- **Different equipment means a different Exercise.**
- **Sets:** weight and reps per Set, and any number of Sets. Each Exercise has a weight type: lbs, dumbbells per hand, bodyweight, or band with the band as text.
- **Nothing is archived.** Eric added **Alternatives**:
  - Exercises listed on an Exercise. Any one can be done instead for one Session, for any reason, and keeps its own history and Calls.
  - They are editable in the app, with no equipment check.
  - Starting Alternatives: dumbbell shoulder press → machine shoulder press; face pull → cable reverse fly; Russian twist → woodchop.
  - The overhead triceps extension keeps its history but isn't offered.
  - This brings stand-in Exercises into scope.
- **Technical defaults accepted:**
  - What a Session records.
  - Imported Sessions numbered by `seq`, not dated.
  - Machine settings as free text per Location.
  - One export file, overwritten.
  - Version numbers on every file.
  - Routine updates matched by Exercise id.
