package gym.app

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay

/* Periwinkle #8F99FB for fills, with deeper periwinkles for text (map Notes). */
class Pal(val bg: Color, val panel: Color, val sunk: Color, val fg: Color, val muted: Color, val line: Color,
          val accent: Color, val onAccent: Color, val ink: Color, val soft: Color, val done: Color)
val LightPal = Pal(Color(0xFFF3F4FB), Color.White, Color(0xFFE8EAF6), Color(0xFF161A2E), Color(0xFF5D6380), Color(0xFFD6D9EE),
    Color(0xFF8F99FB), Color(0xFF12163A), Color(0xFF4652C9), Color(0xFFE4E7FE), Color(0xFF1F7A45))
val DarkPal = Pal(Color(0xFF10121C), Color(0xFF181B29), Color(0xFF232739), Color(0xFFE6E8F5), Color(0xFF9AA0BD), Color(0xFF30344A),
    Color(0xFF8F99FB), Color(0xFF12163A), Color(0xFFAAB2FF), Color(0xFF262B4D), Color(0xFF5FCF8A))
val LocalPal = staticCompositionLocalOf { LightPal }
val P @Composable get() = LocalPal.current
val Mono = FontFamily.Monospace

fun fmt(ms: Long): String { val s = ((ms + 999) / 1000).coerceAtLeast(0); return "${s / 60}:${(s % 60).toString().padStart(2, '0')}" }

@Composable fun T(text: String, size: Int = 15, weight: FontWeight = FontWeight.Normal, color: Color = P.fg, mono: Boolean = false, modifier: Modifier = Modifier, align: TextAlign? = null, maxLines: Int = Int.MAX_VALUE) =
    Text(text, modifier = modifier, fontSize = size.sp, fontWeight = weight, color = color, fontFamily = if (mono) Mono else null, textAlign = align,
        maxLines = maxLines, overflow = if (maxLines == Int.MAX_VALUE) androidx.compose.ui.text.style.TextOverflow.Clip else androidx.compose.ui.text.style.TextOverflow.Ellipsis)

@Composable fun H(text: String, size: Int = 24) = T(text.uppercase(), size, FontWeight.Bold)

@Composable fun Btn(label: String, modifier: Modifier = Modifier, primary: Boolean = false, pressed: Boolean = false, small: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val on = primary || pressed
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(if (on) P.accent else P.sunk).border(1.dp, if (on) P.accent else P.line, RoundedCornerShape(10.dp))
        .clickable(enabled = enabled, onClick = onClick).heightIn(min = if (small) 40.dp else 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center) {
        T(label, if (small) 14 else 16, FontWeight.SemiBold, if (on) P.onAccent else P.fg, align = TextAlign.Center)
    }
}

@Composable fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(P.panel).border(1.dp, P.line, RoundedCornerShape(14.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content)

@Composable fun Bullets(items: List<String>, numbered: Boolean = false, size: Int = 14) = Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
    items.forEachIndexed { k, x -> Row { T(if (numbered) "${k + 1}. " else "• ", size, color = P.muted); T(x, size) } }
}

@Composable
fun App(vm: AppVm, locked: Boolean = false, unlock: () -> Unit = {}) {
    CompositionLocalProvider(LocalPal provides if (isSystemInDarkTheme()) DarkPal else LightPal) {
        @Suppress("UNUSED_VARIABLE") val t = vm.tick
        Box(Modifier.fillMaxSize().background(P.bg).systemBarsPadding().imePadding()) {
            val w = vm.workout
            val scr = vm.stack.lastOrNull()
            when {
                w != null && w.phase != Phase.DONE && locked -> LockView(vm, w, unlock)
                w == null && vm.settingsOpen -> Settings(vm)
                // Outside a workout: the tabs, with any pushed screen (a Session, an Exercise) above them.
                w == null -> Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f)) {
                        if (scr != null) StackScreen(vm, scr)
                        else when (vm.tab) { Tab.HOME -> Home(vm); Tab.SESSIONS -> SessionsScreen(vm); Tab.EXERCISES -> ExercisesScreen(vm) }
                    }
                    Tabs(vm)
                }
                // Mid-workout, History opens an Exercise over the board; Back returns to it.
                scr != null -> StackScreen(vm, scr)
                w.phase == Phase.DONE -> Done(vm, w)
                else -> Board(vm, w)
            }
            vm.update?.let { UpdateDialog(vm, it) }
            vm.message?.let { m -> LaunchedEffect(m) { delay(3500); vm.message = null }
                Box(Modifier.align(Alignment.BottomCenter).padding(16.dp).clip(RoundedCornerShape(99.dp)).background(P.fg).padding(horizontal = 16.dp, vertical = 10.dp)) { T(m, 14, color = P.bg) } }
        }
    }
}

