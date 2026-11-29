---
id: 13
title: Write routine.json from routine v2
parent: map
labels: [wayfinder:task]
status: closed
assignee:
blocked_by: [12]
---

## Question

AFK. Write `routine.json` at the repo root in the shape [What shape do routine.json, history.json and the export share?](12-data-shape.md) decides.

It holds:
- the main Workout from [routine v2](../routine-v2.md): Days, Supersets, Exercises, set counts and rep ranges;
- every Exercise from the old log that isn't in v2, kept with no Day: the face pull, Russian twist, dumbbell shoulder press and overhead triceps extension;
- the starting Alternatives: dumbbell shoulder press for the machine shoulder press, face pull for the cable reverse fly, and Russian twist for the woodchop (the overhead extension isn't offered);
- machine settings from [tips.md](../tips.md), by Location;
- the Tarik Workout's Days, as far as the old log shows them.

Eric reviews it.

## Progress

- **2026-11-29, written:** [routine.json](../routine.json) has 39 Exercises.
  - 23 are in routine v2.
  - 4 are old Exercises with no Day: face pull, Russian twist, dumbbell shoulder press and overhead triceps extension. The dumbbell shoulder press is also on Tarik's Upper Day.
  - 12 are new from the Tarik block.
  - Tarik's Days are paired into Supersets following the blank-line groups in the log, at 2 sets, with rep ranges taken from what was logged.
- **Waiting on Eric's review.** Guesses to check are listed in the conversation and below.
- **Guesses to check:**
  1. Bayesian cable curl, logged as two-handed (not per side).
  2. Romanian deadlift: barbell, in lbs.
  3. Walking lunges with Tarik: dumbbells, per hand.
  4. Tarik's hamstring curl counted as the seated leg curl, sharing its history.
  5. Tarik's calf raise is a standing bodyweight calf raise, separate from the leg-press calf raise.
  6. "Russian twists ab hold" is its own bodyweight Exercise, separate from the weighted Russian twist.
  7. "Ab leg raise" is a lying leg raise; "Lat front bar raise" is a front raise with a bar, in lbs; shrugs are in lbs.
  8. Tarik's Supersets follow the log's blank-line pairs.
  9. Not added: the dumbbell lateral raise as an Alternative to the cable lateral raise, which the log hints at ("If switching to DBs, drop to 10lbs").

## Resolution

Eric reviewed [routine.json](../routine.json), which now has 38 Exercises. His answers:
1. The Bayesian curl is two-handed.
2. The RDL is a barbell lift. All weights are in lbs.
3. Lunges use dumbbells, per hand.
4. Tarik's hamstring curl shares the seated leg curl's history. Its machine differs at the office, and its sets and reps can differ too.
5. Tarik's calf raise is the same Exercise as the leg-press calf raise: one Exercise, with different targets on different Days.
6. The Russian twist hold is a separate Exercise.
7. The lying leg raise, front bar raise and shrugs are as guessed.
8. Tarik's pairs are right.
9. The dumbbell lateral raise is now an Alternative to the cable lateral raise.

Answers 4 and 5 refined [docs/data-shape.md](../docs/data-shape.md):
- Only a different *kind* of equipment makes a different Exercise. The same machine type at another Location is the same Exercise.
- Sets and rep ranges belong to each place an Exercise appears in a Day.
