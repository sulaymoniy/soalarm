package com.sulaymoniy.soalarm.alarm

import com.sulaymoniy.soalarm.i18n.str
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.UserManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.SoAlarmApp
import com.sulaymoniy.soalarm.data.Alarm
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.ring.AlarmRingActivity
import com.sulaymoniy.soalarm.ring.WashConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service that plays the alarm song (looping, fading in) and vibrates
 * until the hand-washing check is passed.
 */
class AlarmService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var player: MediaPlayer? = null
    /** Plays a SoAlarm sound straight from the synthesizer when its file is missing. */
    @Volatile private var synth: com.sulaymoniy.soalarm.sound.SoAlarmSounds.LiveSynth? = null
    @Volatile private var lastVolume = START_VOLUME
    /** Extra loud (Pro): a gain boost on the playing sound's audio session. */
    private var booster: android.media.audiofx.LoudnessEnhancer? = null
    private var boostedSession = 0
    /** Says the time / alarm name while ringing (Pro). */
    private var voice: RingVoice? = null
    private var toneJob: Job? = null
    /** Where a user sound starts (its start point); loops come back here too. */
    private var loopStartMs = 0
    private var fadeJob: Job? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var focusRequest: AudioFocusRequest? = null
    private var ringingId: Long? = null
    /** The invisible "over other apps" window that lets the ring screen come back (Android 15+). */
    private var anchor: RingLeash.Anchor? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // A null intent means Android restarted us after killing the process mid-ring.
        val alarmId = intent?.getLongExtra(EXTRA_ALARM_ID, -1L)?.takeIf { it >= 0 }
            ?: RingState.current(this)
        if (alarmId == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        // Sound and label come with the intent, or from the saved ring state after a
        // process restart or reboot. No database read, so this works before the first unlock.
        // Another alarm is already ringing: ring this one right after it (dismissed or snoozed).
        // startForeground must still be called, but with the ringing alarm's notification unchanged.
        val current = ringingId
        if (current != null && alarmId != current) {
            PendingRings.add(this, alarmId, intent?.getStringExtra(EXTRA_SOUND_URI), intent?.getStringExtra(EXTRA_LABEL))
            goForeground(current, RingState.label(this))
            return START_STICKY
        }

        val soundUri = intent?.getStringExtra(EXTRA_SOUND_URI) ?: RingState.soundUri(this)
        val label = intent?.getStringExtra(EXTRA_LABEL) ?: RingState.label(this)

        if (!goForeground(alarmId, label)) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (ringingId == null) {
            ringingId = alarmId
            // The same ring coming back (after a crash or a killed process) keeps its safe mode
            // and its "Roger that" breaks used so far.
            val resumed = RingState.current(this) == alarmId
            RingGuard.onRingStart(this, resumed)
            RingLeash.reset()
            RingState.set(this, alarmId, soundUri, label)
            RingSession.onRingStart(this, alarmId, soundUri)
            ChallengeAudio.reset()
            val extras = RingExtras.load(this, alarmId)
            RingFlow.start(this, extras.snoozeMaxCount, resumed)
            if (extras.quick) {
                // Quick alarms delete themselves once they have rung.
                QuickAlarm.markRang(this, alarmId)
                scope.launch(Dispatchers.IO) { runCatching { QuickAlarm.cleanUp(this@AlarmService) } }
            }
            acquireWakeLock()
            startSound(soundUri, extras)
            if (extras.vibrate) startVibration()
            openRingScreen()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        scope.cancel()
        fadeJob = null
        player?.run {
            runCatching { stop() }
            release()
        }
        player = null
        synth?.release()
        synth = null
        runCatching { booster?.release() }
        booster = null
        voice?.release()
        voice = null
        vibrator?.cancel()
        anchor?.hide()
        anchor = null
        RingLeash.reset()
        com.sulaymoniy.soalarm.stats.Attempts.abandonOpen(this)
        RingGuard.onRingEnd(this)
        RingFlow.clear(this)
        focusRequest?.let { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }
        wakeLock?.takeIf { it.isHeld }?.release()
        RingState.clear(this)
        super.onDestroy()
    }

    // ---- Foreground notification -----------------------------------------------------------

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    /**
     * The ongoing notification. While the ring screen is open it's a quiet one under its own
     * id: switching ids makes Android remove the alarm notification together with its
     * heads-up banner, which would otherwise stay over the top of the challenge.
     */
    private fun goForeground(alarmId: Long, label: String): Boolean {
        val type = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            else -> 0
        }
        val open = ringScreenShown
        return try {
            ServiceCompat.startForeground(
                this,
                if (open) OPEN_NOTIFICATION_ID else NOTIFICATION_ID,
                notification(this, alarmId, label, open),
                type,
            )
            true
        } catch (e: Exception) {
            Log.e(TAG, "Could not start foreground service", e)
            false
        }
    }

    private fun openRingScreen() {
        // Usually the full-screen notification opens the screen. This direct start
        // helps when Android allows it (for example when the app is already open).
        try {
            startActivity(AlarmRingActivity.intent(this))
        } catch (e: Exception) {
            Log.i(TAG, "Relying on the full-screen notification to open the alarm screen")
        }
    }

    // ---- Sound -------------------------------------------------------------------------------

    private fun startSound(chosenSound: String?, extras: RingExtras) {
        // Free plan: a Fun or Loud sound plays Dawn instead (it always rings).
        val soundUri = com.sulaymoniy.soalarm.pro.ProFeatures.soundFor(chosenSound, com.sulaymoniy.soalarm.pro.ProStatus.isPro(this))
        // A real alarm can't be turned down while it rings (previews from the editor can).
        if (!extras.preview) RingGuard.lockVolume(this)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val audioManager = getSystemService(AudioManager::class.java)

        focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .build()
            .also { audioManager.requestAudioFocus(it) }

        player = buildPlayer(soundUri, attributes, audioManager)?.apply {
            if (loopStartMs > 0) {
                seekTo(loopStartMs)
                setOnCompletionListener { runCatching { it.seekTo(loopStartMs); it.start() } }
            } else {
                isLooping = true
            }
            setVolume(START_VOLUME, START_VOLUME)
            // A sound that breaks while playing (file removed, bad codec) switches to Dawn.
            setOnErrorListener { mp, _, _ -> onPlaybackError(mp, attributes, audioManager); true }
            start()
        }
        if (player == null) startLiveSynth(soundUri, attributes)

        // Volume = the alarm's level x gentle fade-in. It only ever rises: nothing the user does
        // turns it down (only the speech check's short listening window is quieter).
        // Extra loud (Pro): full level plus a boost; it can only make the alarm louder.
        val extraLoud = RingOptions.extraLoudOn(this)
        val level = RingOptions.level(extras.volume, extraLoud)
        // Say the time / the alarm's name (Pro), only while it really rings (not during a challenge).
        val pro = com.sulaymoniy.soalarm.pro.ProStatus.isPro(this)
        val sayTime = pro && RingOptions.sayTime(this)
        val sayLabel = pro && RingOptions.sayLabel(this) && extras.label.isNotBlank()
        if (sayTime || sayLabel) voice = RingVoice(this, com.sulaymoniy.soalarm.i18n.L.locale)
        var nextSpeech = SystemClock.elapsedRealtime() + 3_000
        val fadeMs = extras.gentleWakeSeconds.coerceAtLeast(0) * 1000L
        // Previews and "Test it now" keep their exit: no leash, no volume jump.
        val leashed = !extras.preview
        if (leashed && RingLeash.enabled(this)) anchor = RingLeash.Anchor(this).also { it.show() }
        var nextPull = 0L
        fadeJob = scope.launch {
            // Counted from when this ring began, so a ring that comes back after a crash or a
            // killed process carries on where it was instead of starting quiet again.
            val fadeStart = SystemClock.elapsedRealtime() - RingState.ringingForMs(this@AlarmService)
            var peak = 0f
            var vibrating = extras.vibrate
            while (isActive) {
                // "Roger that" grace timer: silent during a break, rings again when it runs out.
                RingFlow.tick(this@AlarmService)
                val grace = RingFlow.state.value
                val progress = if (fadeMs == 0L) 1f
                else ((SystemClock.elapsedRealtime() - fadeStart) / fadeMs.toFloat()).coerceIn(0f, 1f)
                // Squared curve: our ears hear loudness logarithmically, so this feels like a smooth rise.
                val fade = START_VOLUME + (1f - START_VOLUME) * progress * progress
                peak = maxOf(peak, level * fade)
                // The gentle rise only before the first break; after a timeout it's straight back to full.
                val full = if (grace.timeouts > 0) level else peak
                // Left the ring screen (Home, Recents, shade, another app, locked): full volume,
                // even during a "Roger that" break, and the screen comes back if that's turned on.
                val away = leashed && RingLeash.away(audioManager)
                val volume = if (away) level else full * RingFlow.volume() * ChallengeAudio.factor()
                val shouldVibrate = extras.vibrate && (away || RingFlow.vibrates())
                if (away) {
                    val nowPull = SystemClock.elapsedRealtime()
                    if (nowPull >= nextPull && RingLeash.enabled(this@AlarmService)) {
                        nextPull = nowPull + RingLeash.RETRY_MS
                        if (anchor == null) anchor = RingLeash.Anchor(this@AlarmService).also { it.show() }
                        RingLeash.pullBack(this@AlarmService)
                    }
                }
                if (shouldVibrate != vibrating) {
                    vibrating = shouldVibrate
                    if (shouldVibrate) startVibration() else vibrator?.cancel()
                }
                lastVolume = volume
                if (!extras.preview) RingGuard.enforce(audioManager)
                player?.setVolume(volume, volume)
                synth?.setVolume(volume)
                if (extraLoud) boost()
                val nowMs = SystemClock.elapsedRealtime()
                if (voice != null && grace.phase == RingPhase.RINGING && nowMs >= nextSpeech) {
                    nextSpeech = nowMs + RingOptions.SPEAK_EVERY_MS
                    val t = java.time.LocalTime.now()
                    RingOptions.spokenText(AlarmTime.formatTime(this@AlarmService, t.hour, t.minute), extras.label, sayTime, sayLabel)
                        ?.let { voice?.say(it) }
                }
                delay(200)
            }
        }
    }

    /**
     * Extra loud: puts a LoudnessEnhancer (positive gain only) on whatever is playing now, again
     * when the sound changes (fallbacks). If the phone has no such effect, nothing changes.
     */
    private fun boost() {
        val session = player?.let { runCatching { it.audioSessionId }.getOrNull() } ?: synth?.sessionId ?: return
        if (session == 0 || session == boostedSession) return
        runCatching { booster?.release() }
        booster = runCatching {
            android.media.audiofx.LoudnessEnhancer(session).apply {
                setTargetGain(RingOptions.EXTRA_LOUD_GAIN_MB)
                enabled = true
            }
        }.onFailure { Log.w(TAG, "Extra loud not available on this phone", it) }.getOrNull()
        boostedSession = session
    }

    /**
     * Tries the alarm's chosen sound, then SoAlarm's default (Dawn). Both of SoAlarm's own
     * sounds come from files made on this phone; when such a file is missing this returns
     * null and [startLiveSynth] synthesizes the sound instead.
     */
    private fun buildPlayer(requested: String?, attributes: AudioAttributes, audioManager: AudioManager): MediaPlayer? {
        val sounds = com.sulaymoniy.soalarm.sound.SoAlarmSounds
        loopStartMs = 0
        // "Random" becomes one sound of its section for this ring.
        val soundUri = com.sulaymoniy.soalarm.sound.SoundChoice.resolve(this, requested)
        // A sound the user added: a copy in device-protected storage, readable before unlock.
        if (com.sulaymoniy.soalarm.sound.UserSounds.isUser(soundUri)) {
            val item = com.sulaymoniy.soalarm.sound.UserSounds.byUri(this, soundUri)
            item?.let { fromFile(com.sulaymoniy.soalarm.sound.UserSounds.file(this, it), attributes) }?.let {
                loopStartMs = item.startMs
                return it
            }
            Log.w(TAG, "User sound missing or unplayable, falling back to Dawn")
            return buildPlayer(null, attributes, audioManager)
        }
        // Before the first unlock after a reboot, picked songs (and media files) can't be
        // read yet: go straight to the default instead of waiting for a failure.
        val locked = getSystemService(UserManager::class.java)?.isUserUnlocked == false
        val chosen = sounds.songFor(soundUri)
        if (chosen != null) {
            sounds.readyFile(this, chosen)?.let { f -> fromFile(f, attributes)?.let { return it } }
            if (sounds.readyFile(this, chosen) == null) return null // synthesize it live
        } else if (locked && !AlarmSound.readableWhileLocked(soundUri!!)) {
            Log.i(TAG, "Phone still locked after reboot: using the default sound")
        } else {
            runCatching {
                MediaPlayer().apply {
                    setAudioAttributes(attributes)
                    setDataSource(this@AlarmService, Uri.parse(soundUri))
                    prepare()
                }
            }.getOrNull()?.let { return it }
            Log.w(TAG, "Chosen alarm sound failed, falling back to Dawn")
        }
        val dawn = com.sulaymoniy.soalarm.sound.songs.Catalog.DEFAULT
        return sounds.readyFile(this, dawn)?.let { fromFile(it, attributes) }
    }

    private fun fromFile(f: java.io.File, attributes: AudioAttributes): MediaPlayer? = runCatching {
        MediaPlayer().apply {
            setAudioAttributes(attributes)
            setDataSource(f.path)
            prepare()
        }
    }.getOrNull()

    /**
     * No playable file: synthesize the chosen SoAlarm sound (or Dawn) right now and loop it.
     * Beeps cover the second or so that takes, and stay on if synthesis fails, after trying
     * the phone's own default alarm sound.
     */
    private fun startLiveSynth(soundUri: String?, attributes: AudioAttributes) {
        val song = com.sulaymoniy.soalarm.sound.SoAlarmSounds.songFor(soundUri) ?: com.sulaymoniy.soalarm.sound.songs.Catalog.DEFAULT
        Log.w(TAG, "No sound file ready, synthesizing ${song.id}")
        startToneFallback()
        com.sulaymoniy.soalarm.sound.SoAlarmSounds.startSynth(this, song, attributes) { live ->
            scope.launch {
                if (live == null || !isActive) {
                    live?.release()
                    if (live == null) systemDefaultPlayer(attributes)?.let { mp ->
                        toneJob?.cancel()
                        player = mp.apply { isLooping = true; setVolume(lastVolume, lastVolume); start() }
                    }
                    return@launch
                }
                toneJob?.cancel()
                live.setVolume(lastVolume)
                synth = live
            }
        }
    }

    private fun systemDefaultPlayer(attributes: AudioAttributes): MediaPlayer? {
        val default = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM) ?: return null
        return runCatching {
            MediaPlayer().apply {
                setAudioAttributes(attributes)
                setDataSource(this@AlarmService, default)
                prepare()
            }
        }.getOrNull()
    }

    private fun onPlaybackError(failed: MediaPlayer, attributes: AudioAttributes, audioManager: AudioManager) {
        if (player !== failed) return
        runCatching { failed.release() }
        player = buildPlayer(null, attributes, audioManager)?.apply {
            isLooping = true
            setVolume(lastVolume, lastVolume)
            start()
        }
        if (player == null) startLiveSynth(null, attributes)
    }

    /** Last resort so the alarm is never silent: repeating alarm-stream beeps. */
    private fun startToneFallback() {
        val tone = runCatching { ToneGenerator(AudioManager.STREAM_ALARM, ToneGenerator.MAX_VOLUME) }.getOrNull() ?: return
        toneJob = scope.launch {
            try {
                while (isActive) {
                    tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1000)
                    delay(1500)
                }
            } finally {
                tone.release()
            }
        }
    }

    // ---- Vibration ---------------------------------------------------------------------------

    private fun startVibration() {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }
        if (vib == null || !vib.hasVibrator()) return
        vibrator = vib
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 700, 500), 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vib.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(
                effect,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
        }
    }

    private fun acquireWakeLock() {
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SoAlarm:ringing")
            .apply { acquire(WAKE_LOCK_TIMEOUT_MS) }
    }

    companion object {
        private const val TAG = "AlarmService"
        private const val EXTRA_ALARM_ID = "alarm_id"
        private const val EXTRA_SOUND_URI = "sound_uri"
        private const val EXTRA_LABEL = "label"
        private const val NOTIFICATION_ID = 1001

        private const val OPEN_NOTIFICATION_ID = 1002

        /** True while the ring screen is in front (see [goForeground]). */
        @Volatile private var ringScreenShown = false
        @Volatile private var instance: AlarmService? = null

        /** The ring screen came to the front ([shown]) or left it. Main thread. */
        fun onRingScreenShown(context: Context, shown: Boolean) {
            if (ringScreenShown == shown) return
            ringScreenShown = shown
            val svc = instance ?: return
            val id = RingState.current(svc) ?: return
            svc.goForeground(id, RingState.label(svc))
        }

        internal fun notification(context: Context, alarmId: Long, label: String, screenOpen: Boolean): Notification {
            val ringScreen = PendingIntent.getActivity(
                context,
                alarmId.toInt(),
                AlarmRingActivity.intent(context),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val builder = NotificationCompat.Builder(context, if (screenOpen) SoAlarmApp.CHANNEL_ALARM_OPEN else SoAlarmApp.CHANNEL_ALARM)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(label.ifBlank { str(R.string.wake_up) })
                .setContentText(stopText(context, alarmId))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                // Updates (the next challenge, "2 of 2") change the text without a new banner.
                .setOnlyAlertOnce(true)
                .setContentIntent(ringScreen)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            if (!screenOpen) builder.setFullScreenIntent(ringScreen, true)
            return builder.build()
        }

        /** The first challenge still to do, with its settings, and "· 1 of 3" for several. */
        private fun stopText(context: Context, alarmId: Long): String {
            val extras = RingExtras.load(context, alarmId)
            return ChallengeText.notification(RingGuard.steps(context, extras), RingState.step(context), extras.mathCount)
        }


        /** Volume starts at 5 % and rises to 100 % over 60 seconds. */
        private const val START_VOLUME = 0.05f
        private const val WAKE_LOCK_TIMEOUT_MS = 60 * 60 * 1000L

        /**
         * Rings now with [alarm]'s real screen, sound and challenge, under a fake id so no
         * saved alarm changes. [alarm] null = a new alarm's defaults.
         */
        fun preview(context: Context, alarm: Alarm?) {
            val a = alarm ?: Alarm(hour = 0, minute = 0)
            RingExtras.save(context, RingExtras.PREVIEW_ID, RingExtras.from(a, preview = true))
            start(context, RingExtras.PREVIEW_ID, a.soundUri, str(R.string.preview) + a.label.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty())
        }

        /** Stops ringing for a snooze; the alarm's settings and session are kept for the next ring. */
        fun stopForSnooze(context: Context) {
            ChallengeAudio.reset()
            context.stopService(Intent(context, AlarmService::class.java))
            RingState.clear(context)
            ringNextPending(context)
        }

        /** An alarm that went off during the ring that just ended rings now. */
        private fun ringNextPending(context: Context) {
            PendingRings.pop(context)?.let { (id, sound, label) -> start(context, id, sound, label) }
        }

        fun start(context: Context, alarmId: Long, soundUri: String? = null, label: String? = null) {
            val intent = Intent(context, AlarmService::class.java)
                .putExtra(EXTRA_ALARM_ID, alarmId)
                .putExtra(EXTRA_SOUND_URI, soundUri)
                .putExtra(EXTRA_LABEL, label)
            ContextCompat.startForegroundService(context, intent)
        }

        /** Stops sound, vibration and the service. Call only after the check is passed. */
        fun stop(context: Context) {
            ChallengeAudio.reset()
            // Preview and quick-alarm settings are only needed while ringing.
            RingState.current(context)?.let { id ->
                val extras = RingExtras.load(context, id)
                if (extras.preview || extras.quick) RingExtras.remove(context, id)
            }
            context.stopService(Intent(context, AlarmService::class.java))
            RingState.clear(context)
            ringNextPending(context)
        }
    }
}