@Composable
fun Home(vm: AppVm) {
    vm.tick // redraw whenever the workout changes: its state is plain Kotlin, not Compose state
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val r = vm.store.routine
    val dated = vm.store.ordered().filter { it.date != null }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { H("Workout", 30); T("Tap a Day to start.", 13, color = P.muted) }
            Btn("Settings", small = true) { vm.settingsOpen = true }
        }
        vm.draft?.let { d ->
            Panel {
                H("Unfinished workout", 20)
                T("${r.dayName(d)} on ${d.date}: ${d.entries.sumOf { it.sets.size }} sets. The app closed before you ended it.", 13, color = P.muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    var sure by remember { mutableStateOf(false) }
                    Btn(if (sure) "Tap again to discard" else "Discard", Modifier.weight(1f)) { if (sure) vm.keepDraft(false) else sure = true }
                    Btn("Save", Modifier.weight(1f), primary = true) { vm.keepDraft(true) }
                }
            }
        }
        // One card per routine, a full-width row per Day. Up next: the Day after the last one done, for a weekly rotation.
        r.workouts.forEach { wk ->
            val mine = dated.filter { it.workout == wk.id }; val last = mine.lastOrNull()
            val next = if (wk.weeklyTarget == null) -1 else if (last == null) 0 else (wk.days.indexOfFirst { it.id == last.day } + 1) % wk.days.size
            Panel {
                T(wk.name, 18, FontWeight.Bold)
                wk.days.forEachIndexed { i, d ->
                    val up = i == next; val lastD = mine.lastOrNull { it.day == d.id }; val doneWk = mine.any { it.day == d.id && it.thisWeek() }
                    val fg = if (up) P.onAccent else P.fg
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (up) P.accent else P.sunk)
                        .border(1.dp, if (up) P.accent else P.line, RoundedCornerShape(12.dp)).clickable { vm.start(wk.id, d.id) }
                        .heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row { T(d.name, 17, FontWeight.Bold, fg); if (doneWk) T("  ✓", 17, FontWeight.Bold, if (up) fg else P.done) }
                            T((if (up) "Up next · " else "") + (lastD?.let { "Last " + dateLabel(it, true) } ?: "Not done in the app yet"), 13, color = if (up) fg else P.muted)
                        }
                        T("Start ›", 15, FontWeight.Bold, if (up) fg else P.ink)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Share my logs", Modifier.weight(1f), small = true) { vm.shareIntent()?.let { ctx.startActivity(it) } ?: run { vm.message = "Couldn't make the export."; vm.changed() } }
            Btn("Check for routine update", Modifier.weight(1f), small = true) { vm.checkPushedUpdate() }
        }
    }
}

@Composable
fun Done(vm: AppVm, w: WorkoutState) = Column(Modifier.fillMaxSize().padding(14.dp)) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
        Panel {
            H(if (!w.saved) "Workout discarded" else if (w.endedEarly) "Workout ended" else "Day done", 30)
            T(if (w.saved) "${w.setCount()} sets saved." else "Nothing from this workout was saved.", color = P.muted)
        }
    }
    Panel { Btn("Back to Days", Modifier.fillMaxWidth().heightIn(min = 64.dp), primary = true) { vm.home() } }
}

@Composable
fun RestBar(w: WorkoutState, vm: AppVm) {
    val end by RestClock.endAt.collectAsState()
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(end) { while (true) { now = SystemClock.elapsedRealtime(); delay(200) } }
    LaunchedEffect(w.confirmSkip) { if (w.confirmSkip) { delay(4000); w.confirmSkip = false; vm.changed() } }
    // Skip sits on the timer's line as a small link; a second tap confirms.
    @Composable fun SkipLink() = T(if (w.confirmSkip) "Tap again" else "Skip ⏭", 13, FontWeight.SemiBold, if (w.confirmSkip) P.ink else P.muted,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { if (w.confirmSkip) vm.skip() else { w.confirmSkip = true; vm.changed() } }.padding(horizontal = 8.dp, vertical = 10.dp))
    Panel {
        val e = end
        if (e == null) Row(verticalAlignment = Alignment.CenterVertically) {
            T("2:00", 28, FontWeight.Bold, mono = true); Spacer(Modifier.weight(1f)); SkipLink()
        }
        else {
            val left = e - now
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(if (left > 0) fmt(left) else "0:00", 28, FontWeight.Bold, if (left <= RestClock.cue1LeftMs) P.ink else P.fg, mono = true)
                Spacer(Modifier.weight(1f))
                if (left > 0) T("+30s", 13, FontWeight.SemiBold, P.muted, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { vm.addThirty() }.padding(horizontal = 8.dp, vertical = 10.dp))
                SkipLink()
            }
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)).background(P.sunk)) {
                Box(Modifier.fillMaxWidth((left.toFloat() / maxOf(RestClock.restMs, left)).coerceIn(0f, 1f)).fillMaxHeight().background(P.accent))
            }
        }
    }
}

