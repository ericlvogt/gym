"""Convert Eric's old text log (gym-routine.txt) into history.json.

Usage:
    python -I scripts/import_old_log.py [LOG] [--out history.json] [--align right|left]

The shape is docs/data-shape.md: undated, imported Sessions with seq 1 = oldest.

How the log is read
-------------------
- The log is per Exercise, not per visit. Each Exercise's entries are kept in
  order under its Superset slot (number + A/B from the log's own header), and
  the k-th entry of every slot on a Day goes into that Day's k-th Session.
- --align right (default): slots are lined up on their LAST entry, because the
  log ends at the present for every Exercise and several Exercises were added
  later ("Baseline needed"). Days are lined up the same way, so Day 3's few
  Sessions sit at the end, next to the latest Day 1 and Day 2 Sessions.
  --align left lines everything up on the first entry instead.
- Sessions are ordered by round, then Day (Day 1, Day 2, Day 3), and the Office
  Sessions (Lower, Upper) come after all main Sessions.
- Text: `W lbs N x(s x r)` = N Sessions of s x r at W, placed before the explicit
  entries that follow. `10, 10, 10.` = one Session. A weight carries forward
  within an Exercise; a weight inside a Session changes the weight per Set.
  "Up" / "Could up" are Calls on the Session before them; other remarks are that
  Session's note. Lines under a header before the first entry are form notes
  or settings and are skipped. Every other line must be classified below, or
  the script stops.
"""

import argparse
import json
import re
import sys
import uuid
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
DEFAULT_LOG = Path(r"C:\Users\ericl\Downloads\gym-routine.txt")

# The pull-up line starts "30x(3x8)" with no weight. Eric confirmed it is not a
# typo: 30 Sessions of 3 x 8 while he struggled to progress (2026-11-29).
PULLUP_SHORTHAND_SESSIONS = 30

# Exact text rewrites applied before parsing, each an interpretation to review.
REWRITES = [
    # Pull-up shorthand, see above.
    ("30x(3x8).", f"{PULLUP_SHORTHAND_SESSIONS}x(3x8)."),
    # Russian twist: "15, 16 too easy. 15." read as one Session of 15, 16, 15
    # with the note "too easy" (not 15, 16 plus a 1-Set Session).
    ("15, 16 too easy. 15.", "15, 16, 15 too easy."),
]

# Main Workout: the log's header slot -> Exercise id.
HEADERS = {
    ("day-1", 1, "a"): "barbell-squat",
    ("day-1", 1, "b"): "lat-pulldown",
    ("day-1", 2, "a"): "flat-bench-press",
    ("day-1", 2, "b"): "preacher-curl",
    ("day-1", 3, "a"): "leg-extension",
    ("day-1", 3, "b"): "calf-raise-leg-press",
    ("day-1", 4, "a"): "cable-crunch",
    ("day-1", 4, "b"): "overhead-cable-triceps-extension",
    ("day-2", 1, "a"): "romanian-deadlift",
    ("day-2", 1, "b"): "face-pull",
    ("day-2", 2, "a"): "banded-wide-grip-pull-up",
    ("day-2", 2, "b"): "machine-shoulder-press",
    ("day-2", 3, "a"): "hip-thrust",
    ("day-2", 3, "b"): "cable-lateral-raise",
    ("day-2", 4, "a"): "seated-leg-curl",
    ("day-2", 4, "b"): "hanging-knee-raise",
    ("day-3", 1, "a"): "leg-press",
    ("day-3", 1, "b"): "calf-raise-leg-press",
    ("day-3", 2, "a"): "dumbbell-incline-press",
    ("day-3", 2, "b"): "seated-machine-row",
    ("day-3", 3, "a"): "bulgarian-split-squat",
    ("day-3", 3, "b"): "bayesian-cable-curl",
    ("day-3", 4, "a"): "cable-chest-fly",
    # Header says "Cable Crunch", but only Russian twists were logged.
    ("day-3", 4, "b"): "russian-twist",
}

