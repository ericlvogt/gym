package gym.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt
import java.time.format.TextStyle as DateStyle

/* The screens outside a workout: Sessions, the Exercise catalog, and one Exercise over time (ticket 06). */

enum class Tab { HOME, SESSIONS, EXERCISES }

/** A screen pushed over the tabs (or over workout mode): Back pops it. */
sealed class Screen {
    /** A logged Session, shown as the workout board, read-only. ss and p pick the Superset and Exercise to open at. */
    class Sess(val id: String, val ss: Int? = null, val p: Char? = null) : Screen()
    class Ex(val id: String) : Screen()
}

/** One Exercise's entry in one Session. */
class Hist(val s: Session, val e: Entry) { val top: Double get() = e.sets.maxOf { it.weight } }

/** Sessions in the order they happened: the undated old log by its number, then dated ones (they came after). */
fun Store.ordered(): List<Session> = sessions.filter { it.date == null }.sortedBy { it.seq ?: 0 } + sessions.filter { it.date != null }.sortedBy { it.date }
fun Store.history(id: String): List<Hist> = ordered().flatMap { s -> s.entries.filter { it.exercise == id && it.sets.isNotEmpty() }.map { Hist(s, it) } }

fun dateLabel(s: Session, short: Boolean = false): String {
    val d = LocalDate.parse(s.date ?: return "Old log #${s.seq}")
    val m = d.month.getDisplayName(DateStyle.SHORT, Locale.US)
    return if (short) "$m ${d.dayOfMonth}" else "${d.dayOfWeek.getDisplayName(DateStyle.SHORT, Locale.US)}, $m ${d.dayOfMonth}"
}
fun Routine.dayOf(s: Session) = workouts.firstOrNull { it.id == s.workout }?.days?.firstOrNull { it.id == s.day }
fun Routine.dayName(s: Session) = "${workouts.firstOrNull { it.id == s.workout }?.name ?: s.workout} · ${dayOf(s)?.name ?: s.day}"
fun Routine.exName(id: String) = exercises[id]?.name ?: id
fun weekStart(): LocalDate { val t = LocalDate.now(); return t.minusDays((t.dayOfWeek.value - 1).toLong()) }
fun Session.thisWeek() = date != null && !LocalDate.parse(date).isBefore(weekStart())
fun weighted(load: String) = weightStep(load) > 0
fun setsText(load: String, sets: List<SetLog>): String = when {
    !weighted(load) -> sets.joinToString(", ") { "${it.reps}" } + " reps"
    sets.all { it.weight == sets[0].weight } -> "${fmtW(sets[0].weight)} × " + sets.joinToString(", ") { "${it.reps}" }
    else -> sets.joinToString(", ") { "${fmtW(it.weight)}×${it.reps}" }
}

/** Where an Exercise sits in the routines. */
class Use(val w: Workout, val d: Day, val k: Int, val p: Char, val side: Side)
fun Routine.uses(id: String) = workouts.flatMap { w -> w.days.flatMap { d -> d.supersets.flatMapIndexed { k, ss ->
    listOf('a', 'b').filter { ss.side(it).exercise == id }.map { Use(w, d, k, it, ss.side(it)) } } } }
fun Routine.useText(id: String): String {
    val u = uses(id)
    if (u.isNotEmpty()) return u.joinToString(", ") { (if (it.w.id == "main") "" else it.w.name + " · ") + "${it.d.name} ${it.k + 1}${it.p.uppercaseChar()}" }
    val of = exercises.values.firstOrNull { id in it.alternatives }
    return if (of != null) "Alternative to ${of.name}" else "Not in a routine"
}

/* ---------- Shared pieces ---------- */

/** The bottom bar, YouTube style: an icon over a small label, filled when its tab is open, outlined when not. */
@Composable fun Tabs(vm: AppVm) = Column(Modifier.fillMaxWidth().background(P.panel)) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(P.line))
    Row(Modifier.fillMaxWidth().height(64.dp)) {
        listOf(Tab.HOME to "Home", Tab.SESSIONS to "Sessions", Tab.EXERCISES to "Exercises").forEach { (t, l) ->
            val on = vm.tab == t
            val c = if (on) P.fg else P.muted
            Column(Modifier.weight(1f).fillMaxHeight().clickable { vm.tab = t; vm.stack.clear() }.semantics { contentDescription = l },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                NavIcon(t, on, c)
                Spacer(Modifier.height(4.dp))
                T(l, 12, if (on) FontWeight.SemiBold else FontWeight.Normal, c)
            }
        }
    }
}