/** Over the lock screen: the rest countdown, as big as the screen allows, and what's next. Logging waits for unlock. */
@Composable
fun LockView(vm: AppVm, w: WorkoutState, unlock: () -> Unit) {
    vm.tick
    val end by RestClock.endAt.collectAsState()
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(end) { while (true) { now = SystemClock.elapsedRealtime(); delay(200) } }
    val i = w.cur(); val st = w.nextStep(i)
    val e = end; val left = if (e == null) 0L else e - now
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
            T("SUPERSET ${i + 1}", 16, FontWeight.Bold, P.muted)
            if (e != null) {
                T(if (left > 0) fmt(left) else "0:00", 128, FontWeight.Bold, if (left <= RestClock.cue1LeftMs) P.ink else P.fg, mono = true)
                Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(99.dp)).background(P.sunk)) {
                    Box(Modifier.fillMaxWidth((left.toFloat() / maxOf(RestClock.restMs, left)).coerceIn(0f, 1f)).fillMaxHeight().background(P.accent))
                }
            } else T("No rest running", 22, color = P.muted)
            st?.let { (p, k) -> T("Next: ${w.ex(i, p).name} · set ${k + 1}", 22, FontWeight.SemiBold, align = TextAlign.Center) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (e != null && left > 0) Btn("+30s", Modifier.weight(1f).heightIn(min = 64.dp)) { vm.addThirty() }
            Btn("Unlock to log", Modifier.weight(1f).heightIn(min = 64.dp), primary = true) { unlock() }
        }
    }
}

@Composable
fun Board(vm: AppVm, w: WorkoutState) {
    vm.tick // redraw whenever the workout changes: its state is plain Kotlin, not Compose state
    BackHandler { /* Back does nothing mid-workout: End workout is the way out. */ }
    var sheet by remember { mutableStateOf<String?>(null) }
    val i = w.cur(); val st = w.nextStep(i); val (f, s) = w.parts(i)
    val view = w.view?.takeIf { st != null } ?: st?.first ?: f

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Undo, top left: takes back the Superset's last logged set. Dimmed when there's nothing to undo.
            val can = w.canUndo()
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(P.sunk).border(1.dp, P.line, RoundedCornerShape(10.dp))
                .clickable(enabled = can) { vm.undo() }
                .semantics { contentDescription = "Undo last set" }, contentAlignment = Alignment.Center) {
                BackArrow(if (can) P.fg else P.line)
            }
            Column(Modifier.weight(1f)) { H(w.day.name, 26) }
            Btn("End workout", small = true) { w.confirmEnd = true; vm.changed() }
        }
        // The Superset strip: the Day overview. Tap one to look at it; the current one takes you back.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            w.order.forEach { j ->
                val cur = j == i; val fin = w.ssDone(j); val looking = w.peek == j
                Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (looking) P.soft else P.sunk)
                    .border(if (cur || looking) 2.dp else 1.dp, if (looking) P.accent else if (cur) P.ink else P.line, RoundedCornerShape(10.dp))
                    .clickable { w.peek = if (cur) null else j; vm.changed() }.padding(6.dp), contentAlignment = Alignment.Center) {
                    T("${j + 1}\n${vm.store.routine.exercises[w.day.supersets[j].a.exercise]?.name?.split(" ")?.last()}", 12, FontWeight.SemiBold, if (fin) P.done else if (cur) P.ink else P.fg, align = TextAlign.Center)
                }
            }
        }
        val peek = w.peek
        if (peek != null) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) { PeekPanel(vm, w, peek) }
            Panel {
                if (w.ssDone(peek)) Btn("Back to Superset ${i + 1}", Modifier.fillMaxWidth().heightIn(min = 64.dp), primary = true) { w.peek = null; vm.changed() }
                else Btn("Do next", Modifier.fillMaxWidth().heightIn(min = 64.dp), primary = true) { w.chooseNext(peek); w.peek = null; vm.changed() }
            }
            Spacer(Modifier.height(6.dp))
        } else {
        if (w.phase == Phase.FINISHED) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Panel { H("All Supersets done", 26); T("${w.setCount()} sets logged. End the workout to save it.", color = P.muted) }
            }
        } else if (w.phase == Phase.CALLS) {
            // The Superset is done: its calls replace the timer and sets. No rest timer runs now.
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) { CallsPanel(vm, w, i) }
        } else {
            // No page scroll: the timer and the Exercise card stay put; only long notes or setup steps scroll inside the card.
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RestBar(w, vm)
                ExerciseColumn(vm, w, i, view, Modifier.weight(1f)) { sheet = it }
            }
        }
        if (w.phase == Phase.SET) {
        // The A/B switch. The first Exercise set up becomes the first Exercise of the Superset.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(f, s).forEach { p ->
                val sel = p == view; val e = w.ex(i, p)
                Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (sel) P.accent else P.sunk).border(1.dp, if (sel) P.accent else P.line, RoundedCornerShape(10.dp))
                    .clickable { w.view = p; vm.changed() }.padding(10.dp)) {
                    Row { T("${if (w.touched(i)) (if (p == f) "1st" else "2nd") else p.uppercaseChar().toString()}${if (w.touched(i) && st?.first == p) " •" else ""}", 14, FontWeight.Bold, if (sel) P.onAccent else P.fg); Spacer(Modifier.width(6.dp)); T(e.name, 14, color = if (sel) P.onAccent else P.fg) }
                    T(if (w.isReady(i, p)) "${w.logOf(i, p).size}/${w.ss(i).side(p).sets} sets" else "Set up", 12, color = if (sel) P.onAccent else P.muted)
                }
            }
        }
        if (!w.touched(i)) T("Set up whichever is free first: it goes first.", 12, color = P.muted, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        BottomBar(vm, w, i, view)
        Spacer(Modifier.height(6.dp))
        }
    }
    sheet?.let { Sheet(vm, w, i, it, open = { n -> sheet = n }) { sheet = null } }
    if (w.confirmEnd) EndDialog(vm, w)
}

