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

@Composable fun T(text: String, size: Int = 15, weight: FontWeight = FontWeight.Normal, color: Color = P.fg, mono: Boolean = false, modifier: Modifier = Modifier, align: TextAlign? = null) =
    Text(text, modifier = modifier, fontSize = size.sp, fontWeight = weight, color = color, fontFamily = if (mono) Mono else null, textAlign = align)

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
fun App(vm: AppVm) {
    CompositionLocalProvider(LocalPal provides if (isSystemInDarkTheme()) DarkPal else LightPal) {
        @Suppress("UNUSED_VARIABLE") val t = vm.tick
        Box(Modifier.fillMaxSize().background(P.bg).systemBarsPadding().imePadding()) {
            val w = vm.workout
            when {
                w == null -> Home(vm)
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
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val main = vm.store.routine.workout("main")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        H("Workout mode", 30)
        T("This week: ${vm.store.sessionsThisWeek()} of ${main.weeklyTarget ?: 3} Sessions", color = P.muted)
        main.days.forEach { d ->
            Panel(Modifier.clickable { vm.start(d.id) }) {
                H(d.name, 22)
                T(d.supersets.joinToString(" · ") { s -> "${vm.store.routine.exercises[s.a.exercise]?.name} / ${vm.store.routine.exercises[s.b.exercise]?.name}" }, 13, color = P.muted)
            }
        }
        PracticePanel(vm)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Share my logs", Modifier.weight(1f), small = true) { vm.shareIntent()?.let { ctx.startActivity(it) } ?: run { vm.message = "Couldn't make the export."; vm.changed() } }
            Btn("Check for routine update", Modifier.weight(1f), small = true) { vm.checkPushedUpdate() }
        }
    }
}

@Composable
fun Done(vm: AppVm, w: WorkoutState) = Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center) {
    Panel {
        H(if (w.practice) "Practice done" else if (w.endedEarly) "Workout ended" else "Day done", 30)
        T(if (w.practice) "${w.setCount()} sets practised. Nothing was saved." else "${w.setCount()} sets logged and saved.", color = P.muted)
        Btn("Back to Days", Modifier.fillMaxWidth(), primary = true) { vm.home() }
    }
}

@Composable
fun RestBar(w: WorkoutState) {
    val end by RestClock.endAt.collectAsState()
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(end) { while (true) { now = SystemClock.elapsedRealtime(); delay(200) } }
    Panel {
        val e = end
        if (e == null) { Row(verticalAlignment = Alignment.CenterVertically) { T("2:00", 28, FontWeight.Bold, mono = true); Spacer(Modifier.width(12.dp)); T("Rest starts after the second Exercise's set", 13, color = P.muted) } }
        else {
            val left = e - now
            val due = w.nextStep()?.let { (p, _) -> if (p == w.parts().first) "first Exercise at ${fmt(RestClock.cue1LeftMs)}" else "second Exercise at 0:00" } ?: "next Superset at ${fmt(RestClock.cue1LeftMs)}"
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(if (left > 0) fmt(left) else "0:00", 28, FontWeight.Bold, if (left <= RestClock.cue1LeftMs) P.ink else P.fg, mono = true)
                Spacer(Modifier.width(12.dp)); T("Next: $due", 13, color = P.muted)
            }
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)).background(P.sunk)) {
                Box(Modifier.fillMaxWidth((left.toFloat() / RestClock.restMs).coerceIn(0f, 1f)).fillMaxHeight().background(P.accent))
            }
        }
    }
}

