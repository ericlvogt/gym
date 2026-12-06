package gym.app

import android.os.SystemClock
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

/** FINISHED: every Superset is done or skipped, waiting for End workout. */
enum class Phase { SET, CALLS, FINISHED, DONE }

/**
 * One Session of workout mode on the Superset board. Supersets are never split; Swap is only
 * possible before a Superset starts; any Exercise can be done instead of the planned one.
 * Every logged set is written to the Store's draft at once, so nothing is lost if the app is killed;
 * the Session joins the saved Sessions only when Eric ends the workout and chooses Save.
 */
class WorkoutState(val store: Store, val workoutId: String, val day: Day) {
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
    /** With an Up: the weight to start at next time, per Exercise. */
    val nextWeight = mutableMapOf<String, Double>()
    /** A load changed on the setup screen, e.g. when the equipment can't do the planned weight. */
    private val loadOverride = mutableMapOf<String, Double>()
    private val ready = mutableSetOf<String>()
    var view: Char? = null
    var pendingW = 0.0; var pendingR = 0
    var phase = Phase.SET
    var confirmEnd = false
    var endedEarly = false
    var saved = false
    /** The order sets were logged in, so Undo takes back the most recent one. */
    /** Everything Undo can take back, newest last, with the rest clock as it stood before. */
    private sealed class Act(val i: Int) {
        class LoggedSet(i: Int, val p: Char, val restBefore: Long?) : Act(i)
        class SetUp(i: Int, val p: Char, val madeFirst: Boolean) : Act(i)
        class Skipped(i: Int, val restBefore: Long?, val phaseBefore: Phase, val posBefore: Int) : Act(i)
    }
    private val history = mutableListOf<Act>()
    private val skipped = mutableSetOf<Int>()
    fun wasSkipped(i: Int) = i in skipped
    /** A Superset being looked at from the strip, not the one in progress (null: none). */
    var peek: Int? = null
    var confirmSkip = false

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
        if (i in skipped) return null
        val (f, s) = parts(i)
        for (k in 0 until ss(i).a.sets) {
            if (logOf(i, f).size <= k) return f to k
            if (logOf(i, s).size <= k) return s to k
        }
        return null
    }
    fun ssDone(i: Int) = nextStep(i) == null

    /**
     * The set to pre-fill. The first set aims for the top of the range; later sets start at the reps
     * of this Session's last set, since a set to failure rarely beats the one before (issue #4).
     * Weight: this Session's last set, else last time's top weight, one step heavier if last time's Call was Up.
     */
    fun loadFor(i: Int, p: Char): Pair<Double, Int> {
        val id = exId(i, p); val side = ss(i).side(p); val e = ex(i, p)
        logOf(i, p).lastOrNull()?.let { return it.weight to it.reps }
        loadOverride["$i$p"]?.let { return it to side.hi }
        val last = store.lastEntry(id) ?: return 0.0 to side.hi
        val top = last.sets.maxOf { it.weight }
        return (if (last.call == "up") last.nextWeight ?: (top + upStep(e.load)) else top) to side.hi
    }

    /** Every set of this Exercise reached the top of its rep range: the only time the app suggests Up. */
    fun hitTop(i: Int, p: Char): Boolean { val side = ss(i).side(p); val l = logOf(i, p)
        return l.size >= side.sets && l.all { it.reps >= side.hi } }

    private fun loadPending() { nextStep()?.let { (p, _) -> val (w, r) = loadFor(cur(), p); pendingW = w; pendingR = r } }

    /** Set up ✓. The first Exercise set up in a Superset becomes its first Exercise (this replaces Swap A/B). */
    fun markReady(i: Int, p: Char) {
        val makeFirst = !touched(i) && p != parts(i).first
        if (makeFirst) { swapped += i; syncSwapped() }
        ready += "$i$p"; history += Act.SetUp(i, p, makeFirst); view = null; loadPending()
    }
    private fun syncSwapped() { session.swapped.clear(); session.swapped += swapped.map { it + 1 } }
    fun touched(i: Int = cur()) = started(i) || "${i}a" in ready || "${i}b" in ready

    fun adjustLoad(i: Int, p: Char, d: Int) {
        loadOverride["$i$p"] = (loadFor(i, p).first + d * weightStep(ex(i, p).load)).coerceAtLeast(0.0); loadPending()
    }

    fun adjust(weight: Boolean, d: Int) {
        val (p, _) = nextStep() ?: return
        if (weight) pendingW = (pendingW + d * weightStep(ex(cur(), p).load)).coerceAtLeast(0.0)
        else pendingR = (pendingR + d).coerceAtLeast(0)
    }

    /** Logs the highlighted set. Returns the rest end time if this set starts a 2:00 rest. */
    fun logSet(restBefore: Long? = null): Long? {
        val i = cur(); val (p, _) = nextStep(i) ?: return null
        if (!started(i)) session.supersetOrder += i + 1
        val e = ex(i, p)
        logOf(i, p) += SetLog(pendingW, pendingR, if (e.load == "band") e.settings["gym"] else null)
        history += Act.LoggedSet(i, p, restBefore)
        view = null
        var restEnd: Long? = null
        // Rest runs between rounds inside a Superset only: none after its last set (Eric, 2026-11-29).
        if (ssDone(i)) phase = Phase.CALLS
        else if (p == parts(i).second) restEnd = SystemClock.elapsedRealtime() + RestClock.restMs
        loadPending(); sync()
        return restEnd
    }

    /** Undo takes back the last thing done in the current Superset (a set, a Set up ✓), or the last Skip. */
    fun canUndo() = history.lastOrNull()?.let { it is Act.Skipped || it.i == cur() } ?: false

    /** Result of an Undo: whether the rest clock should change, and to what end time (null = no rest). */
    class Undone(val what: String, val changeClock: Boolean, val restEnd: Long?)

    fun undo(): Undone? {
        if (!canUndo()) return null
        return when (val a = history.removeAt(history.size - 1)) {
            is Act.LoggedSet -> {
                val x = logOf(a.i, a.p).removeAt(logOf(a.i, a.p).size - 1)
                if (!started(a.i)) session.supersetOrder.remove(a.i + 1)
                phase = Phase.SET; view = a.p
                pendingW = x.weight; pendingR = x.reps
                sync(); Undone("Set taken back. Its numbers are in the stepper.", true, a.restBefore)
            }
            is Act.SetUp -> {
                ready -= "${a.i}${a.p}"
                if (a.madeFirst) { swapped -= a.i; syncSwapped() }
                view = a.p; loadPending()
                Undone("Setup taken back.", false, null)
            }
            is Act.Skipped -> {
                skipped -= a.i; pos = a.posBefore; phase = a.phaseBefore; loadPending(); sync()
                Undone("Superset brought back.", true, a.restBefore)
            }
        }
    }

    /** Skip the rest of the current Superset. Calls for what was logged, else straight to the next one. */
    fun skip(restBefore: Long?) {
        val i = cur(); if (ssDone(i)) return
        history += Act.Skipped(i, restBefore, phase, pos)
        skipped += i; confirmSkip = false
        if (started(i)) { phase = Phase.CALLS; sync() } else nextSuperset()
    }

    /** Correct a logged set in place. */
    fun editSet(i: Int, p: Char, k: Int, weight: Double, reps: Int) {
        val l = logOf(i, p); if (k !in l.indices) return
        l[k] = SetLog(weight.coerceAtLeast(0.0), reps.coerceAtLeast(0), l[k].band); sync()
    }

    /** Up on or off. Turning it on sets next time's weight to this Session's top weight plus the default step. */
    fun toggleUp(i: Int, p: Char) {
        val id = exId(i, p)
        if (calls[id] == "up") { calls[id] = null; nextWeight.remove(id) }
        else { calls[id] = "up"; val top = logOf(i, p).maxOfOrNull { it.weight } ?: 0.0; nextWeight[id] = top + upStep(ex(i, p).load) }
        sync()
    }
    fun adjustNext(i: Int, p: Char, d: Int) {
        val id = exId(i, p); val cur = nextWeight[id] ?: return
        nextWeight[id] = (cur + d * weightStep(ex(i, p).load)).coerceAtLeast(0.0); sync()
    }

    /** True when no Superset after this one is left to do. */
    fun isLast() = order.drop(pos + 1).none { !ssDone(it) }

    fun nextSuperset() {
        if (isLast()) { phase = Phase.FINISHED; return }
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

    /** End workout: Save adds the Session to the saved Sessions; Discard drops it. Either way the draft goes. */
    fun finish(save: Boolean) {
        endedEarly = phase != Phase.FINISHED && !(phase == Phase.CALLS && isLast())
        phase = Phase.DONE; build()
        saved = save && session.entries.isNotEmpty()
        if (saved) store.upsert(session)
        store.clearDraft()
    }

    fun setCount() = log.values.sumOf { it.size }

    /** Rebuilds the Session's entries from what has been logged and saves it as the draft. */
    private fun sync() {
        build()
        if (session.entries.isNotEmpty()) store.saveDraft(session) else store.clearDraft()
    }

    private fun build() {
        session.entries.clear()
        for (i in order) for (p in listOf('a', 'b')) {
            val l = logOf(i, p); if (l.isEmpty()) continue
            val id = exId(i, p)
            session.entries += Entry(id, i + 1, p.toString(), if (id != ss(i).side(p).exercise) ss(i).side(p).exercise else null,
                l.toMutableList(), calls[id], "", if (calls[id] == "up") nextWeight[id] else null)
        }
    }
}