/** End workout: save it, discard it (a second tap confirms), or keep going. */
@Composable
fun EndDialog(vm: AppVm, w: WorkoutState) = Dialog(onDismissRequest = { w.confirmEnd = false; vm.changed() }) {
    var sure by remember { mutableStateOf(false) }
    val n = w.setCount()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(P.panel).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        H("End workout?", 22)
        if (n == 0) {
            T("No sets logged, so there's nothing to save.", 13, color = P.muted)
            Btn("End workout", Modifier.fillMaxWidth().heightIn(min = 56.dp), primary = true) { w.confirmEnd = false; vm.end(false) }
        } else {
            T("$n sets logged${if (w.phase == Phase.FINISHED || (w.phase == Phase.CALLS && w.isLast())) "" else ", with Supersets still to do"}.", 13, color = P.muted)
            Btn("Save and end", Modifier.fillMaxWidth().heightIn(min = 56.dp), primary = true) { w.confirmEnd = false; vm.end(true) }
            Btn(if (sure) "Tap again to discard" else "Discard workout", Modifier.fillMaxWidth()) { if (sure) { w.confirmEnd = false; vm.end(false) } else sure = true }
        }
        Btn("Keep going", Modifier.fillMaxWidth()) { w.confirmEnd = false; vm.changed() }
    }
}

/** One-line rest countdown shown above the Calls while the rest keeps running. */
@Composable
fun RestLine(w: WorkoutState) {
    val end by RestClock.endAt.collectAsState()
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(end) { while (true) { now = SystemClock.elapsedRealtime(); delay(250) } }
    end?.let { e -> val left = e - now
        T(if (left > 0) "Rest ${fmt(left)} · next Superset at ${fmt(RestClock.cue1LeftMs)}" else "Rest over", 14, FontWeight.SemiBold, P.ink, mono = true) }
}

@Composable
fun CallsPanel(vm: AppVm, w: WorkoutState, i: Int) = Panel {
    vm.tick
    H("Next time?", 22)
    T("Leave Up off to repeat the same next time.", 13, color = P.muted)
    listOf(w.parts(i).first, w.parts(i).second).forEach { p ->
        val id = w.exId(i, p); val e = w.ex(i, p); val side = w.ss(i).side(p); val top = w.hitTop(i, p); val up = w.calls[id] == "up"
        if (w.logOf(i, p).isEmpty()) return@forEach
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            T(e.name, 17, FontWeight.SemiBold)
            T(w.logOf(i, p).joinToString(", ") { (if (weightStep(e.load) > 0) fmtW(it.weight) + "×" else "") + it.reps } + "  (aim ${side.hi})", 13, color = P.muted, mono = true)
            if (top && !up) T("You hit ${side.hi} on every set. Up is suggested.", 13, FontWeight.SemiBold, P.ink)
            Btn(if (top && !up) "Up ★" else "Up", Modifier.fillMaxWidth(), pressed = up) { w.toggleUp(i, p); vm.changed() }
            if (up && weightStep(e.load) > 0) Column {
                T("Start next time at", 12, color = P.muted)
                Stepper(Modifier.fillMaxWidth(), fmtW(w.nextWeight[id] ?: 0.0), unitOf(e.load)) { d -> w.adjustNext(i, p, d); vm.changed() }
            }
        }
    }
}

