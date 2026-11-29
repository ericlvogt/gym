---
id: 01
title: What does the evidence say about the routine?
parent: map
labels: [wayfinder:research]
status: closed
assignee: claude
blocked_by: []
---

## Question

Against Eric's current 3-day full-body routine (`C:\Users\ericl\Downloads\gym-routine.txt`), what do high-trust sources say about:

1. **Weekly volume:** sets per muscle group per week, given the current set counts, for hypertrophy.
2. **Superset pairing:** which pairs do not compete for the same muscles or grip, and which current pairs do.
3. **Order within a Day:** where compounds versus isolation work belong.
4. **Replacements:** better options for face pulls (Eric's note: "maybe find a different exercise") and for the oblique work (Russian twists, "doesn't feel loaded on obliques").
5. **Ab work on Day 1:** whether that slot is redundant.
6. **Form cues:** 2–3 per Exercise.

**Constraints:**
- Exactly 3 days.
- At most 4 Supersets per Day; fewer is fine.
- About 60–75 minutes.
- 2:00 rest between superset rounds.
- Exercises within a Superset should use equipment close together.

**Output:** proposals for routine v2, not decisions.

Findings: [research/routine-evidence.md](../research/routine-evidence.md).

## Resolution

Findings are in [research/routine-evidence.md](../research/routine-evidence.md) (commit 57e7a27). The 2–3 form cues per Exercise are there too, folding in Eric's own notes. The weakest evidence is for the face-pull and oblique replacements, which rest on muscle-activation and mechanics studies rather than growth studies, and for supersets, which rest on 2 long-term studies.

1. **Weekly volume.**
   - Counted as Pelland 2026 does: direct sets 1, indirect 0.5. 4 sets a week is the minimum for growth and 5–10 the efficient range.
   - Most muscles already sit in the efficient range. The low points are side delts (4.5), hamstrings (6) and calves (6).
   - **Proposal:** add a 4th set of lateral raises and of leg curls, both on Day 2.
2. **Superset pairing.**
   - Supersets give the same growth in less time (Zhang 2025). Avoid pairs that hit the same muscle.
   - Grip clashes:
     - Day 2 RDL with face pull.
     - Day 2 leg curl with hanging knee raise, because the hang comes after pull-ups, RDLs and face pulls.
   - Caveat: the Day 3 split squat with Bayesian curl will clash for grip once the split squat is loaded with dumbbells.
3. **Order within a Day.**
   - Order barely changes growth (Nunes 2021); whatever comes first gets the most strength gain.
   - The current order is already right: compounds first, abs last.
   - **Proposal:** keep it.
4. **Replacements.**
   - **Face pull → reverse pec deck, neutral grip, 3×12–15.** This also removes the grip clash with RDLs.
   - **Russian twist → cable woodchop, high to low, 3×10–15 per side.**
   - **Hanging knee raise → captain's-chair or strap knee raise.**
   - **Back to the overhead cable triceps extension instead of the one-arm pushdown.** Overhead work grew the triceps about 1.4× more (Maeo 2023). Keep the pushdown if the switch was for elbow or shoulder comfort.
5. **Ab work on Day 1.**
   - Not redundant: the three ab slots train different functions. Abs total 6 sets a week.
   - If time ever needs cutting, drop the Day 1 crunch first.
6. **Form cues:** in the findings file.

**Proposed v2:** the same 12 Supersets in the same order, with these changes:
- Day 1, Superset 4B → overhead cable triceps extension
- Day 2, Superset 1B → reverse pec deck
- Day 2, Superset 3B → lateral raise, 4 sets
- Day 2, Superset 4A → leg curl, 4 sets
- Day 2, Superset 4B → captain's-chair or strap knee raise
- Day 3, Superset 4B → cable woodchop
- Preacher curl → 3 sets

All of these are proposals; [Approve routine v2](03-approve-routine-v2.md) decides them.
