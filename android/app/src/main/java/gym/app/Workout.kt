package gym.app

import android.os.SystemClock
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

enum class Phase { SET, CALLS, DONE }

/**
 * One Session of workout mode on the Superset board. Supersets are never split; Swap is only
 * possible before a Superset starts; any Exercise can be done instead of the planned one.
 * Every logged set is written to the Store at once, so nothing is lost if the app is killed.
 */
class WorkoutState(val store: Store, val workoutId: String, val day: Day, val practice: Boolean = false) {
    val session = Session(
        id = UUID.randomUUID().toString(), workout = workoutId, day = day.id, location = "gym",
        date = LocalDate.now().toString(), startedAt = OffsetDateTime.now().toString(),
        imported = false, seq = null, supersetOrder = mutableListOf(), swapped = mutableListOf(), entries = mutableListOf(), note = "",
    )
    val order = day.supersets.indices.toMutableList()
    var pos = 0
    private val swapped = mutableSetOf<Int>()
    private val instead = mutableMapOf<String, String>()
    private val log = mutableMapOf<String, MutableList<SetLog>>()
    val calls = mutableMapOf<String, String?>()
    private val ready = mutableSetOf<String>()
    var view: Char? = null
    var pendingW = 0.0; var pendingR = 0
    var phase = Phase.SET
    var confirmEnd = false
    var endedEarly = false
    /** The order sets were logged in, so Undo takes back the most recent one. */
    private val logOrder = mutableListOf<Pair<Int, Char>>()

    init { loadPending() }

    val routine get() = store.routine
    fun cur() = order[pos]
    fun ss(i: Int = cur()) = day.supersets[i]
    fun parts(i: Int = cur()) = if (i in swapped) 'b' to 'a' else 'a' to 'b'
    fun exId(i: Int, p: Char) = instead["$i$p"] ?: ss(i).side(p).exercise
    fun ex(i: Int, p: Char) = routine.exercises.getValue(exId(i, p))
    fun logOf(i: Int, p: Char) = log.getOrPut("$i$p") { mutableListOf() }
    fun started(i: Int = cur()) = logOf(i, 'a').isNotEmpty() || logOf(i, 'b').isNotEmpty()
    fun isReady(i: Int, p: Char) = "$i$p" in ready || logOf(i, p).isNotEmpty()
    fun doneCount() = order.count { ssDone(it) }

    /** The next set to log in Superset i: first Exercise k, then second Exercise k. */
    fun nextStep(i: Int = cur()): Pair<Char, Int>? {
        val (f, s) = parts(i)
        for (k in 0 until ss(i).a.sets) {
            if (logOf(i, f).size <= k) return f to k
            if (logOf(i, s).size <= k) return s to k
        }
        return null
    }
    fun ssDone(i: Int) = nextStep(i) == null

    /**
     * The set to pre-fill. Reps always aim for the top of the range (Eric trains each set to failure).
     * Weight: this Session's last set, else last time's top weight, one step heavier if last time's Call was Up.
     */
    fun loadFor(i: Int, p: Char): Pair<Double, Int> {
        val id = exId(i, p); val side = ss(i).side(p); val e = ex(i, p)
        logOf(i, p).lastOrNull()?.let { return it.weight to side.hi }
        val last = store.lastEntry(id) ?: return 0.0 to side.hi
        val top = last.sets.maxOf { it.weight }
        return (if (last.call == "up") top + weightStep(e.load) else top) to side.hi
    }

    /** Every set of this Exercise reached the top of its rep range: the only time the app suggests Up. */
    fun hitTop(i: Int, p: Char): Boolean { val side = ss(i).side(p); val l = logOf(i, p)
        return l.size >= side.sets && l.all { it.reps >= side.hi } }

    private fun loadPending() { nextStep()?.let { (p, _) -> val (w, r) = loadFor(cur(), p); pendingW = w; pendingR = r } }

    /** Set up ✓. The first Exercise set up in a Superset becomes its first Exercise (this replaces Swap A/B). */
    fun markReady(i: Int, p: Char) {
        if (!touched(i) && p != parts(i).first) { swapped += i; session.swapped.clear(); session.swapped += swapped.map { it + 1 } }
        ready += "$i$p"; view = null; loadPending()
    }
    fun touched(i: Int = cur()) = started(i) || "${i}a" in ready || "${i}b" in ready