@Composable
fun ExerciseColumn(vm: AppVm, w: WorkoutState, i: Int, p: Char, modifier: Modifier = Modifier, open: (String) -> Unit) {
    vm.tick // redraw whenever the workout changes: its state is plain Kotlin, not Compose state
    val e = w.ex(i, p); val side = w.ss(i).side(p); val locked = w.logOf(i, p).isNotEmpty()
    Panel(modifier) {
        // Tap the name to do something else instead, this Session.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(e.name + if (locked) "" else " ▾", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = P.fg,
                textDecoration = if (locked) null else TextDecoration.Underline,
                modifier = Modifier.weight(1f).then(if (locked) Modifier else Modifier.clickable { open("instead:$p") }))
            // History: this Exercise over time, opened over the board; Back returns here.
            HistoryBtn { vm.open(Screen.Ex(e.id)) }
        }
        if (!w.isReady(i, p)) {
            val (lw, _) = w.loadFor(i, p)
            val target = "${side.sets} × ${side.lo}–${side.hi}${if (e.perSide) " each side" else ""}"
            Column {
                T(if (weightStep(e.load) > 0) "Load" else unitOf(e.load).replaceFirstChar { it.uppercase() }, 12, color = P.muted)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (weightStep(e.load) > 0) {
                        // Change the load here if the equipment can't do the planned weight.
                        Btn("−", Modifier.width(48.dp), small = true) { w.adjustLoad(i, p, -1); vm.changed() }
                        Column(Modifier.padding(horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) { T(fmtW(lw), 30, FontWeight.Bold, mono = true); T(unitOf(e.load), 11, color = P.muted) }
                        Btn("+", Modifier.width(48.dp), small = true) { w.adjustLoad(i, p, 1); vm.changed() }
                        T("   ·   ", 20, color = P.muted)
                    }
                    T(target, if (weightStep(e.load) > 0) 22 else 30, FontWeight.Bold, mono = true)
                }
            }
            e.settings["gym"]?.let { T("Settings: $it", 14) }
            val steps = vm.setupFor(e.id)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                if (steps.isNotEmpty()) Bullets(steps, numbered = true) else T("No setup steps yet.", 13, color = P.muted)
            }
            Btn("Edit setup", small = true) { open("edit:$p") }
        } else {
            T("${side.sets} × ${side.lo}–${side.hi}${if (e.perSide) " each side" else ""}", 13, color = P.muted)
            val st = w.nextStep(i)
            for (k in 0 until side.sets) {
                val x = w.logOf(i, p).getOrNull(k); val cur = st?.first == p && st.second == k
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (cur) P.soft else P.sunk)
                    .then(if (x != null) Modifier.clickable { open("fix:$p:$k") } else Modifier).padding(horizontal = 10.dp, vertical = 10.dp)) {
                    T("Set ${k + 1}", 14, color = if (x != null) P.done else if (cur) P.ink else P.fg, modifier = Modifier.weight(1f))
                    val txt = when { x != null -> (if (weightStep(e.load) > 0) fmtW(x.weight) + " × " else "") + x.reps + " ✓"
                        cur -> (if (weightStep(e.load) > 0) fmtW(w.pendingW) + " × " else "") + w.pendingR; else -> "—" }
                    T(txt, 14, FontWeight.SemiBold, if (x != null) P.done else if (cur) P.ink else P.fg, mono = true)
                }
            }
            val tip = vm.tipFor(e.id); val notes = vm.notesFor(e.id)
            // Tap the notes for the full how-to (notes, setup, cues, settings); Edit changes the notes.
            Column(Modifier.fillMaxWidth().weight(1f, fill = false).clip(RoundedCornerShape(8.dp)).background(P.sunk).clickable { open("how:$p") }
                .verticalScroll(rememberScrollState()).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T("YOUR NOTES", 12, FontWeight.Bold, P.muted, modifier = Modifier.weight(1f))
                    T("Edit", 13, FontWeight.SemiBold, P.ink, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { open("notes:$p") }.padding(horizontal = 8.dp, vertical = 4.dp))
                }
                if (notes.isNotEmpty()) Bullets(notes) else T("No notes yet. Tap Edit to add one.", 13, color = P.muted)
                if (tip.cues.isNotEmpty()) { T("CUES", 12, FontWeight.Bold, P.muted); Bullets(tip.cues.take(3)) }
            }
        }
    }
}

