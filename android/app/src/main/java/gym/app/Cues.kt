package gym.app

import android.content.Context
import android.os.VibrationEffect
import android.os.VibratorManager

/** The rest-timer cue sounds Eric can pick from (made by android/tools/make_cues.py). */
object Cues {
    val options = listOf(
        "kalimba" to "Kalimba run",
        "chime" to "Soft chime",
        "bell" to "Low bell",
        "tok" to "Wood tok",
        "tick" to "Short tick",
        "vibrate" to "Vibrate only",
    )

    /** cue_<key>_1 rings twice (first Exercise), cue_<key>_2 three times (second Exercise). */
    fun res(ctx: Context, key: String, first: Boolean): Int =
        ctx.resources.getIdentifier("cue_${key}_${if (first) 1 else 2}", "raw", ctx.packageName)

    fun current(ctx: Context) = ctx.getSharedPreferences("gym", Context.MODE_PRIVATE).getString("cue", "kalimba") ?: "kalimba"

    fun vibrate(ctx: Context, first: Boolean) {
        val pulses = if (first) 2 else 3
        val timings = LongArray(pulses * 2) { if (it % 2 == 0) (if (it == 0) 0L else 650L) else 220L }
        ctx.getSystemService(VibratorManager::class.java).defaultVibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
    }
}