/** A back arrow, drawn to match the tab icons: on the workout board it undoes the last set. */
@Composable fun BackArrow(c: Color) = Canvas(Modifier.size(24.dp)) {
    val u = size.width / 24f; val w = 2.2f * u
    drawLine(c, Offset(19.5f * u, 12f * u), Offset(5f * u, 12f * u), w, cap = StrokeCap.Round)
    drawPath(Path().apply { moveTo(11f * u, 5.5f * u); lineTo(4.5f * u, 12f * u); lineTo(11f * u, 18.5f * u) }, c,
        style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Hand-drawn 24 dp icons: a house, a calendar, a dumbbell. */
@Composable fun NavIcon(t: Tab, filled: Boolean, c: Color) {
    val bg = P.panel
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24f
        fun o(x: Float, y: Float) = Offset(x * u, y * u)
        val line = Stroke(1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun shape(p: Path) = if (filled) drawPath(p, c) else drawPath(p, c, style = line)
        fun rect(l: Float, t0: Float, r: Float, b: Float, rad: Float = 1f) = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(l * u, t0 * u, r * u, b * u, androidx.compose.ui.geometry.CornerRadius(rad * u))) }
        when (t) {
            Tab.HOME -> shape(Path().apply {
                moveTo(3f * u, 11f * u); lineTo(12f * u, 3.5f * u); lineTo(21f * u, 11f * u); lineTo(19f * u, 11f * u); lineTo(19f * u, 20.5f * u)
                lineTo(14.5f * u, 20.5f * u); lineTo(14.5f * u, 14.5f * u); lineTo(9.5f * u, 14.5f * u); lineTo(9.5f * u, 20.5f * u); lineTo(5f * u, 20.5f * u); lineTo(5f * u, 11f * u); close() })
            Tab.SESSIONS -> {
                shape(rect(3.5f, 5f, 20.5f, 20.5f, 2f))
                drawLine(if (filled) bg else c, o(3.5f, 10f), o(20.5f, 10f), 1.8f * u)
                drawLine(c, o(8f, 3f), o(8f, 7f), 1.8f * u, cap = StrokeCap.Round); drawLine(c, o(16f, 3f), o(16f, 7f), 1.8f * u, cap = StrokeCap.Round)
            }
            Tab.EXERCISES -> {
                shape(rect(4.5f, 7f, 8f, 17f)); shape(rect(16f, 7f, 19.5f, 17f))
                shape(rect(1.5f, 9.5f, 4.5f, 14.5f, 0.8f)); shape(rect(19.5f, 9.5f, 22.5f, 14.5f, 0.8f))
                drawLine(c, o(8f, 12f), o(16f, 12f), 2.2f * u)
            }
        }
    }
}

@Composable fun TopBar(vm: AppVm, title: String, sub: String?, upper: Boolean = true) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(P.sunk).border(1.dp, P.line, RoundedCornerShape(10.dp))
        .clickable { vm.back() }.semantics { contentDescription = "Back" }, contentAlignment = Alignment.Center) { T("‹", 26, FontWeight.Bold) }
    Column(Modifier.weight(1f)) { if (upper) H(title, 24) else T(title, 22, FontWeight.Bold); sub?.let { T(it, 13, color = P.muted) } }
}

@Composable fun Sec(text: String) = T(text, 13, FontWeight.SemiBold, P.muted, modifier = Modifier.padding(start = 2.dp, top = 4.dp))

@Composable fun Chip(text: String) = T(text, 13, FontWeight.SemiBold, P.ink,
    modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(P.soft).padding(horizontal = 8.dp, vertical = 2.dp))

/** The History › button on an Exercise card, in workout mode and in a past Session. */
@Composable fun HistoryBtn(onClick: () -> Unit) = T("History ›", 14, FontWeight.SemiBold, P.ink,
    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(P.soft).clickable(onClick = onClick).heightIn(min = 40.dp).padding(horizontal = 12.dp, vertical = 10.dp))