/** Pinned to the bottom: every step's main button is always in the same spot, with Undo beside it. */
@Composable
fun BottomBar(vm: AppVm, w: WorkoutState, i: Int, view: Char) {
    vm.tick // redraw whenever the workout changes: its state is plain Kotlin, not Compose state
    val st = w.nextStep(i)
    @Composable fun Main(label: String, onClick: () -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Btn(label, Modifier.weight(1f).heightIn(min = 64.dp), primary = true, onClick = onClick)
    }
    Panel {
        when {
            w.phase == Phase.FINISHED -> Main("End workout and save") { vm.end(true) }
            w.phase == Phase.CALLS && w.isLast() -> Main("End workout and save") { vm.end(true) }
            w.phase == Phase.CALLS -> Main("Next Superset →") { vm.nextSuperset() }
            st == null -> {}
            !w.isReady(i, view) && w.logOf(i, view).size < w.ss(i).side(view).sets -> {
                T(if (w.touched(i)) "Load ${w.ex(i, view).name} and set it up." else "Set up whichever Exercise is free: it goes first.", 13, color = P.muted, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Main("Set up ✓  ${w.ex(i, view).name}") { w.markReady(i, view); vm.changed() }
            }
            !w.isReady(i, st.first) -> {
                T("Next is ${w.ex(i, st.first).name}: set it up first.", 13, color = P.muted, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Main("Go to ${w.ex(i, st.first).name}") { w.view = st.first; vm.changed() }
            }
            else -> {
                val e = w.ex(i, st.first)
                T("${if (st.first == w.parts(i).first) "1st" else "2nd"} · ${e.name} · set ${st.second + 1}", 13, color = if (view != st.first) P.ink else P.muted, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (weightStep(e.load) > 0) Stepper(Modifier.weight(1f), fmtW(w.pendingW), unitOf(e.load)) { d -> w.adjust(true, d); vm.changed() }
                    Stepper(Modifier.weight(1f), w.pendingR.toString(), "reps" + if (e.perSide) " each side" else "") { d -> w.adjust(false, d); vm.changed() }
                }
                Main("✓ Log set ${st.second + 1}") { vm.logSet() }
            }
        }
    }
}

@Composable
fun Stepper(modifier: Modifier, value: String, unit: String, onStep: (Int) -> Unit) = Row(modifier, verticalAlignment = Alignment.CenterVertically) {
    Btn("−", Modifier.width(52.dp)) { onStep(-1) }
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { T(value, 28, FontWeight.Bold, mono = true); T(unit, 11, color = P.muted) }
    Btn("+", Modifier.width(52.dp)) { onStep(1) }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, minLines: Int = 1, hint: String = "") = Box(
    modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(P.sunk).border(1.dp, P.line, RoundedCornerShape(10.dp)).padding(10.dp)) {
    if (value.isEmpty()) T(hint, 15, color = P.muted)
    BasicTextField(value, onChange, minLines = minLines, textStyle = TextStyle(color = P.fg, fontSize = 15.sp), cursorBrush = SolidColor(P.ink), modifier = Modifier.fillMaxWidth())
}

@Composable
fun Sheet(vm: AppVm, w: WorkoutState, i: Int, which: String, open: (String) -> Unit, close: () -> Unit) {
    vm.tick // redraw whenever the workout changes: its state is plain Kotlin, not Compose state
    val (kind, pc) = which.split(":"); val p = pc[0]; val e = w.ex(i, p)
    Dialog(onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().heightIn(max = 640.dp).clip(RoundedCornerShape(18.dp)).background(P.panel).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (kind) {
                "instead" -> {
                    val base = w.ss(i).side(p).exercise; val listed = listOf(base) + vm.store.routine.exercises.getValue(base).alternatives
                    var q by remember { mutableStateOf("") }
                    H("Do instead, this Session", 20); T("Each Exercise keeps its own history.", 13, color = P.muted)
                    listed.forEach { id -> Btn(vm.store.routine.exercises.getValue(id).name + if (id == base) " (main)" else "", Modifier.fillMaxWidth(), pressed = w.exId(i, p) == id, small = true) { w.doInstead(p, id); vm.changed(); close() } }
                    if (listed.size == 1) T("No Alternatives set up yet.", 13, color = P.muted)
                    Btn("+ New Exercise", Modifier.fillMaxWidth(), small = true) { open("new:$p") }
                    T("ANY OTHER EXERCISE", 12, FontWeight.Bold, P.muted)
                    Field(q, { q = it }, hint = "Search Exercises")
                    vm.store.routine.exercises.values.filter { it.id !in listed && (q.isBlank() || it.name.contains(q.trim(), ignoreCase = true)) }.sortedBy { it.name }.forEach { x ->
                        Btn(x.name, Modifier.fillMaxWidth(), small = true) { w.doInstead(p, x.id); vm.changed(); close() }
                    }
                }
                "new" -> {
                    val base = w.ss(i).side(p).exercise
                    var name by remember { mutableStateOf("") }
                    var load by remember { mutableStateOf("lbs") }
                    var perSide by remember { mutableStateOf(false) }
                    var asAlt by remember { mutableStateOf(true) }
                    H("New Exercise", 20)
                    Field(name, { name = it }, hint = "e.g. Smith machine squat")
                    T("How the weight is counted", 13, FontWeight.SemiBold)
                    listOf("lbs" to "One weight (machine, cable)", "plates-per-side" to "Plates per side (barbell)", "dumbbells-per-hand" to "Per hand (dumbbells)",
                        "bodyweight" to "Bodyweight", "band" to "Band").forEach { (k, label) ->
                        Btn(label, Modifier.fillMaxWidth(), pressed = load == k, small = true) { load = k } }
                    Btn(if (perSide) "One side at a time ✓" else "One side at a time", Modifier.fillMaxWidth(), pressed = perSide, small = true) { perSide = !perSide }
                    Btn(if (asAlt) "Save as an Alternative to ${vm.store.routine.exercises.getValue(base).name} ✓" else "Save as an Alternative to ${vm.store.routine.exercises.getValue(base).name}",
                        Modifier.fillMaxWidth(), pressed = asAlt, small = true) { asAlt = !asAlt }
                    Btn("Add and do it now", Modifier.fillMaxWidth(), primary = true, enabled = name.isNotBlank()) {
                        vm.newExercise(name, load, perSide, if (asAlt) base else null)?.let { id -> w.doInstead(p, id); vm.changed() }; close()
                    }
                }
                "fix" -> {
                    val k = which.split(":")[2].toInt(); val x = w.logOf(i, p).getOrNull(k)
                    if (x != null) {
                        var fw by remember { mutableStateOf(x.weight) }; var fr by remember { mutableStateOf(x.reps) }
                        H("Fix set ${k + 1}: ${e.name}", 20)
                        if (weightStep(e.load) > 0) Stepper(Modifier.fillMaxWidth(), fmtW(fw), unitOf(e.load)) { d -> fw = (fw + d * weightStep(e.load)).coerceAtLeast(0.0) }
                        Stepper(Modifier.fillMaxWidth(), fr.toString(), "reps") { d -> fr = (fr + d).coerceAtLeast(0) }
                        Btn("Save set ${k + 1}", Modifier.fillMaxWidth(), primary = true) { w.editSet(i, p, k, fw, fr); vm.changed(); close() }
                        T("To remove the last set instead, use the back arrow at the top.", 12, color = P.muted)
                    }
                }
                "setup" -> {
                    H("Setup: ${e.name}", 20)
                    if (weightStep(e.load) > 0) T("Load: ${fmtW(w.loadFor(i, p).first)} ${unitOf(e.load)}", 15, FontWeight.SemiBold)
                    e.settings["gym"]?.let { T("Settings: $it", 14) }
                    vm.setupFor(e.id).let { if (it.isEmpty()) T("No setup steps yet.", 13, color = P.muted) else Bullets(it, numbered = true) }
                    Btn("Edit setup", small = true) { open("edit:$p") }
                }
                "edit" -> {
                    var steps by remember { mutableStateOf(vm.setupFor(e.id).joinToString("\n")) }
                    var gym by remember { mutableStateOf(e.settings["gym"] ?: "") }
                    H("Edit setup: ${e.name}", 20); T("Saved to this Exercise, so it shows every time it comes up.", 13, color = P.muted)
                    T("Setup steps, one per line", 13, FontWeight.SemiBold); Field(steps, { steps = it }, minLines = 5)
                    T("Gym settings", 13, FontWeight.SemiBold); Field(gym, { gym = it }, hint = "e.g. Seat at 7")
                    Btn("Save setup", Modifier.fillMaxWidth(), primary = true) { vm.saveSetup(e.id, steps.lines(), gym); close() }
                }
                "note" -> {
                    var text by remember { mutableStateOf("") }
                    H("Note for ${e.name}", 20); T("Saved to this Exercise, so it shows under Your notes every time it comes up.", 13, color = P.muted)
                    Field(text, { text = it }, minLines = 3, hint = "e.g. Seat one notch lower felt better")
                    Btn("Save note", Modifier.fillMaxWidth(), primary = true) { vm.addNote(e.id, text); close() }
                }
                "notes" -> {
                    var text by remember { mutableStateOf(vm.notesFor(e.id).joinToString("\n")) }
                    H("Notes: ${e.name}", 20); T("One note per line. They show every time this Exercise comes up.", 13, color = P.muted)
                    Field(text, { text = it }, minLines = 6, hint = "e.g. Seat one notch lower felt better")
                    Btn("Save notes", Modifier.fillMaxWidth(), primary = true) { vm.saveNotes(e.id, text.lines()); close() }
                }
                "how" -> {
                    val tip = vm.tipFor(e.id); H(e.name, 20)
                    val notes = vm.notesFor(e.id)
                    if (notes.isNotEmpty()) { T("YOUR NOTES", 12, FontWeight.Bold, P.muted); Bullets(notes) }
                    vm.setupFor(e.id).takeIf { it.isNotEmpty() }?.let { T("SETUP", 12, FontWeight.Bold, P.muted); Bullets(it, numbered = true) }
                    if (tip.cues.isNotEmpty()) { T("CUES", 12, FontWeight.Bold, P.muted); Bullets(tip.cues) }
                    if (e.settings.isNotEmpty()) { T("SETTINGS", 12, FontWeight.Bold, P.muted); Bullets(e.settings.map { (k, v) -> (if (k == "gym") "Gym: " else "Office: ") + v }) }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Btn("Edit notes", small = true) { open("notes:$p") }; Btn("Edit setup", small = true) { open("edit:$p") }
                    }
                }
            }
            Btn("Close", Modifier.fillMaxWidth(), small = true) { close() }
        }
    }
}

