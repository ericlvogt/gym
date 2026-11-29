---
id: 04
title: When should the app suggest Up or Could up?
parent: map
labels: [wayfinder:grilling]
status: open
assignee:
blocked_by: [03]
---

## Question

What rule makes the app suggest a Call after an Exercise?
- **When to suggest:** when does it suggest Up, when Could up, and when Hold?
- **Weight steps:** how big a step is, per Exercise or per machine (e.g. 2.5 lb cable steps, 5 lb dumbbell steps).
- **Next target:** when weight goes up, the rep target resets to the bottom of the range.
- **Misses:** what happens when Eric misses reps.
- **Different set counts:** how "2–3 sets" ranges count.

Eric always confirms, and can set any Call himself.

Context from routine v2: the logs show long plateaus at the top of the range, and the rule should catch these:
- leg curl 80 lb × 15s for about 8 Sessions;
- lat pulldown 130 × 10s for about 10;
- hip thrust 70 × 12s for 6;
- one-arm pushdown 12.5 × 12s for about 7.

Load advice from the old log, which [tips.md](../tips.md) left out:
- Lateral raise: "If switching to DBs, drop to 10lbs."
- Bayesian curl: "Focus on adding reps before increasing weight."
- Incline press: "start 45-50lbs".
- Shoulder press: "Maxed range, increase to next DB increment."