@Composable fun <X> ListPanel(items: List<X>, row: @Composable (X) -> Unit) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(P.panel).border(1.dp, P.line, RoundedCornerShape(14.dp))) {
        items.forEachIndexed { k, x -> if (k > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(P.line)); row(x) }
    }

@Composable fun ListRow(title: String, sub: String?, right: String? = null, chip: String? = null, monoSub: Boolean = false, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) { T(title, 15, FontWeight.SemiBold); sub?.let { T(it, 13, color = P.muted, mono = monoSub) } }
        chip?.let { Chip(it) }
        right?.let { T(it, 13, color = P.muted) }
    }

/** Whatever is on top of the back stack. */
@Composable fun StackScreen(vm: AppVm, scr: Screen) = key(scr) {
    BackHandler { vm.back() }
    when (scr) {
        is Screen.Sess -> SessionScreen(vm, scr)
        is Screen.Ex -> ExerciseScreen(vm, scr.id)
    }
}

/* ---------- Sessions ---------- */

@Composable
fun SessionsScreen(vm: AppVm) {
    vm.tick
    val all = vm.store.ordered(); val r = vm.store.routine
    var showAll by remember { mutableStateOf(false) }
    val dated = all.filter { it.date != null }.asReversed(); val old = all.filter { it.date == null }.asReversed()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column { H("Sessions", 30); T("${all.size} logged", 13, color = P.muted) }
        dated.groupBy { LocalDate.parse(it.date).let { d -> "${d.month.getDisplayName(DateStyle.FULL, Locale.US)} ${d.year}" } }.forEach { (m, l) ->
            Sec(m); ListPanel(l) { SessionRow(vm, r, it) }
        }
        if (old.isNotEmpty()) {
            Sec("Old log, before the app (no dates)")
            ListPanel(if (showAll) old else old.take(5)) { SessionRow(vm, r, it) }
            if (old.size > 5) Btn(if (showAll) "Show fewer" else "Show all ${old.size}", Modifier.fillMaxWidth(), small = true) { showAll = !showAll }
        }
    }
}

@Composable
fun SessionRow(vm: AppVm, r: Routine, s: Session) {
    val ups = s.entries.count { it.call == "up" }
    ListRow(r.dayName(s), "${dateLabel(s)} · ${s.entries.size} exercises · ${s.entries.sumOf { it.sets.size }} sets", chip = if (ups > 0) "$ups Up" else null) { vm.open(Screen.Sess(s.id)) }
}

