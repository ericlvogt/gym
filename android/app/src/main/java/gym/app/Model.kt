package gym.app

import org.json.JSONArray
import org.json.JSONObject

/* The shapes in docs/data-shape.md, read and written with org.json. */

class Side(val exercise: String, var sets: Int, var lo: Int, var hi: Int)
class Superset(val a: Side, val b: Side) { fun side(p: Char) = if (p == 'a') a else b }
class Day(val id: String, val name: String, val supersets: List<Superset>)
class Workout(val id: String, val name: String, val weeklyTarget: Int?, val days: List<Day>)

class Exercise(
    val id: String,
    var name: String,
    val load: String,
    val perSide: Boolean,
    val alternatives: MutableList<String>,
    val settings: MutableMap<String, String>,
    val notes: MutableList<String>,
    var setup: List<String>?,
    /** True once Eric has edited the notes in the app: they then replace the notes from tips.md. */
    var notesEdited: Boolean = false,
)

class Routine(
    val routineVersion: String,
    val locations: JSONArray,
    val exercises: LinkedHashMap<String, Exercise>,
    val workouts: List<Workout>,
) {
    fun workout(id: String) = workouts.first { it.id == id }
}

class SetLog(val weight: Double, val reps: Int, val band: String? = null)

class Entry(
    val exercise: String,
    val superset: Int,
    val part: String,
    val insteadOf: String?,
    val sets: MutableList<SetLog>,
    var call: String?,
    var note: String,
    /** With an Up: the weight to start at next time. */
    var nextWeight: Double? = null,
)

class Session(
    val id: String,
    val workout: String,
    val day: String,
    val location: String,
    val date: String?,
    val startedAt: String?,
    val imported: Boolean,
    val seq: Int?,
    val supersetOrder: MutableList<Int>,
    val swapped: MutableList<Int>,
    val entries: MutableList<Entry>,
    var note: String,
)

private fun JSONArray.strings() = (0 until length()).map { getString(it) }
private fun JSONObject.optStr(k: String): String? = if (isNull(k) || !has(k)) null else getString(k)

object Json {
    fun routine(o: JSONObject): Routine {
        val ex = LinkedHashMap<String, Exercise>()
        val arr = o.getJSONArray("exercises")
        for (i in 0 until arr.length()) {
            val e = arr.getJSONObject(i)
            val st = e.optJSONObject("settings") ?: JSONObject()
            ex[e.getString("id")] = Exercise(
                id = e.getString("id"),
                name = e.getString("name"),
                load = e.optString("load", "lbs"),
                perSide = e.optBoolean("perSide", false),
                alternatives = e.optJSONArray("alternatives")?.strings()?.toMutableList() ?: mutableListOf(),
                settings = st.keys().asSequence().associateWith { st.getString(it) }.toMutableMap(),
                notes = e.optJSONArray("notes")?.strings()?.toMutableList() ?: mutableListOf(),
                setup = e.optJSONArray("setup")?.strings(),
                notesEdited = e.optBoolean("notesEdited", false),
            )
        }
        val ws = o.getJSONArray("workouts")
        val workouts = (0 until ws.length()).map { wi ->
            val w = ws.getJSONObject(wi)
            val ds = w.getJSONArray("days")
            Workout(
                id = w.getString("id"),
                name = w.getString("name"),
                weeklyTarget = if (w.isNull("weeklyTarget")) null else w.getInt("weeklyTarget"),
                days = (0 until ds.length()).map { di ->
                    val d = ds.getJSONObject(di)
                    val ss = d.getJSONArray("supersets")
                    Day(d.getString("id"), d.getString("name"), (0 until ss.length()).map { si ->
                        val s = ss.getJSONObject(si)
                        fun side(k: String): Side { val x = s.getJSONObject(k); val r = x.getJSONArray("reps")
                            return Side(x.getString("exercise"), x.getInt("sets"), r.getInt(0), r.getInt(1)) }
                        Superset(side("a"), side("b"))
                    })
                },
            )
        }
        return Routine(o.optString("routineVersion", "v2"), o.optJSONArray("locations") ?: JSONArray(), ex, workouts)
    }