/**
 * Alarms (or snoozes) that went off while another alarm was ringing. They ring one after
 * another as soon as the current ring is dismissed or snoozed. Device-protected storage, no
 * database: works before the first unlock.
 */
object PendingRings {
    private const val PREFS = "pending_rings"

    /** Older than this when its turn comes: dropped (like a missed alarm after a long power-off). */
    private const val MAX_WAIT_MS = 2 * 60 * 60 * 1000L

    fun add(context: Context, alarmId: Long, soundUri: String?, label: String?) {
        val o = org.json.JSONObject()
            .put("id", alarmId)
            .put("sound", soundUri ?: org.json.JSONObject.NULL)
            .put("label", label ?: org.json.JSONObject.NULL)
            .put("at", System.currentTimeMillis())
        // Keyed by alarm, so the same alarm waiting twice still rings once.
        DirectBoot.prefs(context, PREFS).edit { putString(alarmId.toString(), o.toString()) }
    }

    /** The alarm that has waited longest (removed from the queue), or null. */
    fun pop(context: Context): Triple<Long, String?, String?>? {
        val p = DirectBoot.prefs(context, PREFS)
        val now = System.currentTimeMillis()
        val all = p.all.mapNotNull { (k, v) -> (v as? String)?.let { runCatching { k to org.json.JSONObject(it) }.getOrNull() } }
        val stale = all.filter { (_, o) -> now - o.optLong("at") > MAX_WAIT_MS }.map { it.first }
        val next = (all - all.filter { it.first in stale }.toSet()).minByOrNull { it.second.optLong("at") }
        p.edit {
            stale.forEach { remove(it) }
            next?.let { remove(it.first) }
        }
        val o = next?.second ?: return null
        return Triple(o.getLong("id"), if (o.isNull("sound")) null else o.getString("sound"), if (o.isNull("label")) null else o.getString("label"))
    }
}