/** A logged Session as the workout board, read-only: Superset strip, A/B switch, and the Exercise card with its sets. */
@Composable
fun SessionScreen(vm: AppVm, scr: Screen.Sess) {
    val s = vm.store.sessions.firstOrNull { it.id == scr.id } ?: return
    val r = vm.store.routine; val day = r.dayOf(s)
    val groups = s.entries.filter { it.sets.isNotEmpty() }.groupBy { it.superset }
    val keys = (s.supersetOrder + groups.keys.sorted()).distinct().filter { it in groups }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TopBar(vm, r.dayName(s), dateLabel(s) + if (s.date == null) " · undated" else "")
        if (keys.isEmpty()) { T("No sets were logged in this Session.", color = P.muted); return@Column }
        var ss by remember { mutableIntStateOf(scr.ss?.takeIf { it in groups } ?: keys.first()) }
        val g = groups.getValue(ss)
        var p by remember(ss) { mutableStateOf(scr.p?.takeIf { ss == scr.ss && g.any { e -> e.part[0] == it } } ?: g.first().part[0]) }
        val e = g.firstOrNull { it.part[0] == p } ?: g.first()
        val x = r.exercises[e.exercise]
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            keys.forEach { k ->
                val cur = k == ss
                Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (cur) P.soft else P.sunk)
                    .border(if (cur) 2.dp else 1.dp, if (cur) P.ink else P.line, RoundedCornerShape(10.dp)).clickable { ss = k }.heightIn(min = 52.dp).padding(6.dp),
                    contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        T("$k ✓", 13, FontWeight.Bold, P.done)
                        T(r.exName(groups.getValue(k).first().exercise).substringBefore(","), 12, FontWeight.SemiBold, align = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
                    }
                }
            }
        }
        if (g.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            g.sortedBy { it.part }.forEach { y -> Btn(r.exName(y.exercise), Modifier.weight(1f), pressed = y === e, small = true) { p = y.part[0] } }
        }
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                T(r.exName(e.exercise), 22, FontWeight.Bold, modifier = Modifier.weight(1f))
                if (x != null) HistoryBtn { vm.open(Screen.Ex(e.exercise)) }
            }
            e.insteadOf?.let { T("Done instead of ${r.exName(it)}", 13, color = P.muted) }
            day?.supersets?.getOrNull(e.superset - 1)?.side(e.part[0])?.let { pl ->
                T("${pl.sets} × ${pl.lo}–${pl.hi}${if (x?.perSide == true) " each side" else ""}${if (x != null && weighted(x.load)) " · " + unitOf(x.load) else ""}", 13, color = P.muted)
            }
            val wt = x == null || weighted(x.load)
            e.sets.forEachIndexed { k, y ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(P.sunk).padding(horizontal = 10.dp, vertical = 10.dp)) {
                    T("Set ${k + 1}", 14, color = P.done, modifier = Modifier.weight(1f))
                    T((if (wt) fmtW(y.weight) + " × " else "") + y.reps + " ✓", 14, FontWeight.SemiBold, P.done, mono = true)
                }
            }
            if (e.call == "up") Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Up"); T(e.nextWeight?.let { "Next time ${fmtW(it)} ${x?.let { unitOf(it.load) } ?: ""}" } ?: "Next time heavier", 14)
            }
            if (e.note.isNotBlank()) T(e.note, 13, color = P.muted)
            if (x != null) {
                val notes = vm.notesFor(x.id); val cues = vm.tipFor(x.id).cues
                if (notes.isNotEmpty() || cues.isNotEmpty()) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(P.sunk).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (notes.isNotEmpty()) { T("YOUR NOTES", 12, FontWeight.Bold, P.muted); Bullets(notes) }
                    if (cues.isNotEmpty()) { T("CUES", 12, FontWeight.Bold, P.muted); Bullets(cues.take(3)) }
                }
            }
        }
        if (s.note.isNotBlank()) T(s.note, 13, color = P.muted)
    }
}

/* ---------- Exercise catalog ---------- */

@Composable
fun ExercisesScreen(vm: AppVm) {
    vm.tick
    val r = vm.store.routine
    var q by remember { mutableStateOf("") }
    val byEx = remember(vm.tick) { vm.store.ordered().flatMap { s -> s.entries.filter { it.sets.isNotEmpty() }.map { Hist(s, it) } }.groupBy { it.e.exercise } }
    val list = r.exercises.values.filter { q.isBlank() || it.name.contains(q.trim(), ignoreCase = true) }.sortedBy { it.name.lowercase() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column { H("Exercises", 30); T("${r.exercises.size} in the catalog", 13, color = P.muted) }
        Field(q, { q = it }, hint = "Search exercises")
        if (list.isEmpty()) T("No exercise matches \"${q.trim()}\".", color = P.muted)
        else ListPanel(list) { x ->
            val h = byEx[x.id].orEmpty(); val last = h.lastOrNull(); val plan = r.uses(x.id).firstOrNull()?.side
            val sets = plan?.sets ?: last?.e?.sets?.size
            val wt = if (weighted(x.load) && last != null) "${fmtW(last.top)} lb" else ""
            val range = plan?.let { if (it.lo == it.hi) "${it.lo}" else "${it.lo}–${it.hi}" } ?: ""
            val line = listOfNotNull(sets?.let { "$it sets" }, when { wt.isNotEmpty() && range.isNotEmpty() -> "$wt × $range"; wt.isNotEmpty() -> wt; range.isNotEmpty() -> "$range reps"; else -> null }).joinToString(" · ")
            ListRow(x.name, line.ifEmpty { null }, if (h.isEmpty()) "No sessions" else "${h.size} session${if (h.size > 1) "s" else ""}", monoSub = true) { vm.open(Screen.Ex(x.id)) }
        }
    }
}

/* ---------- One Exercise over time ---------- */

class Series(val ys: List<Double?>, val color: Color, val label: String?, val ups: Boolean, val off: Float = 0f)

