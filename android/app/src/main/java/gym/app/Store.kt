package gym.app

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Everything the app holds, in one JSON file in app storage: the routine and every Session.
 * The export written to Documents/gym after each Session is the same JSON (ADR 0002).
 */
class Store(private val ctx: Context) {
    private val file = File(ctx.filesDir, "state.json")
    lateinit var routine: Routine
    val sessions = mutableListOf<Session>()
    var lastExportUri: Uri? = null
        private set

    fun load() {
        if (file.exists()) {
            val o = JSONObject(file.readText())
            routine = Json.routine(o.getJSONObject("routine"))
            val ss = o.getJSONArray("sessions")
            sessions.clear(); for (i in 0 until ss.length()) sessions += Json.session(ss.getJSONObject(i))
        } else {
            routine = Json.routine(JSONObject(asset("routine.json")))
            val h = JSONObject(asset("history.json")).getJSONArray("sessions")
            sessions.clear(); for (i in 0 until h.length()) sessions += Json.session(h.getJSONObject(i))
            sessions.sortBy { it.seq ?: Int.MAX_VALUE }
            save()
        }
    }

    fun asset(name: String) = ctx.assets.open(name).bufferedReader().use { it.readText() }

    fun stateJson(): JSONObject = JSONObject().apply {
        put("schemaVersion", 1)
        put("exportedAt", java.time.OffsetDateTime.now().toString())
        put("routine", Json.routine(routine))
        put("sessions", JSONArray().apply { sessions.forEach { put(Json.session(it)) } })
    }

    /** Atomic write: a crash mid-save never leaves a half-written file. */
    fun save() {
        val tmp = File(ctx.filesDir, "state.json.tmp")
        tmp.writeText(stateJson().toString())
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }

    fun upsert(s: Session) {
        val i = sessions.indexOfFirst { it.id == s.id }
        if (i >= 0) sessions[i] = s else sessions += s
        save()
    }

    /** The workout in progress, kept apart from the saved Sessions until it is ended with Save. */
    private val draftFile = File(ctx.filesDir, "draft.json")
    fun saveDraft(s: Session) {
        val tmp = File(ctx.filesDir, "draft.json.tmp")
        tmp.writeText(Json.session(s).toString())
        if (!tmp.renameTo(draftFile)) { draftFile.delete(); tmp.renameTo(draftFile) }
    }
    fun clearDraft() { draftFile.delete() }
    fun loadDraft(): Session? = try { if (draftFile.exists()) Json.session(JSONObject(draftFile.readText())) else null } catch (e: Exception) { null }

    fun remove(id: String) { if (sessions.removeAll { it.id == id }) save() }

    /** Writes Documents/gym/gym-export.json, replacing the last one. Returns its uri, or null on failure. */
    fun export(): Uri? = try {
        val resolver = ctx.contentResolver
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val name = "gym-export.json"
        var uri: Uri? = null
        resolver.query(collection, arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?",
            arrayOf(name, "Documents/gym/"), null)?.use { c -> if (c.moveToFirst()) uri = Uri.withAppendedPath(collection, c.getLong(0).toString()) }
        if (uri == null) {
            uri = resolver.insert(collection, ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Documents/gym")
            })
        }
        uri?.let { u -> resolver.openOutputStream(u, "wt")?.use { it.write(stateJson().toString(2).toByteArray()) } }
        lastExportUri = uri
        uri
    } catch (e: Exception) { null }

    /** Most recent entry for an Exercise, newest Session first. */
    fun lastEntry(exercise: String): Entry? {
        for (s in sessions.asReversed()) s.entries.lastOrNull { it.exercise == exercise && it.sets.isNotEmpty() }?.let { return it }
        return null
    }

    /** Dated main-Workout Sessions in the current Monday-to-Sunday week. */
    fun sessionsThisWeek(): Int {
        val today = java.time.LocalDate.now()
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        return sessions.count { s -> s.workout == "main" && s.date != null && !java.time.LocalDate.parse(s.date).isBefore(monday) }
    }
}