@Composable
fun Board(vm: AppVm, w: WorkoutState) {
    BackHandler { vm.message = "Use End workout to leave."; vm.changed() }
    var sheet by remember { mutableStateOf<String?>(null) }
    val i = w.cur(); val st = w.nextStep(i); val (f, s) = w.parts(i)
    val view = w.view?.takeIf { st != null } ?: st?.first ?: f
    LaunchedEffect(w.confirmEnd) { if (w.confirmEnd) { delay(3000); w.confirmEnd = false; vm.changed() } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { H(if (w.practice) "${w.day.name} · practice" else w.day.name, 26); T((if (w.practice) "Nothing is saved · " else "") + "Superset ${i + 1} of ${w.day.supersets.size} · ${w.doneCount()} done", 13, color = P.muted) }
            Btn(if (w.confirmEnd) "Tap again to end" else "End workout", small = true) { if (w.confirmEnd) vm.end() else { w.confirmEnd = true; vm.changed() } }
        }
        // The Superset strip: the Day overview. Tap one to do it next.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            w.order.forEach { j ->
                val cur = j == i; val fin = w.ssDone(j)
                Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(P.sunk).border(if (cur) 2.dp else 1.dp, if (cur) P.ink else P.line, RoundedCornerShape(10.dp))
                    .clickable { w.chooseNext(j); vm.changed() }.padding(6.dp), contentAlignment = Alignment.Center) {
                    T("${j + 1}\n${vm.store.routine.exercises[w.day.supersets[j].a.exercise]?.name?.split(" ")?.last()}", 12, FontWeight.SemiBold, if (fin) P.done else if (cur) P.ink else P.fg, align = TextAlign.Center)
                }
            }
        }
        RestBar(w)
        // The A/B switch: the active Exercise is marked with a dot.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(f, s).forEach { p ->
                val sel = p == view; val e = w.ex(i, p)
                Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (sel) P.accent else P.sunk).border(1.dp, if (sel) P.accent else P.line, RoundedCornerShape(10.dp))
                    .clickable { w.view = p; vm.changed() }.padding(10.dp)) {
                    Row { T("${p.uppercaseChar()}${if (st?.first == p) " •" else ""}", 14, FontWeight.Bold, if (sel) P.onAccent else P.fg); Spacer(Modifier.width(6.dp)); T(e.name, 14, color = if (sel) P.onAccent else P.fg) }
                    T(if (w.isReady(i, p)) "${w.logOf(i, p).size}/${w.ss(i).side(p).sets} sets" else "Set up", 12, color = if (sel) P.onAccent else P.muted)
                }
            }
        }
        ExerciseColumn(vm, w, i, view) { sheet = it }
        if (!w.started(i)) Btn("⇄ Swap A/B", Modifier.align(Alignment.CenterHorizontally), small = true) { w.swap(); vm.changed() }
        LogPanel(vm, w, i, view)
        Spacer(Modifier.height(24.dp))
    }
    sheet?.let { Sheet(vm, w, i, it, open = { n -> sheet = n }) { sheet = null } }
}

@Composable
fun ExerciseColumn(vm: AppVm, w: WorkoutState, i: Int, p: Char, open: (String) -> Unit) {
    val e = w.ex(i, p); val side = w.ss(i).side(p); val locked = w.logOf(i, p).isNotEmpty()
    Panel(Modifier.heightIn(min = 320.dp)) {
        // Tap the name to do something else instead, this Session.
        Text(e.name + if (locked) "" else " ▾", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = P.fg,
            textDecoration = if (locked) null else TextDecoration.Underline,
            modifier = if (locked) Modifier else Modifier.clickable { open("instead:$p") })
        if (!w.isReady(i, p)) {
            val (lw, _) = w.loadFor(i, p)
            if (weightStep(e.load) > 0) Column { T("Load", 12, color = P.muted); Row(verticalAlignment = Alignment.Bottom) { T(fmtW(lw), 30, FontWeight.Bold, mono = true); T("  " + unitOf(e.load), 13, color = P.muted) } }
            else T(unitOf(e.load), 13, color = P.muted)
            e.settings["gym"]?.let { T("Settings: $it", 14) }
            val steps = vm.setupFor(e.id)
            if (steps.isNotEmpty()) Bullets(steps, numbered = true) else T("No setup steps yet.", 13, color = P.muted)
            Btn("Edit setup", small = true) { open("edit:$p") }
            Spacer(Modifier.weight(1f, fill = false))
            Btn("Set up ✓", Modifier.fillMaxWidth(), primary = true) { w.markReady(i, p); vm.changed() }
        } else {
            T("${side.sets} × ${side.lo}–${side.hi}${if (e.perSide) " each side" else ""}", 13, color = P.muted)
            val st = w.nextStep(i)
            for (k in 0 until side.sets) {
                val x = w.logOf(i, p).getOrNull(k); val cur = st?.first == p && st.second == k
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (cur) P.soft else P.sunk).padding(horizontal = 10.dp, vertical = 8.dp)) {
                    T("Set ${k + 1}", 14, color = if (x != null) P.done else if (cur) P.ink else P.fg, modifier = Modifier.weight(1f))
                    val txt = when { x != null -> (if (weightStep(e.load) > 0) fmtW(x.weight) + " × " else "") + x.reps + " ✓"
                        cur -> (if (weightStep(e.load) > 0) fmtW(w.pendingW) + " × " else "") + w.pendingR; else -> "—" }
                    T(txt, 14, FontWeight.SemiBold, if (x != null) P.done else if (cur) P.ink else P.fg, mono = true)
                }
            }
            val tip = vm.tipFor(e.id); val notes = e.notes + tip.notes
            if (notes.isNotEmpty()) { T("YOUR NOTES", 12, FontWeight.Bold, P.muted); Bullets(notes) }
            if (tip.cues.isNotEmpty()) { T("CUES", 12, FontWeight.Bold, P.muted); Bullets(tip.cues.take(3)) }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Btn("Setup", small = true) { open("setup:$p") }; Btn("How to", small = true) { open("how:$p") }; Btn("+ Note", small = true) { open("note:$p") }
            }
        }
    }
}