@Composable
fun ExerciseScreen(vm: AppVm, id: String) {
    vm.tick
    val r = vm.store.routine; val x = r.exercises[id] ?: return
    val h = remember(vm.tick, id) { vm.store.history(id) }
    val w = weighted(x.load)
    var sel by remember(h.size) { mutableIntStateOf(h.size - 1) }
    var how by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TopBar(vm, x.name, r.useText(id), upper = false)
        if (h.isEmpty()) Panel { T("No sessions of this exercise yet.", color = P.muted) }
        else Panel {
            // Weighted lifts lead with top weight; bodyweight and band lifts with their best set's reps.
            val f: (Hist) -> Double = if (w) { y -> y.top } else { y -> y.e.sets.maxOf { it.reps }.toDouble() }
            val last = h.last(); val best = h.maxBy(f); val ch = f(last) - f(h.first())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Fig("Latest", fmtW(f(last)), dateLabel(last.s, true), Modifier.weight(1f))
                Fig("Best", fmtW(f(best)), dateLabel(best.s, true), Modifier.weight(1f))
                Fig("Since first", (if (ch > 0) "+" else "") + fmtW(ch), "over ${h.size} sessions", Modifier.weight(1f))
            }
            if (w) {
                Row(verticalAlignment = Alignment.Bottom) { T("Weight", 15, FontWeight.SemiBold); T("  ${unitOf(x.load)}, heaviest set each session", 13, color = P.muted) }
                LineChart(h, listOf(Series(h.map { it.top }, P.ink, null, true)), sel, 150.dp) { sel = it }
            }
            Row(verticalAlignment = Alignment.Bottom) { T("Reps per set", 15, FontWeight.SemiBold); if (w) T("  at that weight", 13, color = P.muted) }
            val n = minOf(4, h.maxOf { it.e.sets.size })
            val colors = listOf(P.ink, P.accent, P.accent.copy(alpha = 0.45f), P.muted)
            LineChart(h, (0 until n).map { j -> Series(h.map { it.e.sets.getOrNull(j)?.reps?.toDouble() }, colors[j], "Set ${j + 1}", !w && j == 0, (j - (n - 1) / 2f) * 3f) }, sel, 200.dp) { sel = it }
            val p = h[sel.coerceIn(0, h.size - 1)]
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                T(dateLabel(p.s), 15, FontWeight.Bold)
                if (p.e.call == "up") Chip("Up" + (p.e.nextWeight?.let { " → ${fmtW(it)}" } ?: ""))
            }
            T(p.e.sets.mapIndexed { j, y -> "Set ${j + 1}: " + (if (w) fmtW(y.weight) + " × " else "") + y.reps }.joinToString(" · "), 14, mono = true)
        }
        if (h.isNotEmpty()) {
            Sec("Sessions · newest first")
            ListPanel(h.asReversed()) { y -> ListRow(dateLabel(y.s), setsText(x.load, y.e.sets), chip = if (y.e.call == "up") "Up" else null, monoSub = true) { vm.open(Screen.Sess(y.s.id, y.e.superset, y.e.part[0])) } }
        }
        Panel {
            Row(Modifier.fillMaxWidth().clickable { how = !how }.heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                T("How to do it", 15, FontWeight.SemiBold, modifier = Modifier.weight(1f)); T(if (how) "▴" else "▾", 15, color = P.muted)
            }
            if (how) {
                val notes = vm.notesFor(id); val setup = vm.setupFor(id); val cues = vm.tipFor(id).cues
                if (notes.isNotEmpty()) { T("YOUR NOTES", 12, FontWeight.Bold, P.muted); Bullets(notes) }
                if (setup.isNotEmpty()) { T("SETUP", 12, FontWeight.Bold, P.muted); Bullets(setup, numbered = true) }
                if (cues.isNotEmpty()) { T("CUES", 12, FontWeight.Bold, P.muted); Bullets(cues) }
                x.settings["gym"]?.let { T("GYM SETTINGS", 12, FontWeight.Bold, P.muted); T(it, 14) }
                if (x.alternatives.isNotEmpty()) {
                    T("ALTERNATIVES", 12, FontWeight.Bold, P.muted)
                    x.alternatives.forEach { a -> Btn(r.exName(a) + " ›", Modifier.fillMaxWidth(), small = true) { vm.open(Screen.Ex(a)) } }
                }
            }
        }
    }
}

@Composable fun Fig(label: String, value: String, sub: String, modifier: Modifier) =
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(P.sunk).padding(10.dp)) {
        T(label, 13, color = P.muted); T(value, 20, FontWeight.Bold, mono = true, maxLines = 1); T(sub, 13, color = P.muted, maxLines = 1)
    }

