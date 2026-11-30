package gym.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import kotlinx.coroutines.flow.MutableStateFlow

/** What the UI reads to draw the rest countdown. Times are SystemClock.elapsedRealtime() ms. */
object RestClock {
    val endAt = MutableStateFlow<Long?>(null)
    /** 2:00 with the first cue at 1:30, or 0:20 with it at 0:15 for a quick practice rest. */
    @Volatile var restMs = 120_000L
    @Volatile var cue1LeftMs = 90_000L
}

/**
 * The foreground service that runs for a whole workout. During each 2:00 rest it holds a partial
 * wake lock and fires the two cues from elapsedRealtime, so they play with the screen locked:
 * the kalimba rings twice at 1:30 (first Exercise) and three times at 0:00 (second Exercise),
 * ducking YouTube Music with transient may-duck audio focus, plus a matching vibration.
 */
class RestTimerService : Service() {
    companion object {
        const val ACTION_BEGIN = "gym.BEGIN"
        const val ACTION_REST = "gym.REST"
        const val ACTION_STOP = "gym.STOP"
        const val ACTION_CANCEL_REST = "gym.CANCEL_REST"
        const val ACTION_EXTEND = "gym.EXTEND"
        const val EXTRA_END = "end"; const val EXTRA_FIRST = "first"; const val EXTRA_SECOND = "second"; const val EXTRA_DAY = "day"
        private const val CHANNEL = "rest"; private const val NOTE_ID = 1

        fun begin(ctx: Context, day: String) =
            ctx.startForegroundService(Intent(ctx, RestTimerService::class.java).setAction(ACTION_BEGIN).putExtra(EXTRA_DAY, day))
        fun rest(ctx: Context, endAt: Long, first: String, second: String) =
            ctx.startService(Intent(ctx, RestTimerService::class.java).setAction(ACTION_REST)
                .putExtra(EXTRA_END, endAt).putExtra(EXTRA_FIRST, first).putExtra(EXTRA_SECOND, second))
        /** +30s: moves 0:00 later. A 1:30 cue that already played doesn't play again. */
        fun extend(ctx: Context, newEnd: Long) = ctx.startService(Intent(ctx, RestTimerService::class.java).setAction(ACTION_EXTEND).putExtra(EXTRA_END, newEnd))
        fun cancelRest(ctx: Context) = ctx.startService(Intent(ctx, RestTimerService::class.java).setAction(ACTION_CANCEL_REST))
        fun stop(ctx: Context) = ctx.startService(Intent(ctx, RestTimerService::class.java).setAction(ACTION_STOP))
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var pool: SoundPool
    private val sounds = mutableMapOf<Pair<String, Boolean>, Int>()
    private var wake: PowerManager.WakeLock? = null
    private var day = "Workout"
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        pool = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(attrs).build()
        for ((key, _) in Cues.options) for (first in listOf(true, false)) {
            val id = Cues.res(this, key, first); if (id != 0) sounds[key to first] = pool.load(this, id, 1)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Rest timer", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null); enableVibration(false); lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_BEGIN -> {
                day = intent.getStringExtra(EXTRA_DAY) ?: day
                startForeground(NOTE_ID, note("$day in progress", "Rest starts after the second Exercise's set", null),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            }
            ACTION_REST -> {
                val end = intent.getLongExtra(EXTRA_END, 0L)
                val first = intent.getStringExtra(EXTRA_FIRST) ?: "first Exercise"
                val second = intent.getStringExtra(EXTRA_SECOND) ?: "second Exercise"
                startRest(end, first, second)
            }
            ACTION_EXTEND -> { val end = intent.getLongExtra(EXTRA_END, 0L); if (RestClock.endAt.value != null) startRest(end, lastFirst, lastSecond, keepFirstCue = cue1Done) }
            ACTION_CANCEL_REST -> { clearRest(); RestClock.endAt.value = null; update("$day in progress", "Superset done. Set up the next one when you're ready.", null) }
            ACTION_STOP -> { clearRest(); RestClock.endAt.value = null; stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
        }
        return START_NOT_STICKY
    }

    private var lastFirst = ""; private var lastSecond = ""; private var cue1Done = false

    private fun startRest(end: Long, first: String, second: String, keepFirstCue: Boolean = false) {
        clearRest()
        lastFirst = first; lastSecond = second; cue1Done = keepFirstCue
        RestClock.endAt.value = end
        wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "gym:rest").apply { acquire((end - SystemClock.elapsedRealtime()).coerceAtLeast(0) + 15_000L) }
        val now = SystemClock.elapsedRealtime()
        update("Rest · next: $first at ${fmt(RestClock.cue1LeftMs)}", "Then $second at 0:00", end)
        // A rest restored by Undo may be partway through: cues whose time has passed don't fire late.
        val d1 = end - RestClock.cue1LeftMs - now; val d2 = end - now
        if (d1 >= 0 && !cue1Done) handler.postDelayed({ cue1Done = true; cue(true); update("Go: $first", "Then $second at 0:00", end) }, d1)
        else update("Go: $first", "Then $second at 0:00", end)
        if (d2 >= 0) handler.postDelayed({ cue(false); update("Go: $second", "$day in progress", null) }, d2)
        handler.postDelayed({ releaseWake() }, (end - now + 6_000L).coerceAtLeast(0))
    }

    private fun clearRest() { handler.removeCallbacksAndMessages(null); releaseWake() }
    private fun releaseWake() { wake?.let { if (it.isHeld) it.release() }; wake = null }

    private fun cue(first: Boolean) {
        android.util.Log.i("GymTimer", "cue " + (if (first) "first" else "second") + " at " + SystemClock.elapsedRealtime() + " (rest ends " + RestClock.endAt.value + ")")
        val key = Cues.current(this)
        sounds[key to first]?.let { sid ->
            val am = getSystemService(AudioManager::class.java)
            val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).build()
            am.requestAudioFocus(focus)
            pool.play(sid, 1f, 1f, 1, 0, 1f)
            handler.postDelayed({ am.abandonAudioFocusRequest(focus) }, if (first) 3_100L else 4_200L)
        }
        Cues.vibrate(this, first)
    }

    private fun update(title: String, text: String, end: Long?) =
        getSystemService(NotificationManager::class.java).notify(NOTE_ID, note(title, text, end))

    private fun note(title: String, text: String, end: Long?): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        val b = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(title).setContentText(text)
            .setOngoing(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_STOPWATCH)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            .setColor(0xFF8F99FB.toInt())
        if (end != null) {
            // Wall-clock time the countdown reaches 0:00; the system draws the ticking time itself.
            b.setWhen(System.currentTimeMillis() + (end - SystemClock.elapsedRealtime()))
                .setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
        }
        // Android 16+: ask for a Live Update, the status-bar countdown chip. Called by name so older SDK stubs still build.
        try { b.javaClass.getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType).invoke(b, true) } catch (_: Exception) {}
        return b.build()
    }

    override fun onDestroy() { clearRest(); pool.release(); super.onDestroy() }
}