# Lines (after stripping) that the generic rules can't classify.
#   ("switch", id)            -> this slot's Exercise from here on; line not history
#   ("data", id, prefix)      -> this line only belongs to id; drop prefix, parse the rest
#   ("prefix", prefix)        -> drop prefix, parse the rest for the current Exercise
#   ("remark",)               -> note on the Session before it
#   ("skip",)                 -> not history
LINES = {
    # Settings lines that start with a digit
    "1 below 6": ("skip",),
    "12 visible": ("skip",),
    # Day 1 2B
    "Slow it down full range.": ("remark",),
    # Day 1 4B
    "Single cable 62.5lbs 7x(3x12). Push for 13-15 reps.": ("prefix", "Single cable"),
    "Cable one arm push down": ("switch", "one-arm-reverse-grip-pushdown"),
    "Set at top": ("skip",),
    # Day 2 1A
    "Don't forget to bend over more before bending knees.": ("remark",),
    # Day 2 2B: the dumbbell Sessions came first, when dumbbells were the main Exercise
    "Free weights 15lbs 12, 12, 12. 12, 12, 12. 12, 12, 12. Maxed range, increase to next DB increment.":
        ("data", "dumbbell-shoulder-press", "Free weights"),
    # Day 3 4B
    "Russian twists 10-15reps baseline 20 reps (40 touches) unweighted": ("switch", "russian-twist"),
}

# Office Workout: line prefix -> Exercise id (slot comes from routine.json).
OFFICE = [
    ("Squats set at 3", "barbell-squat"),
    ("Crunch Leg bicycles", "bicycle-crunch"),
    ("Walking Lunges", "walking-lunge"),
    ("Ab leg raise", "lying-leg-raise"),
    ("Hamstring curls", "seated-leg-curl"),
    ("Russian twists ab hold", "russian-twist-hold"),
    # The office calf raise is bodyweight, so it is not the leg-press calf raise (Eric, 2026-11-29).
    ("Calf raise", "calf-raise"),
    ("Leg extensions", "leg-extension"),
    ("Lat front bar raise (close to body)", "front-bar-raise"),
    ("Dumbbell lat raise", "dumbbell-lateral-raise"),
    ("Dumbbell shoulder press", "dumbbell-shoulder-press"),
    ("Tricep kickbacks", "dumbbell-triceps-kickback"),
    ("Seated bicep curls", "seated-dumbbell-curl"),
    ("Bench dips unweighted to failure", "bench-dip"),
    ("Shoulder shrugs", "shoulder-shrug"),
    ("Hammer curls", "hammer-curl"),
]
# Notes taken from an office line's name part.
OFFICE_NOTES = {"bench-dip": "Unweighted, to failure"}

# Extra fields on every Set of an Exercise (main Workout).
SET_EXTRA = {"banded-wide-grip-pull-up": {"band": "green, from knees"}}

DAY_ORDER = {"main": ["day-1", "day-2", "day-3"], "office": ["lower", "upper"]}
LOCATION = {"main": "gym", "office": "office"}

TOKEN = re.compile(
    r"(?P<short>(?P<n>\d+)x\((?P<s>\d+)x(?P<r>\d+)\))"
    r"|(?P<w>\d+(?:\.\d+)?)lbs"
    r"|(?P<w0>no weight|weightless)"
    r"|(?P<num>\d+)"
    r"|(?P<comma>,)"
    r"|(?P<ws>\s+)",
    re.I,
)
CALL_PREFIX = re.compile(r"(could up|up)\b[\s,]*", re.I)
CALL_SUFFIX = re.compile(r"\s+(could up|up)$", re.I)
HEADER = re.compile(r"^(\d)([AB])\.\s")


class Slot:
    """One Exercise place in a Day; holds its entries in log order."""

    def __init__(self, superset, part, exercise):
        self.superset, self.part, self.exercise = superset, part, exercise
        self.entries = []
        self.weight = 0.0  # carries forward between Sessions

    def new_entry(self, exercise=None):
        e = {"exercise": exercise or self.exercise, "sets": [], "call": None, "notes": []}
        self.entries.append(e)
        return e

    def last(self, what):
        if not self.entries:
            sys.exit(f"{what} with no Session before it in {self.exercise}")
        return self.entries[-1]


def set_call(entry, word):
    call = "could-up" if word.lower().startswith("could") else "up"
    if entry["call"] and entry["call"] != call:
        sys.exit(f"two Calls on one entry: {entry}")
    entry["call"] = call


def add_note(entry, text):
    text = text.strip(" ,.")
    if text:
        entry["notes"].append(text)


