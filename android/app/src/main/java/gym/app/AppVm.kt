package gym.app

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import org.json.JSONObject
import java.io.File

/** A routine offered from outside the app, waiting for Eric to accept it. */
class RoutineUpdate(val routine: Routine, val added: List<String>, val removed: List<String>, val changed: List<String>)

class AppVm(app: Application) : AndroidViewModel(app) {
    val store = Store(app).also { it.load() }
    val tips: Map<String, Tip> = Tips.parse(store.asset("tips.md"))
    var workout by mutableStateOf<WorkoutState?>(null)
    var update by mutableStateOf<RoutineUpdate?>(null)
    var message by mutableStateOf<String?>(null)
    /** Bumped after every change to plain (non-Compose) state so the screen redraws. */
    var tick by mutableIntStateOf(0)
    fun changed() { tick++ }

    /** Cue sound, kept on the phone. "vibrate" means no sound, buzz only. */
    private val prefs = app.getSharedPreferences("gym", android.content.Context.MODE_PRIVATE)
    var cueSound by mutableStateOf(prefs.getString("cue", "tick") ?: "tick")
    var settingsOpen by mutableStateOf(false)
    fun pickCue(key: String) { cueSound = key; prefs.edit().putString("cue", key).apply(); previewCue(key, true) }
    private var preview: android.media.MediaPlayer? = null
    fun previewCue(key: String, first: Boolean) {
        preview?.release(); preview = null
        if (key == "vibrate") { Cues.vibrate(getApplication(), first); return }
        val id = Cues.res(getApplication(), key, first); if (id == 0) return
        preview = android.media.MediaPlayer.create(getApplication(), id)?.also { it.start() }
    }

    fun tipFor(id: String) = Tips.forExercise(tips, store.routine.exercises.getValue(id).name)
    fun setupFor(id: String): List<String> = store.routine.exercises.getValue(id).setup ?: tipFor(id).setup

    /** A workout the app was closed in the middle of (e.g. the phone killed it): Save or Discard it from Home. */
    var draft by mutableStateOf(store.loadDraft())
    fun keepDraft(save: Boolean) {
        val d = draft ?: return
        if (save) { store.upsert(d); if (store.export() == null) message = "Saved on the phone, but the export to Documents/gym failed. Use Share my logs." }
        store.clearDraft(); draft = null; changed()
    }

    /** The bottom tab, and screens pushed over it (a Session, an Exercise): Back pops them. */
    var tab by mutableStateOf(Tab.HOME)
    val stack = mutableStateListOf<Screen>()
    fun open(s: Screen) { stack.add(s) }
    fun back() { stack.removeLastOrNull() }

    fun start(workoutId: String, dayId: String) {
        if (draft != null) keepDraft(true) // starting a new Day keeps the unfinished one
        val wk = store.routine.workout(workoutId)
        val day = wk.days.first { it.id == dayId }
        RestClock.restMs = 120_000L
        RestClock.cue1LeftMs = 90_000L
        stack.clear()
        workout = WorkoutState(store, wk.id, day)
        RestTimerService.begin(getApplication(), day.name)
        changed()
    }

    fun logSet() {
        val w = workout ?: return
        val end = w.logSet(RestClock.endAt.value)
        if (end != null) startRest(w, end)
        if (w.phase == Phase.CALLS) RestTimerService.cancelRest(getApplication())
        changed()
    }

    private fun startRest(w: WorkoutState, end: Long) {
        val (f, s) = w.parts()
        RestTimerService.rest(getApplication(), end, w.ex(w.cur(), f).name, w.ex(w.cur(), s).name)
    }

    /** Undo puts the rest clock back as it was before that set: the earlier rest if it's still running, else none. */
    fun undo() {
        val w = workout ?: return
        val u = w.undo() ?: return
        if (u.changeClock) {
            val before = u.restEnd
            if (before != null && before > android.os.SystemClock.elapsedRealtime()) startRest(w, before)
            else RestTimerService.cancelRest(getApplication())
        }
        changed()
    }

    fun addThirty() {
        val end = RestClock.endAt.value ?: return
        val now = android.os.SystemClock.elapsedRealtime(); if (end <= now) return
        RestClock.endAt.value = end + 30_000L
        RestTimerService.extend(getApplication(), end + 30_000L)
    }

    fun skip() {
        val w = workout ?: return
        w.skip(RestClock.endAt.value)
        RestTimerService.cancelRest(getApplication())
        changed()
    }

    fun nextSuperset() { workout?.nextSuperset(); changed() }
    /** End workout. With nothing logged there is nothing to save, so it goes straight back to the Days. */
    fun end(save: Boolean) {
        val w = workout ?: return
        if (w.setCount() == 0) { store.clearDraft(); workout = null; RestTimerService.stop(getApplication()); changed(); return }
        w.finish(save); finished(); changed()
    }
    private fun finished() {
        RestTimerService.stop(getApplication())
        if (workout?.saved != true) return
        // Only a failure gets a message; a working save is silent.
        if (store.export() == null) message = "Saved on the phone, but the export to Documents/gym failed. Use Share my logs."
    }
    fun home() { workout = null; stack.clear(); tab = Tab.HOME; changed() }