    fun adjust(weight: Boolean, d: Int) {
        val (p, _) = nextStep() ?: return
        if (weight) pendingW = (pendingW + d * weightStep(ex(cur(), p).load)).coerceAtLeast(0.0)
        else pendingR = (pendingR + d).coerceAtLeast(0)
    }

    /** Logs the highlighted set. Returns the rest end time if this set starts a 2:00 rest. */
    fun logSet(): Long? {
        val i = cur(); val (p, _) = nextStep(i) ?: return null
        if (!started(i)) session.supersetOrder += i + 1
        val e = ex(i, p)
        logOf(i, p) += SetLog(pendingW, pendingR, if (e.load == "band") e.settings["gym"] else null)
        logOrder += i to p
        view = null
        var restEnd: Long? = null
        if (p == parts(i).second) restEnd = SystemClock.elapsedRealtime() + RestClock.restMs
        if (ssDone(i)) phase = Phase.CALLS
        loadPending(); sync()
        return restEnd
    }

    /** Undo is for the current Superset: it takes back its most recent set and puts those numbers back in the stepper. */
    fun canUndo() = logOrder.lastOrNull()?.first == cur()
    fun undo() {
        if (!canUndo()) return
        val (i, p) = logOrder.removeAt(logOrder.size - 1)
        val x = logOf(i, p).removeAt(logOf(i, p).size - 1)
        if (!started(i)) session.supersetOrder.remove(i + 1)
        phase = Phase.SET; view = p
        pendingW = x.weight; pendingR = x.reps
        sync()
    }

    /** Correct a logged set in place. */
    fun editSet(i: Int, p: Char, k: Int, weight: Double, reps: Int) {
        val l = logOf(i, p); if (k !in l.indices) return
        l[k] = SetLog(weight.coerceAtLeast(0.0), reps.coerceAtLeast(0), l[k].band); sync()
    }

    fun toggleCall(exerciseId: String, call: String) { calls[exerciseId] = if (calls[exerciseId] == call) null else call; sync() }

    fun nextSuperset() {
        if (order.drop(pos + 1).none { !ssDone(it) }) { finish(false); return }
        pos++; while (pos < order.size && ssDone(order[pos])) pos++
        phase = Phase.SET; loadPending()
    }

    /** Never split a Superset: if the current one has started, i goes right after it; if not, i goes now. */
    fun chooseNext(i: Int) {
        val c = cur(); if (i == c || ssDone(i)) return
        val st = started(c)
        order.remove(i); val ci = order.indexOf(c)
        order.add(if (st) ci + 1 else ci, i)
        pos = order.indexOf(if (st) c else i)
        if (!st) { phase = Phase.SET; loadPending() }
    }

    fun swap() { val i = cur(); if (started(i)) return
        if (!swapped.remove(i)) swapped += i
        session.swapped.clear(); session.swapped += swapped.map { it + 1 }; loadPending() }

    fun doInstead(p: Char, id: String) { val i = cur(); if (logOf(i, p).isNotEmpty()) return
        if (id == ss(i).side(p).exercise) instead.remove("$i$p") else instead["$i$p"] = id
        ready -= "$i$p"; loadPending() }

    fun finish(early: Boolean) { phase = Phase.DONE; endedEarly = early; sync() }

    fun setCount() = log.values.sumOf { it.size }

    /** Rebuilds the Session's entries from what has been logged and saves it. */
    private fun sync() {
        session.entries.clear()
        for (i in order) for (p in listOf('a', 'b')) {
            val l = logOf(i, p); if (l.isEmpty()) continue
            val id = exId(i, p)
            session.entries += Entry(id, i + 1, p.toString(), if (id != ss(i).side(p).exercise) ss(i).side(p).exercise else null,
                l.toMutableList(), calls[id], "")
        }
        if (practice) return
        if (session.entries.isNotEmpty()) store.upsert(session) else store.remove(session.id)
    }
}