@Composable
fun LogPanel(vm: AppVm, w: WorkoutState, i: Int, view: Char) {
    val st = w.nextStep(i)
    Panel {
        when {
            w.phase == Phase.CALLS -> {
                H("Next time?", 20)
                listOf(w.parts(i).first, w.parts(i).second).forEach { p ->
                    val id = w.exId(i, p)
                    T(w.ex(i, p).name, 15, FontWeight.SemiBold); T("Pick nothing to repeat the same next time.", 12, color = P.muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Btn("Up", Modifier.weight(1f), pressed = w.calls[id] == "up") { w.toggleCall(id, "up"); vm.changed() }
                        Btn("Could up", Modifier.weight(1f), pressed = w.calls[id] == "could-up") { w.toggleCall(id, "could-up"); vm.changed() }
                    }
                }
                Btn("Next Superset →", Modifier.fillMaxWidth(), primary = true) { vm.nextSuperset() }
            }
            st == null -> {}
            !w.isReady(i, st.first) -> T("Load the weight and set up ${w.ex(i, st.first).name}, then tap Set up ✓ to start logging reps.", 13, color = P.muted, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            else -> {
                val e = w.ex(i, st.first)
                if (view != st.first) T("Logging ${st.first.uppercaseChar()}: ${e.name}, set ${st.second + 1}", 13, color = P.muted, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (weightStep(e.load) > 0) Stepper(Modifier.weight(1f), fmtW(w.pendingW), unitOf(e.load)) { d -> w.adjust(true, d); vm.changed() }
                    Stepper(Modifier.weight(1f), w.pendingR.toString(), "reps" + if (e.perSide) " each side" else "") { d -> w.adjust(false, d); vm.changed() }
                }
                Btn("✓ Log ${st.first.uppercaseChar()} set ${st.second + 1}", Modifier.fillMaxWidth().heightIn(min = 64.dp), primary = true) { vm.logSet() }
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
                    T("ANY OTHER EXERCISE", 12, FontWeight.Bold, P.muted)
                    Field(q, { q = it }, hint = "Search Exercises")
                    vm.store.routine.exercises.values.filter { it.id !in listed && (q.isBlank() || it.name.contains(q.trim(), ignoreCase = true)) }.sortedBy { it.name }.forEach { x ->
                        Btn(x.name, Modifier.fillMaxWidth(), small = true) { w.doInstead(p, x.id); vm.changed(); close() }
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
                "how" -> {
                    val tip = vm.tipFor(e.id); H(e.name, 20)
                    val notes = e.notes + tip.notes
                    if (notes.isNotEmpty()) { T("YOUR NOTES", 12, FontWeight.Bold, P.muted); Bullets(notes) }
                    vm.setupFor(e.id).takeIf { it.isNotEmpty() }?.let { T("SETUP", 12, FontWeight.Bold, P.muted); Bullets(it, numbered = true) }
                    if (tip.cues.isNotEmpty()) { T("CUES", 12, FontWeight.Bold, P.muted); Bullets(tip.cues) }
                    if (e.settings.isNotEmpty()) { T("SETTINGS", 12, FontWeight.Bold, P.muted); Bullets(e.settings.map { (k, v) -> (if (k == "gym") "Gym: " else "Office: ") + v }) }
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

/** Practice runs the whole of workout mode, timer and cues included, without saving any Session. */
@Composable
fun PracticePanel(vm: AppVm) {
    var quick by remember { mutableStateOf(true) }
    val main = vm.store.routine.workout("main")
    Panel {
        H("Practice", 20)
        T("Try workout mode without saving anything. Notes and setup edits still save.", 13, color = P.muted)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Btn("Quick rest 0:20", Modifier.weight(1f), pressed = quick, small = true) { quick = true }
            Btn("Full rest 2:00", Modifier.weight(1f), pressed = !quick, small = true) { quick = false }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            main.days.forEach { d -> Btn(d.name, Modifier.weight(1f), small = true) { vm.start(d.id, practice = true, quick = quick) } }
        }
    }
}
