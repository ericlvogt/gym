import json
L, D, B, BW = "lbs", "dumbbells-per-hand", "band", "bodyweight"
ex = []
def e(id, name, load=L, perSide=False, alts=(), gym=None, office=None):
    s = {}
    if gym: s["gym"] = gym
    if office: s["office"] = office
    ex.append({"id": id, "name": name, "load": load, "perSide": perSide, "alternatives": list(alts), "settings": s})

# main Workout, routine v2 (settings from tips.md)
e("barbell-squat", "Barbell squat", load="plates-per-side", gym="1 below 11", office="Set to 3")
e("lat-pulldown", "Lat pulldown")
e("flat-bench-press", "Flat bench press", load="plates-per-side", gym="1 below 6")
e("preacher-curl", "Preacher curl", gym="Set at 7")
e("leg-extension", "Leg extension", gym="Leg L, back 3")
e("calf-raise-leg-press", "Calf raise (leg press)")
e("cable-crunch", "Cable crunch")
e("one-arm-reverse-grip-pushdown", "One-arm reverse-grip cable pushdown", perSide=True, gym="Pulley set at top")
e("romanian-deadlift", "Romanian deadlift", load="plates-per-side")
e("machine-shoulder-press", "Machine shoulder press", alts=["dumbbell-shoulder-press"], gym="Seat at 7")
e("banded-wide-grip-pull-up", "Banded wide-grip pull-up", load=B, gym="Green band, from the knees")
e("cable-reverse-fly", "Cable reverse fly", alts=["face-pull"], gym="Pulleys at shoulder height, cables crossed")
e("hip-thrust", "Hip thrust", load="plates-per-side")
e("cable-lateral-raise", "Cable lateral raise", perSide=True, alts=["dumbbell-lateral-raise"], gym="One below 14, cable behind the back, start with right")
e("seated-leg-curl", "Seated leg curl", gym="Back 6, leg pad L, -1")
e("hanging-knee-raise", "Hanging knee raise", load=BW)
e("leg-press", "Leg press", gym="Set at 3 showing")
e("dumbbell-incline-press", "Dumbbell incline press", load=D)
e("seated-machine-row", "Seated machine row", gym="Chest pad 7, seat 7")
e("bulgarian-split-squat", "Bulgarian split squat, dumbbells at sides", load=D, perSide=True)
e("bayesian-cable-curl", "Bayesian cable curl", gym="Set at 14")
e("cable-chest-fly", "Cable chest fly", gym="12 visible")
e("cable-woodchop", "Cable woodchop, high to low", perSide=True, alts=["russian-twist"])
# old Exercises kept with no Day
e("face-pull", "Face pull")
e("russian-twist", "Russian twist")
e("dumbbell-shoulder-press", "Dumbbell shoulder press", load=D)
e("overhead-cable-triceps-extension", "Overhead cable triceps extension", gym="Set at 10")
# Tarik office Exercises
e("bicycle-crunch", "Bicycle crunch", load=BW)
e("walking-lunge", "Walking lunge", load=D)
e("lying-leg-raise", "Leg raise", load=BW)
e("russian-twist-hold", "Russian twist hold", load=BW)
e("calf-raise", "Standing calf raise", load=BW)
e("front-bar-raise", "Front bar raise, close to body")
e("dumbbell-lateral-raise", "Dumbbell lateral raise", load=D)
e("dumbbell-triceps-kickback", "Dumbbell triceps kickback", load=D)
e("seated-dumbbell-curl", "Seated dumbbell curl", load=D)
e("bench-dip", "Bench dip", load=BW)
e("shoulder-shrug", "Shoulder shrug")
e("hammer-curl", "Hammer curl", load=D)

def ss(a, b): return {"a": {"exercise": a[0], "sets": a[1], "reps": a[2]}, "b": {"exercise": b[0], "sets": b[1], "reps": b[2]}}
main = [
  ("day-1", "Day 1", [
    ss(("barbell-squat", 3, [5, 8]), ("lat-pulldown", 3, [8, 12])),
    ss(("flat-bench-press", 3, [5, 8]), ("preacher-curl", 3, [10, 15])),
    ss(("leg-extension", 3, [10, 15]), ("calf-raise-leg-press", 3, [10, 15])),
    ss(("cable-crunch", 3, [12, 15]), ("one-arm-reverse-grip-pushdown", 3, [10, 15]))]),
  ("day-2", "Day 2", [
    ss(("romanian-deadlift", 3, [6, 10]), ("machine-shoulder-press", 3, [8, 12])),
    ss(("banded-wide-grip-pull-up", 3, [6, 10]), ("cable-reverse-fly", 3, [12, 15])),
    ss(("hip-thrust", 3, [8, 12]), ("cable-lateral-raise", 3, [12, 15])),
    ss(("seated-leg-curl", 3, [10, 15]), ("hanging-knee-raise", 3, [8, 15]))]),
  ("day-3", "Day 3", [
    ss(("leg-press", 3, [8, 12]), ("calf-raise-leg-press", 3, [10, 15])),
    ss(("dumbbell-incline-press", 3, [8, 12]), ("seated-machine-row", 3, [8, 12])),
    ss(("bulgarian-split-squat", 3, [8, 12]), ("bayesian-cable-curl", 3, [10, 15])),
    ss(("cable-chest-fly", 3, [12, 15]), ("cable-woodchop", 3, [10, 15]))]),
]
tarik = [
  ("lower", "Lower", [
    ss(("barbell-squat", 2, [5, 8]), ("bicycle-crunch", 2, [20, 20])),
    ss(("walking-lunge", 2, [10, 10]), ("lying-leg-raise", 2, [15, 15])),
    ss(("seated-leg-curl", 2, [10, 15]), ("russian-twist-hold", 2, [20, 20])),
    ss(("calf-raise", 2, [30, 30]), ("leg-extension", 2, [12, 12]))]),
  ("upper", "Upper", [
    ss(("front-bar-raise", 2, [10, 10]), ("dumbbell-lateral-raise", 2, [10, 10])),
    ss(("dumbbell-shoulder-press", 2, [10, 10]), ("dumbbell-triceps-kickback", 2, [12, 12])),
    ss(("seated-dumbbell-curl", 2, [12, 12]), ("bench-dip", 2, [17, 20])),
    ss(("shoulder-shrug", 2, [12, 12]), ("hammer-curl", 2, [12, 12]))]),
]
def days(lst): return [{"id": i, "name": n, "supersets": s} for i, n, s in lst]
r = {"schemaVersion": 1, "routineVersion": "v2",
     "locations": [{"id": "gym", "name": "Gym"}, {"id": "office", "name": "Office"}],
     "exercises": ex,
     "workouts": [{"id": "main", "name": "Full body", "weeklyTarget": 3, "days": days(main)},
                  {"id": "tarik", "name": "Tarik", "weeklyTarget": None, "days": days(tarik)}]}
# checks
ids = [x["id"] for x in ex]; assert len(ids) == len(set(ids))
for x in ex:
    for a in x["alternatives"]: assert a in ids
for w in r["workouts"]:
    for d in w["days"]:
        for s in d["supersets"]:
            for p in "ab": assert s[p]["exercise"] in ids, s[p]["exercise"]
used = {s[p]["exercise"] for w in r["workouts"] for d in w["days"] for s in d["supersets"] for p in "ab"}
print("exercises", len(ids), "unused:", [i for i in ids if i not in used])
open(r"C:\repos\gym\routine.json", "w", encoding="utf-8", newline="\n").write(json.dumps(r, indent=2, ensure_ascii=False) + "\n")