@Composable
fun UpdateDialog(vm: AppVm, u: RoutineUpdate) = Dialog(onDismissRequest = { vm.declineUpdate() }) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(P.panel).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        H("Routine update", 22); T("Routine ${u.routine.routineVersion}. Your notes and setup edits are kept.", 13, color = P.muted)
        if (u.changed.isNotEmpty()) { T("CHANGED", 12, FontWeight.Bold, P.muted); Bullets(u.changed) }
        if (u.added.isNotEmpty()) { T("NEW EXERCISES", 12, FontWeight.Bold, P.muted); Bullets(u.added) }
        if (u.removed.isNotEmpty()) { T("NO LONGER IN THE ROUTINE", 12, FontWeight.Bold, P.muted); Bullets(u.removed) }
        if (u.changed.isEmpty() && u.added.isEmpty() && u.removed.isEmpty()) T("No changes to Days or Exercises.", 14)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Not now", Modifier.weight(1f)) { vm.declineUpdate() }
            Btn("Accept", Modifier.weight(1f), primary = true) { vm.acceptUpdate() }
        }
    }
}


/** Pick the rest-timer cue. Tapping one plays its 1:30 cue (rings twice); the 0:00 cue rings three times. */
@Composable
fun CueSoundPanel(vm: AppVm) = Panel {
    H("Cue sound", 20)
    T("Tap one to hear it. The 1:30 cue rings twice, the 0:00 cue three times, and both also buzz.", 13, color = P.muted)
    Cues.options.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { (key, name) -> Btn(name, Modifier.weight(1f), pressed = vm.cueSound == key, small = true) { vm.pickCue(key) } }
        }
    }
    Btn("Play the 0:00 cue", small = true) { vm.previewCue(vm.cueSound, false) }
}