def parse_data(slot, text, exercise=None):
    """Parse a data line for slot. exercise overrides the slot's Exercise for this line."""
    weight = slot.weight
    for sentence in re.split(r"\.(?=\s|$)", text):
        s = sentence.strip()
        if not s:
            continue
        m = CALL_PREFIX.match(s)
        if m:
            set_call(slot.last("Call"), m.group(1))
            s = s[m.end():]
            if not s:
                continue
        first = TOKEN.match(s)
        if not first or first.lastgroup in ("comma", "ws"):
            # A remark: note on the Session before it, maybe ending in a Call.
            entry = slot.last(f"Remark {s!r}")
            m = CALL_SUFFIX.search(s)
            if m and m.group(1).lower() == "could up":
                set_call(entry, m.group(1))
                s = s[: m.start()]
            add_note(entry, s)
            continue
        entry, pre_note, pos = None, None, 0
        while pos < len(s):
            m = TOKEN.match(s, pos)
            if not m:
                if entry is None:
                    # Text after a weight, before the reps: a note on this Session.
                    nxt = re.search(r"\d", s[pos:])
                    end = pos + nxt.start() if nxt else len(s)
                    pre_note = s[pos:end]
                    pos = end
                    continue
                add_note(entry, s[pos:])  # text after the reps: note on this Session
                break
            pos = m.end()
            kind = m.lastgroup
            if kind == "short":
                if entry is not None:
                    sys.exit(f"shorthand inside a Session: {s!r}")
                for _ in range(int(m["n"])):
                    e = slot.new_entry(exercise)
                    e["sets"] = [{"weight": weight, "reps": int(m["r"])} for _ in range(int(m["s"]))]
            elif kind == "w":
                weight = float(m["w"])
            elif kind == "w0":
                weight = 0.0
            elif kind == "num":
                if entry is None:
                    entry = slot.new_entry(exercise)
                    if pre_note:
                        add_note(entry, pre_note)
                entry["sets"].append({"weight": weight, "reps": int(m["num"])})
    slot.weight = weight


def clean(line):
    return line.replace("\u200b", "").replace("\ufeff", "").strip()


def is_data(line):
    return bool(re.match(r"(\d|up\b|could up\b|no weight|weightless)", line, re.I))


def parse_log(text, routine):
    for old, new in REWRITES:
        if text.count(old) != 1:
            sys.exit(f"rewrite target not found exactly once: {old!r}")
        text = text.replace(old, new)

    office_slots = {}
    for day in next(w for w in routine["workouts"] if w["id"] == "office")["days"]:
        for i, ss in enumerate(day["supersets"], 1):
            for part in ("a", "b"):
                office_slots[(day["id"], ss[part]["exercise"])] = (i, part)

    days = {}  # (workout, day) -> {(superset, part): Slot}
    workout, day, slot, seen_data = "main", None, None, False
    for raw in text.splitlines():
        line = clean(raw)
        if not line:
            continue
        m = re.fullmatch(r"Day (\d)", line)
        if m:
            workout, day, slot = "main", f"day-{m[1]}", None
            continue
        if line.startswith("With ") and line.endswith("@ office"):
            workout, day, slot = "office", None, None
            continue
        if workout == "office" and line in ("Lower", "Upper"):
            day, slot = line.lower(), None
            continue
        slots = days.setdefault((workout, day), {})

        if workout == "main":
            m = HEADER.match(line)
            if m:
                key = (day, int(m[1]), m[2].lower())
                slot = slots.setdefault(key[1:], Slot(key[1], key[2], HEADERS[key]))
                seen_data = False
                continue
            rule = LINES.get(line)
            if rule:
                kind = rule[0]
                if kind == "switch":
                    slot.exercise, slot.weight, seen_data = rule[1], 0.0, False
                elif kind == "data":
                    saved = slot.weight
                    slot.weight = 0.0
                    parse_data(slot, line[len(rule[2]):], exercise=rule[1])
                    slot.weight = saved
                    seen_data = True
                elif kind == "prefix":
                    parse_data(slot, line[len(rule[1]):])
                    seen_data = True
                elif kind == "remark":
                    add_note(slot.last(f"Remark {line!r}"), line)
                continue
            if is_data(line):
                parse_data(slot, line)
                seen_data = True
                continue
            if seen_data:
                sys.exit(f"unclassified line after entries: {line!r}")
            continue  # form note or setting under a header

        # Office
        for prefix, ex in OFFICE:
            if line.startswith(prefix):
                ss, part = office_slots[(day, ex)]
                slot = slots.setdefault((ss, part), Slot(ss, part, ex))
                slot.weight = 0.0
                before = len(slot.entries)
                parse_data(slot, line[len(prefix):])
                for e in slot.entries[before:]:
                    if ex in OFFICE_NOTES:
                        e["notes"].insert(0, OFFICE_NOTES[ex])
                break
        else:
            if slot is not None and is_data(line):
                parse_data(slot, line)
            else:
                sys.exit(f"unclassified office line: {line!r}")
    return days