    fun routine(r: Routine): JSONObject = JSONObject().apply {
        put("schemaVersion", 1)
        put("routineVersion", r.routineVersion)
        put("locations", r.locations)
        put("exercises", JSONArray().apply {
            r.exercises.values.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id); put("name", e.name); put("load", e.load); put("perSide", e.perSide)
                    put("alternatives", JSONArray(e.alternatives))
                    put("settings", JSONObject(e.settings as Map<*, *>))
                    if (e.notes.isNotEmpty()) put("notes", JSONArray(e.notes))
                    e.setup?.let { put("setup", JSONArray(it)) }
                    if (e.notesEdited) put("notesEdited", true)
                })
            }
        })
        put("workouts", JSONArray().apply {
            r.workouts.forEach { w ->
                put(JSONObject().apply {
                    put("id", w.id); put("name", w.name); put("weeklyTarget", w.weeklyTarget ?: JSONObject.NULL)
                    put("days", JSONArray().apply {
                        w.days.forEach { d ->
                            put(JSONObject().apply {
                                put("id", d.id); put("name", d.name)
                                put("supersets", JSONArray().apply {
                                    d.supersets.forEach { s ->
                                        fun side(x: Side) = JSONObject().apply { put("exercise", x.exercise); put("sets", x.sets); put("reps", JSONArray(listOf(x.lo, x.hi))) }
                                        put(JSONObject().apply { put("a", side(s.a)); put("b", side(s.b)) })
                                    }
                                })
                            })
                        }
                    })
                })
            }
        })
    }

    fun session(o: JSONObject): Session {
        val es = o.getJSONArray("entries")
        return Session(
            id = o.getString("id"),
            workout = o.getString("workout"),
            day = o.getString("day"),
            location = o.optString("location", "gym"),
            date = o.optStr("date"),
            startedAt = o.optStr("startedAt"),
            imported = o.optBoolean("imported", false),
            seq = if (o.isNull("seq") || !o.has("seq")) null else o.getInt("seq"),
            supersetOrder = (o.optJSONArray("supersetOrder") ?: JSONArray()).let { a -> (0 until a.length()).map { a.getInt(it) }.toMutableList() },
            swapped = (o.optJSONArray("swapped") ?: JSONArray()).let { a -> (0 until a.length()).map { a.getInt(it) }.toMutableList() },
            entries = (0 until es.length()).map { i ->
                val e = es.getJSONObject(i)
                val ss = e.getJSONArray("sets")
                Entry(
                    exercise = e.getString("exercise"),
                    superset = e.optInt("superset", 0),
                    part = e.optString("part", "a"),
                    insteadOf = e.optStr("insteadOf"),
                    sets = (0 until ss.length()).map { k -> val x = ss.getJSONObject(k); SetLog(x.getDouble("weight"), x.getInt("reps"), x.optStr("band")) }.toMutableList(),
                    call = e.optStr("call"),
                    note = e.optString("note", ""),
                    nextWeight = if (e.has("nextWeight") && !e.isNull("nextWeight")) e.getDouble("nextWeight") else null,
                )
            }.toMutableList(),
            note = o.optString("note", ""),
        )
    }

    fun session(s: Session): JSONObject = JSONObject().apply {
        put("id", s.id); put("workout", s.workout); put("day", s.day); put("location", s.location)
        put("date", s.date ?: JSONObject.NULL); put("startedAt", s.startedAt ?: JSONObject.NULL)
        put("imported", s.imported); put("seq", s.seq ?: JSONObject.NULL)
        put("supersetOrder", JSONArray(s.supersetOrder)); put("swapped", JSONArray(s.swapped))
        put("entries", JSONArray().apply {
            s.entries.forEach { e ->
                put(JSONObject().apply {
                    put("exercise", e.exercise); put("superset", e.superset); put("part", e.part)
                    put("insteadOf", e.insteadOf ?: JSONObject.NULL)
                    put("sets", JSONArray().apply { e.sets.forEach { x -> put(JSONObject().apply { put("weight", x.weight); put("reps", x.reps); x.band?.let { b -> put("band", b) } }) } })
                    put("call", e.call ?: JSONObject.NULL); put("note", e.note)
                    e.nextWeight?.let { put("nextWeight", it) }
                })
            }
        })
        put("note", s.note)
    }
}

fun fmtW(w: Double): String = if (w == Math.floor(w)) w.toLong().toString() else w.toString()

fun unitOf(load: String) = when (load) {
    "dumbbells-per-hand" -> "lb each hand"
    "plates-per-side" -> "lb per side"
    "bodyweight" -> "bodyweight"
    "band" -> "band"
    else -> "lb"
}

/** Default jump after an Up: 5 lb on each side for per-side lifts, 10 lb where one weight covers both sides. */
fun upStep(load: String) = when (load) {
    "plates-per-side", "dumbbells-per-hand" -> 5.0
    "bodyweight", "band" -> 0.0
    else -> 10.0
}

/** The +/− step for weight: 2.5 lb for every load, dumbbells included (issue #2). */
fun weightStep(load: String) = when (load) {
    "bodyweight", "band" -> 0.0
    else -> 2.5
}