@Composable
fun Settings(vm: AppVm) {
    BackHandler { vm.settingsOpen = false }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            H("Settings", 30)
            CueSoundPanel(vm)
        }
        Btn("Done", Modifier.fillMaxWidth().heightIn(min = 64.dp), primary = true) { vm.settingsOpen = false }
    }
}

/** Looking at another Superset from the strip: what was done (and next time's plan), or what's coming. */
@Composable
fun PeekPanel(vm: AppVm, w: WorkoutState, j: Int) = Panel {
    vm.tick
    val done = w.ssDone(j)
    H("Superset ${j + 1}", 22)
    T(when { w.wasSkipped(j) -> "Skipped"; done -> "Done"; w.started(j) -> "In progress"; else -> "Still to come" }, 13, color = P.muted)
    listOf('a', 'b').forEach { p ->
        val e = w.ex(j, p); val side = w.ss(j).side(p); val id = e.id; val l = w.logOf(j, p)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(P.sunk).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            T(e.name, 17, FontWeight.SemiBold)
            T("${side.sets} × ${side.lo}–${side.hi}${if (e.perSide) " each side" else ""}", 13, color = P.muted, mono = true)
            if (l.isNotEmpty()) {
                l.forEachIndexed { k, x -> T("Set ${k + 1}   " + (if (weightStep(e.load) > 0) fmtW(x.weight) + " × " else "") + x.reps, 15, mono = true) }
                if (w.calls[id] == "up") T("Next time: Up" + (w.nextWeight[id]?.let { " → ${fmtW(it)} ${unitOf(e.load)}" } ?: ""), 14, FontWeight.SemiBold, P.ink)
                else if (done) T("Next time: repeat", 14, color = P.muted)
            } else {
                val (lw, _) = w.loadFor(j, p)
                if (weightStep(e.load) > 0) T("Load ${fmtW(lw)} ${unitOf(e.load)}", 15, mono = true)
                vm.store.lastEntry(id)?.let { last -> T("Last time: " + last.sets.joinToString(", ") { (if (weightStep(e.load) > 0) fmtW(it.weight) + "×" else "") + it.reps }, 13, color = P.muted, mono = true) }
            }
        }
    }
}