    /** Eric's notes on an Exercise: his edited list, or his added notes plus the ones from the old log. */
    fun notesFor(id: String): List<String> { val e = store.routine.exercises.getValue(id); return if (e.notesEdited) e.notes else e.notes + tipFor(id).notes }
    fun saveNotes(id: String, lines: List<String>) {
        val e = store.routine.exercises.getValue(id)
        e.notes.clear(); e.notes += lines.map { it.trim() }.filter { it.isNotEmpty() }; e.notesEdited = true
        store.save(); changed()
    }

    fun addNote(id: String, text: String) { if (text.isBlank()) return; store.routine.exercises.getValue(id).notes.add(0, text.trim()); store.save(); changed() }
    fun saveSetup(id: String, steps: List<String>, gym: String) {
        val e = store.routine.exercises.getValue(id)
        e.setup = steps.map { it.trim() }.filter { it.isNotEmpty() }
        if (gym.isBlank()) e.settings.remove("gym") else e.settings["gym"] = gym.trim()
        store.save(); changed()
    }

    /** A new Exercise made in the app. It gets a permanent id from its name, and can be saved as an Alternative. */
    fun newExercise(name: String, load: String, perSide: Boolean, alternativeTo: String?): String? {
        val n = name.trim(); if (n.isEmpty()) return null
        val ex = store.routine.exercises
        val base = n.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "exercise" }
        var id = base; var k = 2; while (id in ex) id = "$base-${k++}"
        ex[id] = Exercise(id, n, load, perSide, mutableListOf(), mutableMapOf(), mutableListOf(), null)
        alternativeTo?.let { ex[it]?.alternatives?.add(id) }
        store.save(); changed()
        return id
    }

    fun shareIntent(): Intent? {
        val uri = store.lastExportUri ?: store.export() ?: return null
        return Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share my logs")
    }

    /** A routine update shared from a phone chat, opened as a file, or pushed by Claude over adb. */
    fun offer(text: String?) {
        if (text.isNullOrBlank()) return
        try {
            val o = JSONObject(text)
            val r = Json.routine(if (o.has("routine")) o.getJSONObject("routine") else o)
            val old = store.routine
            val added = r.exercises.keys.filter { it !in old.exercises }.map { r.exercises.getValue(it).name }
            val removed = old.exercises.keys.filter { it !in r.exercises }.map { old.exercises.getValue(it).name }
            val changed = mutableListOf<String>()
            for (w in r.workouts) { val ow = old.workouts.firstOrNull { it.id == w.id }
                for (d in w.days) { val od = ow?.days?.firstOrNull { it.id == d.id }
                    if (od == null) { changed += "${w.name}: new ${d.name}"; continue }
                    val sig = { x: Day -> x.supersets.joinToString { "${it.a.exercise}:${it.a.sets}:${it.a.lo}-${it.a.hi}/${it.b.exercise}:${it.b.sets}:${it.b.lo}-${it.b.hi}" } }
                    if (sig(d) != sig(od)) changed += "${d.name} changed" } }
            update = RoutineUpdate(r, added, removed, changed)
        } catch (e: Exception) { message = "That file isn't a routine the app can read." }
        changed()
    }
    fun offerUri(uri: Uri) = offer(getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() })
    fun handleIntent(i: Intent?) {
        if (i == null) return
        when (i.action) {
            Intent.ACTION_SEND -> { @Suppress("DEPRECATION") val u = i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM); if (u != null) offerUri(u) else offer(i.getStringExtra(Intent.EXTRA_TEXT)) }
            Intent.ACTION_VIEW -> i.data?.let { offerUri(it) }
        }
    }
    /** Claude on the laptop can `adb push` a file here: Android/data/gym.app/files/routine-update.json */
    fun checkPushedUpdate() {
        val f = File(getApplication<Application>().getExternalFilesDir(null), "routine-update.json")
        if (f.exists()) offer(f.readText()) else { message = "No routine update waiting."; changed() }
    }
    fun acceptUpdate() {
        val u = update ?: return
        val old = store.routine
        for ((id, e) in u.routine.exercises) old.exercises[id]?.let { o ->
            if (e.notes.isEmpty()) e.notes += o.notes
            if (e.setup == null) e.setup = o.setup
        }
        // Nothing is deleted: Exercises the update leaves out stay, with their history, outside any Day.
        for ((id, o) in old.exercises) if (id !in u.routine.exercises) u.routine.exercises[id] = o
        store.routine = u.routine; store.save()
        File(getApplication<Application>().getExternalFilesDir(null), "routine-update.json").delete()
        update = null; changed()
    }
    fun declineUpdate() { update = null; changed() }
}