/** A line chart across an Exercise's Sessions; tap or drag picks a Session. Open circles mark an Up. */
@Composable
fun LineChart(h: List<Hist>, series: List<Series>, sel: Int, height: Dp, onSel: (Int) -> Unit) {
    val tm = rememberTextMeasurer(); val pal = P; val n = h.size
    val pick by rememberUpdatedState(onSel)
    val all = series.flatMap { it.ys.filterNotNull() }
    var lo = all.min(); var hi = all.max(); if (lo == hi) { lo -= 2; hi += 2 }
    val pad = (hi - lo) * 0.15; lo = maxOf(0.0, lo - pad); hi += pad
    val lab = TextStyle(color = pal.muted, fontSize = 12.sp, fontFamily = Mono)
    val leftDp = 40.dp; val rightDp = if (series.size > 1) 50.dp else 12.dp
    fun index(x: Float, width: Int, l: Float, rr: Float): Int {
        val iw = width - l - rr
        return if (n == 1) 0 else (((x - l) / iw) * (n - 1)).roundToInt().coerceIn(0, n - 1)
    }
    Canvas(Modifier.fillMaxWidth().height(height)
        .pointerInput(n) { detectTapGestures { o -> pick(index(o.x, size.width, leftDp.toPx(), rightDp.toPx())) } }
        .pointerInput(n) { detectHorizontalDragGestures { c, _ -> pick(index(c.position.x, size.width, leftDp.toPx(), rightDp.toPx())) } }) {
        val l = leftDp.toPx(); val rr = rightDp.toPx(); val t = 10.dp.toPx(); val b = 8.dp.toPx()
        val iw = size.width - l - rr; val ih = size.height - t - b
        fun xAt(i: Int) = l + if (n == 1) iw / 2 else i * iw / (n - 1)
        fun yAt(v: Double) = (t + ih - ((v - lo) / (hi - lo)) * ih).toFloat()
        listOf(lo, (lo + hi) / 2, hi).map { it.roundToInt() }.distinct().forEach { tk ->
            val y = yAt(tk.toDouble())
            drawLine(pal.line, Offset(l, y), Offset(size.width - rr, y), 1.dp.toPx())
            val tl = tm.measure(tk.toString(), lab)
            drawText(tl, topLeft = Offset(l - 6.dp.toPx() - tl.size.width, y - tl.size.height / 2f))
        }
        val ends = mutableListOf<Triple<Float, String, Color>>()
        val k = sel.coerceIn(0, n - 1)
        series.asReversed().forEach { s ->
            val o = s.off * density
            val path = Path(); var pen = false
            s.ys.forEachIndexed { i, v -> if (v == null) pen = false else { val px = xAt(i); val py = yAt(v) + o; if (pen) path.lineTo(px, py) else path.moveTo(px, py); pen = true } }
            drawPath(path, s.color, style = Stroke(width = (if (series.size > 1) 2f else 2.5f).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            if (s.ups) h.forEachIndexed { i, y -> val v = s.ys[i]; if (y.e.call == "up" && v != null) {
                drawCircle(pal.panel, 3.5.dp.toPx(), Offset(xAt(i), yAt(v) + o)); drawCircle(s.color, 3.5.dp.toPx(), Offset(xAt(i), yAt(v) + o), style = Stroke(2.dp.toPx())) } }
            val li = s.ys.indexOfLast { it != null }
            if (s.label != null && li >= 0) ends += Triple(yAt(s.ys[li]!!) + o, s.label, s.color)
        }
        var prev = -1000f
        ends.sortedBy { it.first }.forEach { (y0, text, c) ->
            val y = maxOf(y0, prev + 14.dp.toPx()); prev = y
            val tl = tm.measure(text, lab.copy(color = c))
            drawText(tl, topLeft = Offset(size.width - rr + 6.dp.toPx(), y - tl.size.height / 2f))
        }
        drawLine(pal.muted, Offset(xAt(k), t), Offset(xAt(k), t + ih), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        series.forEach { s -> s.ys[k]?.let { v -> val c = Offset(xAt(k), yAt(v) + s.off * density)
            drawCircle(pal.panel, 6.5.dp.toPx(), c); drawCircle(s.color, 5.dp.toPx(), c) } }
    }
}