def build_sessions(days, align):
    placed = []  # (workout rank, round, day rank, session dict)
    for w_rank, workout in enumerate(("main", "office")):
        counts = {d: max((len(s.entries) for s in days.get((workout, d), {}).values()), default=0)
                  for d in DAY_ORDER[workout]}
        rounds = max(counts.values())
        for d_rank, d in enumerate(DAY_ORDER[workout]):
            n = counts[d]
            if not n:
                continue
            sessions = [[] for _ in range(n)]
            for (ss, part), slot in sorted(days[(workout, d)].items()):
                offset = n - len(slot.entries) if align == "right" else 0
                for j, e in enumerate(slot.entries):
                    extra = SET_EXTRA.get(e["exercise"], {}) if workout == "main" else {}
                    sessions[offset + j].append({
                        "exercise": e["exercise"],
                        "superset": ss,
                        "part": part,
                        "insteadOf": None,
                        "sets": [{"weight": num(st["weight"]), "reps": st["reps"], **extra}
                                 for st in e["sets"]],
                        "call": e["call"],
                        "note": "; ".join(e["notes"]),
                    })
            first_round = rounds - n if align == "right" else 0
            for i, entries in enumerate(sessions):
                placed.append((w_rank, first_round + i, d_rank, {
                    "workout": workout, "day": d, "location": LOCATION[workout], "entries": entries}))
    placed.sort(key=lambda p: p[:3])
    out = []
    for seq, (*_, s) in enumerate(placed, 1):
        out.append({
            "id": str(uuid.uuid5(uuid.NAMESPACE_URL, f"gym-history-import/{seq}")),
            "workout": s["workout"],
            "day": s["day"],
            "location": s["location"],
            "date": None,
            "startedAt": None,
            "imported": True,
            "seq": seq,
            "supersetOrder": sorted({e["superset"] for e in s["entries"]}),
            "swapped": [],
            "entries": s["entries"],
            "note": "",
        })
    return out


def num(x):
    return int(x) if float(x).is_integer() else x


def validate(sessions, routine):
    ids = {e["id"]: e for e in routine["exercises"]}
    problems = []
    for s in sessions:
        for e in s["entries"]:
            if e["exercise"] not in ids:
                problems.append(f"seq {s['seq']}: unknown exercise {e['exercise']}")
            if not e["sets"]:
                problems.append(f"seq {s['seq']}: {e['exercise']} has no Sets")
            for st in e["sets"]:
                if not isinstance(st["weight"], (int, float)) or not isinstance(st["reps"], int):
                    problems.append(f"seq {s['seq']}: bad Set {st}")
    return problems


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("log", nargs="?", default=str(DEFAULT_LOG))
    ap.add_argument("--out", default=str(REPO / "history.json"))
    ap.add_argument("--align", choices=("right", "left"), default="right")
    args = ap.parse_args()

    routine = json.loads((REPO / "routine.json").read_text(encoding="utf-8"))
    text = Path(args.log).read_text(encoding="utf-8-sig")
    sessions = build_sessions(parse_log(text, routine), args.align)
    # The leg-press calf raise is always weighted (Eric, 2026-11-29). The log's "Weightless 30, 30, 30"
    # Sessions under that header were the standing bodyweight calf raise, so they move to that Exercise.
    for s in sessions:
        for e in s["entries"]:
            if e["exercise"] == "calf-raise-leg-press" and all(x["weight"] == 0 for x in e["sets"]):
                e["exercise"] = "calf-raise"
    problems = validate(sessions, routine)
    if problems:
        sys.exit("\n".join(problems))
    Path(args.out).write_text(
        json.dumps({"schemaVersion": 1, "sessions": sessions}, indent=2) + "\n", encoding="utf-8")

    # Summary
    per_day, per_ex = {}, {}
    for s in sessions:
        k = f"{s['workout']}/{s['day']}"
        per_day[k] = per_day.get(k, 0) + 1
        for e in s["entries"]:
            per_ex[e["exercise"]] = per_ex.get(e["exercise"], 0) + 1
    print(f"wrote {args.out}: {len(sessions)} Sessions (align={args.align})")
    for k, v in per_day.items():
        print(f"  {k}: {v} Sessions")
    for k, v in sorted(per_ex.items()):
        print(f"  {k}: {v} entries")


if __name__ == "__main__":
    main()
