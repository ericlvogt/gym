# Data shape

`routine.json`, `history.json` and the export all use this shape. Decided in [What shape do routine.json, history.json and the export share?](../wayfinder/12-data-shape.md). Vocabulary is in [GLOSSARY.md](../GLOSSARY.md).

## Rules

- **Ids:**
  - Every Exercise has one permanent id (`lat-pulldown`). Sessions name Exercises by id, never by their place in a Day, so history follows the Exercise when it moves.
  - Renaming keeps the id.
- **One Exercise per movement,** shared across Days and Workouts. The calf raise on Day 1 and Day 3 is one Exercise, and squats at the office share history with the main Workout. The Session's Location tells gym and office numbers apart.
- **A different kind of equipment means a different Exercise.** `dumbbell-shoulder-press` and `machine-shoulder-press` are separate Exercises. The same kind of machine at another Location is the same Exercise: the office leg curl shares the seated leg curl's history, and its differences go in that Location's settings.
- **Targets belong to the Day, not the Exercise.** Each place an Exercise appears has its own sets and rep range: the calf raise is 3 × 10–15 on the main Days and 2 × 30 at the office.
- **Nothing is deleted or archived.** An Exercise that isn't in any Day and isn't anyone's Alternative still keeps its history; the overhead triceps extension is one.
- **Alternatives:**
  - Each Exercise lists its Alternatives.
  - For one Session, Eric can do an Alternative instead. The main Exercise stays the default.
  - An Alternative has its own history and Calls.
  - There is no equipment check.
- **Sets:** each Set has its own weight and reps. An Exercise in a Session can have more or fewer Sets than its target.
- **Current Call:** an Exercise's current Call is the Call on its most recent entry.

## routine.json

```json
{
  "schemaVersion": 1,
  "routineVersion": "v2",
  "locations": [
    { "id": "gym", "name": "Gym" },
    { "id": "office", "name": "Office" }
  ],
  "exercises": [
    {
      "id": "machine-shoulder-press",
      "name": "Machine shoulder press",
      "load": "lbs",
      "perSide": false,
      "alternatives": ["dumbbell-shoulder-press"],
      "settings": { "gym": "Seat at 7" },
      "notes": ["Remember slow on eccentric"]
    },
    {
      "id": "dumbbell-shoulder-press",
      "name": "Dumbbell shoulder press",
      "load": "dumbbells-per-hand",
      "perSide": false,
      "alternatives": [],
      "settings": {}
    },
    {
      "id": "banded-wide-grip-pull-up",
      "name": "Banded wide-grip pull-up",
      "load": "band",
      "perSide": false,
      "alternatives": [],
      "settings": {}
    }
  ],
  "workouts": [
    {
      "id": "main",
      "name": "Full body",
      "weeklyTarget": 3,
      "days": [
        {
          "id": "day-2",
          "name": "Day 2",
          "supersets": [
            {
              "a": { "exercise": "romanian-deadlift", "sets": 3, "reps": [6, 10] },
              "b": { "exercise": "machine-shoulder-press", "sets": 3, "reps": [8, 12] }
            }
          ]
        }
      ]
    },
    { "id": "office", "name": "Office", "weeklyTarget": null, "days": [] }
  ]
}
```

**Field notes:**
- **`load`:** one of `lbs` (the total), `plates-per-side` (the plates on each side of a bar, not counting the bar, as Eric counts his barbell squat, bench, RDL and hip thrust), `dumbbells-per-hand`, `bodyweight` or `band`.
- **`perSide`:** true for one-sided Exercises (the reps count per side, logged as one entry).
- **`reps`:** the target range `[low, high]`.
- **`settings`:** free text, keyed by Location id.
- **`notes`:** Eric's standing notes on the Exercise, newest first. Added from workout mode, they show every time the Exercise comes up. This is different from an entry's `note`, which belongs to one Session.
- **Superset numbers:** a Superset's number is its position in the Day, starting at 1.
- **`weeklyTarget`:** `null` means no weekly schedule, as for the Office Workout.

## A Session (in history.json and the export)

```json
{
  "id": "2b1c0f9e-…",
  "workout": "main",
  "day": "day-2",
  "location": "gym",
  "date": "2026-12-01",
  "startedAt": "2026-12-01T18:05:00-07:00",
  "imported": false,
  "seq": null,
  "supersetOrder": [1, 3, 2, 4],
  "swapped": [2],
  "entries": [
    {
      "exercise": "dumbbell-shoulder-press",
      "superset": 1,
      "part": "b",
      "insteadOf": "machine-shoulder-press",
      "sets": [
        { "weight": 20, "reps": 10 },
        { "weight": 20, "reps": 10 },
        { "weight": 20, "reps": 9 }
      ],
      "call": "could-up",
      "note": ""
    },
    {
      "exercise": "banded-wide-grip-pull-up",
      "superset": 2,
      "part": "a",
      "insteadOf": null,
      "sets": [{ "weight": 0, "reps": 8, "band": "green, from knees" }],
      "call": null,
      "note": "Focus on eccentric"
    }
  ],
  "note": ""
}
```

**Field notes:**
- **`supersetOrder`:** the Superset numbers in the order Eric did them.
- **`swapped`:** the Supersets where B was done before A.
- **`insteadOf`:** the main Exercise, set when another Exercise was done in its place: a listed Alternative or any other Exercise.
- **`call`:** `up`, or `null` for no Call, which means repeat the same weight. `could-up` appears only in imported history.
- **`nextWeight`:** with `up`, the weight to start at next time. It defaults to the top weight plus 5 lb for `plates-per-side` and `dumbbells-per-hand`, and plus 10 lb for `lbs`.
- **Imported Sessions:** `"imported": true`, `"date": null` and `"startedAt": null`, with `seq` giving their order (1 is the oldest). They sort before every dated Session.

## The files

- **`routine.json`:** the routine object above. A routine update uses the same shape; the app matches it to the current routine by Exercise id and shows what's added, removed or changed.
- **`history.json`:** `{ "schemaVersion": 1, "sessions": [ … ] }`.
- **Export:** `{ "schemaVersion": 1, "exportedAt": "…", "routine": { … }, "sessions": [ … ] }`, overwritten after every Session. The repo's git history keeps older copies.
