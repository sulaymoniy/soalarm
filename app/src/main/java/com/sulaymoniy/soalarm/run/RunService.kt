package com.sulaymoniy.soalarm.run

import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str
import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioAttributes
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.sulaymoniy.soalarm.MainActivity
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.SoAlarmApp
import com.sulaymoniy.soalarm.settings.Prefs
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Live run state for the Run screen. */
data class RunUi(
    val status: Status = Status.IDLE,
    val indoor: Boolean = false,
    val plan: RunPlan = RunPlan(),
    val distanceM: Double = 0.0,
    val movingMs: Long = 0,
    val currentPace: Double? = null,
    val averagePace: Double? = null,
    val paused: Boolean = false,
    val autoPaused: Boolean = false,
    val route: List<RunTracker.Point> = emptyList(),
    val gpsAccuracyM: Float? = null,
    val splitsMs: List<Long> = emptyList(),
    val interval: RunPlan.Interval? = null,
    val elevationGainM: Double = 0.0,
    /** Id of the saved run after "Stop" (0 until saved). */
    val savedRunId: Long = 0,
) {
    val goalKm: Double get() = if (plan.mode == RunMode.DISTANCE) plan.distanceKm else 0.0

    enum class Status { IDLE, WARMING, RUNNING, FINISHED }
}

/**
 * Foreground service for a run (visible notification with Pause/Stop on the lock screen;
 * type location outdoors, health on the treadmill). GPS or the step sensor run only while
 * this service runs. Everything stays on the phone.
 */
class RunService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var tracker: RunTracker? = null
    private var plan = RunPlan()
    private var locationListener: LocationListener? = null
    private var fusedCallback: LocationCallback? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var indoor = false
    private var lastGoodFixAt = -1L
    private var goodFixes = 0
    private var modeSince = 0L
    private var stride = RunTracker.DEFAULT_STRIDE_M
    private var stepListener: SensorEventListener? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var goalAnnounced = false
    private var startedAtWall = 0L
    private var nextVoiceAtM = 0.0
    private var lastIntervalFast: Boolean? = null
    private val elevation = ElevationGain()
    /** Climb from before a restart (ElevationGain starts again at 0). */
    private var elevationBase = 0.0
    private val elevationM get() = elevationBase + elevation.gainM
    private val altitudes = mutableListOf<Double>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this) { ok ->
            ttsReady = ok == TextToSpeech.SUCCESS
            // Speak in the app's language when the voice has it.
            if (ttsReady) runCatching { tts?.language = com.sulaymoniy.soalarm.i18n.L.locale }
        }.apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).build())
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_WARMUP -> warmUp()
            ACTION_START -> start(
                stride = intent.getDoubleExtra(EXTRA_STRIDE, RunTracker.DEFAULT_STRIDE_M),
                plan = RunPlan(
                    mode = RunMode.entries.getOrElse(intent.getIntExtra(EXTRA_MODE, 0)) { RunMode.FREE },
                    distanceKm = intent.getDoubleExtra(EXTRA_KM, 5.0),
                    minutes = intent.getIntExtra(EXTRA_MIN, 30),
                    paceSecPerKm = intent.getIntExtra(EXTRA_PACE, 360),
                    fastSec = intent.getIntExtra(EXTRA_FAST, 60),
                    easySec = intent.getIntExtra(EXTRA_EASY, 120),
                    reps = intent.getIntExtra(EXTRA_REPS, 6),
                ),
            )
            ACTION_TOGGLE_PAUSE -> tracker?.let { it.manualPaused = !it.manualPaused; publish(); updateNotification() }
            ACTION_STOP -> finish()
            // A restart (sticky, intent = null) or the app asking: continue a saved run.
            else -> if (tracker == null && !restore() && _state.value.status != RunUi.Status.WARMING) stopSelf()
        }
        return START_STICKY
    }

    /** Continues the run saved on the phone, if there is one. */
    private fun restore(): Boolean {
        val saved = ActiveRunStore.load(this) ?: return false
        if (saved.awayMs > STALE_MS) {
            // Gone for hours: keep what was recorded as a finished run instead of continuing.
            val t = RunTracker(saved.indoor, saved.strideM).apply { restore(saved.snapshot) }
            scope.launch {
                RunRepository.save(applicationContext, t, saved.startedAtWall, saved.plan, saved.elevationGainM, saved.altitudes, null)
                ActiveRunStore.clear(applicationContext)
                if (tracker == null) stopSelf()
            }
            return true
        }
        if (!goForeground()) return false
        val t = RunTracker(saved.indoor, saved.strideM).apply {
            autoPauseEnabled = Prefs.get(this@RunService).runAutoPause
            restore(saved.snapshot, saved.awayMs)
        }
        altitudes.clear()
        altitudes += saved.altitudes
        elevationBase = saved.elevationGainM
        begin(t, saved.indoor, saved.strideM, saved.plan, saved.startedAtWall, fresh = false)
        return true
    }

    private fun warmUp() {
        if (!goForeground()) return
        _state.value = RunUi(status = RunUi.Status.WARMING)
        listenGps()
    }

    private val trackMode get() = Prefs.get(this).runTrackMode

    /** Step counting is possible: a step sensor and (Android 10+) the activity permission. */
    private fun canSteps(): Boolean =
        getSystemService(SensorManager::class.java).getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED)

    private fun canGps(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun hadGoodFix(withinMs: Long) = lastGoodFixAt > 0 && SystemClock.elapsedRealtime() - lastGoodFixAt <= withinMs

    private fun start(stride: Double, plan: RunPlan) {
        if (!goForeground()) return
        // Auto: GPS when a good fix is already here (warmed up during the countdown), otherwise
        // steps until GPS turns good. Forced modes stay put.
        val indoor = when (trackMode) {
            TRACK_STEPS -> true
            TRACK_GPS -> false
            else -> if (!canSteps()) false else if (!canGps()) true else !hadGoodFix(10_000)
        }
        val t = RunTracker(indoor, stride).apply { autoPauseEnabled = Prefs.get(this@RunService).runAutoPause }
        altitudes.clear()
        elevationBase = 0.0
        begin(t, indoor, stride, plan, System.currentTimeMillis(), fresh = true)
    }

    /** Changes how the run is tracked, keeping everything counted so far. */
    private fun switchMode(t: RunTracker, toIndoor: Boolean) {
        if (t.indoor == toIndoor) return
        t.switchTo(toIndoor)
        indoor = toIndoor
        modeSince = SystemClock.elapsedRealtime()
        _state.value = _state.value.copy(indoor = toIndoor)
        publish()
        updateNotification()
    }

    private fun begin(t: RunTracker, indoor: Boolean, stride: Double, plan: RunPlan, startedAt: Long, fresh: Boolean) {
        val prefs = Prefs.get(this)
        tracker = t
        this.plan = plan
        this.indoor = indoor
        this.stride = stride
        goalAnnounced = !fresh && plan.goalReached(t.distanceM, t.movingMs)
        lastIntervalFast = null
        val every = prefs.runVoiceEveryM.toDouble()
        nextVoiceAtM = if (every > 0) (Math.floor(t.distanceM / every) + 1) * every else 0.0
        startedAtWall = startedAt
        holdWakeLock()
        modeSince = SystemClock.elapsedRealtime()
        _state.value = RunUi(status = RunUi.Status.RUNNING, indoor = indoor, plan = plan)
        publish()
        val mode = trackMode
        if (mode == TRACK_STEPS) stopGps() else listenGps()
        if (mode == TRACK_GPS) stopSteps() else listenSteps()
        if (fresh && plan.mode == RunMode.INTERVALS) speak(str(R.string.intervals_fast_first))
        scope.launch {
            while (isActive && tracker === t) {
                val now = SystemClock.elapsedRealtime()
                t.tick(now)
                // Auto: GPS lost for more than 30 s -> count steps until it's good again.
                if (trackMode == TRACK_AUTO && !t.indoor && canSteps() && now - maxOf(lastGoodFixAt, modeSince) > GPS_LOST_MS) switchMode(t, true)
                voiceUpdates(t, prefs)
                publish()
                delay(1000)
            }
        }
        scope.launch {
            while (isActive && tracker === t) {
                updateNotification()
                delay(3000)
            }
        }
        scope.launch {
            while (isActive && tracker === t) {
                saveActive(t)
                delay(10_000)
            }
        }
    }

    private fun saveActive(t: RunTracker) {
        val snap = t.snapshot()
        val alts = altitudes.toList()
        val gain = elevationM
        scope.launch(Dispatchers.IO) { ActiveRunStore.save(applicationContext, t.indoor, stride, plan, startedAtWall, gain, alts, snap) }
    }

    /** Keeps the CPU awake (screen may be off) from start to finish, at most 6 hours. */
    private fun holdWakeLock() {
        if (wakeLock?.isHeld == true) return
        wakeLock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SoAlarm:run").apply {
            setReferenceCounted(false)
            acquire(6 * 60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    /** Spoken updates every 0.5/1 km (or off), plus goal and interval cues. */
    private fun voiceUpdates(t: RunTracker, prefs: Prefs) {
        val every = prefs.runVoiceEveryM
        if (every > 0 && t.distanceM >= nextVoiceAtM) {
            nextVoiceAtM += every
            val miles = prefs.runMiles
            val parts = buildList {
                if (prefs.runVoiceDistance) {
                    val d = if (miles) t.distanceM / RunUnits.M_PER_MILE else t.distanceM / 1000
                    // Whole numbers count normally; "2.5" takes the form used for a few (ru: "километра").
                    val whole = d % 1.0 < 0.05
                    add(plural(if (miles) R.plurals.pl_miles else R.plurals.pl_kilometres, if (whole) d.toInt() else 2, if (whole) d.toInt().toString() else "%.1f".format(d)))
                }
                if (prefs.runVoiceTime) {
                    val s = t.movingMs / 1000
                    add((if (s >= 3600) plural(R.plurals.pl_hours, (s / 3600).toInt(), s / 3600) + " " else "") + plural(R.plurals.pl_minutes_and, (s / 60 % 60).toInt(), s / 60 % 60, s % 60))
                }
                if (prefs.runVoicePace) {
                    t.averagePaceSecPerKm()?.let { p ->
                        val v = if (miles) p * RunUnits.M_PER_MILE / 1000 else p
                        add(str(if (miles) R.string.pace_x_minutes_x_per_mile else R.string.pace_x_minutes_x_per_kilometre, (v / 60).toInt(), (v % 60).toInt()).trimEnd('.'))
                    }
                }
                if (plan.mode == RunMode.PACE) add(str(R.string.target_x, RunTracker.formatPace(plan.paceSecPerKm.toDouble())))
            }
            if (parts.isNotEmpty()) speak(parts.joinToString(". ") + ".")
        }
        if (plan.mode == RunMode.INTERVALS) {
            val i = plan.intervalAt(t.movingMs)
            if (!i.finished && i.fast != lastIntervalFast) {
                if (lastIntervalFast != null) speak(if (i.fast) str(R.string.fast) else str(R.string.easy))
                lastIntervalFast = i.fast
            }
        }
        if (!goalAnnounced && plan.goalReached(t.distanceM, t.movingMs)) {
            goalAnnounced = true
            speak(str(R.string.goal_reached_well_done))
        }
    }

    private fun finish() {
        val t = tracker ?: run { stopEverything(); return }
        tracker = null
        stopGps()
        stopSteps()
        t.flush()
        publishFrom(t)
        val ui = _state.value
        val shoe = Prefs.get(this).activeShoeId.takeIf { it > 0 }
        scope.launch {
            val id = RunRepository.save(applicationContext, t, startedAtWall, plan, elevationM, altitudes.toList(), shoe)
            ActiveRunStore.clear(applicationContext)
            _state.value = ui.copy(status = RunUi.Status.FINISHED, savedRunId = id)
            stopEverything()
        }
    }

    private fun stopEverything() {
        stopGps()
        stopSteps()
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun publish() {
        tracker?.let(::publishFrom)
    }

    private fun publishFrom(t: RunTracker) {
        _state.value = _state.value.copy(
            distanceM = t.distanceM,
            movingMs = t.movingMs,
            currentPace = t.currentPaceSecPerKm(),
            averagePace = t.averagePaceSecPerKm(),
            paused = t.paused,
            autoPaused = t.autoPaused,
            route = t.route.toList(),
            splitsMs = t.splitsMs.toList(),
            interval = if (plan.mode == RunMode.INTERVALS) plan.intervalAt(t.movingMs) else null,
            elevationGainM = elevationM,
        )
    }

    private fun onLocation(loc: android.location.Location) {
        _state.value = _state.value.copy(gpsAccuracyM = loc.accuracy)
        if (loc.accuracy <= GOOD_FIX_M) {
            lastGoodFixAt = SystemClock.elapsedRealtime()
            goodFixes++
        } else {
            goodFixes = 0
        }
        // Auto: a few good fixes in a row while counting steps -> follow GPS from here.
        tracker?.let { t -> if (trackMode == TRACK_AUTO && t.indoor && goodFixes >= 3) switchMode(t, false) }
        // The fix's own time, so late deliveries don't distort speed.
        val time = loc.elapsedRealtimeNanos / 1_000_000
        val speed = if (loc.hasSpeed()) loc.speed.toDouble() else null
        val used = tracker?.takeIf { !it.indoor }?.onFix(loc.latitude, loc.longitude, loc.accuracy, time, speed) == true
        if (used) {
            val alt = if (loc.hasAltitude()) loc.altitude else Double.NaN
            altitudes += alt
            if (!alt.isNaN()) elevation.onAltitude(alt)
        }
    }

    /** Fused location (high accuracy, 1 s, no batching); plain GPS when Play services are missing. */
    @SuppressLint("MissingPermission")
    private fun listenGps() {
        if (locationListener != null || fusedCallback != null) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val play = runCatching { GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(this) == ConnectionResult.SUCCESS }.getOrDefault(false)
        if (play) {
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
                .setMinUpdateIntervalMillis(1000L)
                .setWaitForAccurateLocation(true)
                .setMaxUpdateDelayMillis(0L)
                .build()
            val cb = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    result.locations.forEach(::onLocation)
                }
            }
            val ok = runCatching {
                LocationServices.getFusedLocationProviderClient(this).requestLocationUpdates(request, cb, Looper.getMainLooper())
            }.isSuccess
            if (ok) {
                fusedCallback = cb
                return
            }
        }
        val lm = getSystemService(LocationManager::class.java)
        val l = LocationListener { onLocation(it) }
        runCatching { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, l, Looper.getMainLooper()) }
        locationListener = l
    }

    private fun stopGps() {
        locationListener?.let { getSystemService(LocationManager::class.java).removeUpdates(it) }
        locationListener = null
        fusedCallback?.let { cb -> runCatching { LocationServices.getFusedLocationProviderClient(this).removeLocationUpdates(cb) } }
        fusedCallback = null
    }

    private fun listenSteps() {
        val sm = getSystemService(SensorManager::class.java)
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) ?: return
        val l = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                tracker?.onStep(SystemClock.elapsedRealtime())
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        stepListener = l
    }

    private fun stopSteps() {
        stepListener?.let { getSystemService(SensorManager::class.java).unregisterListener(it) }
        stepListener = null
    }

    private fun speak(text: String) {
        if (ttsReady) tts?.speak(text, TextToSpeech.QUEUE_ADD, null, text)
    }

    /** Location and/or health type, for whatever this run may use. */
    private fun goForeground(): Boolean {
        var type = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && canGps()) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && canSteps()) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        return try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type)
            true
        } catch (e: Exception) {
            stopSelf()
            false
        }
    }

    /** The run on the lock screen: distance and time, with Pause/Resume and Stop. */
    private fun notification(): Notification {
        val ui = _state.value
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).putExtra(EXTRA_OPEN_RUN, true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(this, SoAlarmApp.CHANNEL_RUN)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(str(R.string.run))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
        if (ui.status == RunUi.Status.RUNNING) {
            val miles = runCatching { Prefs.get(this).runMiles }.getOrDefault(false)
            val pace = ui.averagePace?.let { RunUnits.pace(it, miles) } ?: "–:––"
            builder.setContentTitle(RunUnits.distance(ui.distanceM, miles) + " · " + RunTracker.formatDuration(ui.movingMs) + " · " + pace)
            builder.setContentText(if (ui.paused) str(R.string.paused) else str(R.string.running))
            builder.setShowWhen(false)
            builder.addAction(0, if (ui.paused) str(R.string.resume) else str(R.string.pause), action(ACTION_TOGGLE_PAUSE, 10))
            builder.addAction(0, str(R.string.stop), action(ACTION_STOP, 11))
        } else {
            builder.setContentText(str(R.string.getting_gps_ready))
        }
        return builder.build()
    }

    private fun action(name: String, code: Int): PendingIntent = PendingIntent.getService(
        this, code, Intent(this, RunService::class.java).setAction(name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun updateNotification() {
        runCatching { NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification()) }
    }

    override fun onDestroy() {
        // Save one last time: if the system killed us, the restart continues from here.
        tracker?.let { t -> ActiveRunStore.save(applicationContext, t.indoor, stride, plan, startedAtWall, elevationM, altitudes.toList(), t.snapshot()) }
        scope.cancel()
        stopGps()
        stopSteps()
        releaseWakeLock()
        tts?.shutdown()
        if (_state.value.status != RunUi.Status.FINISHED) _state.value = RunUi()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 3001
        private const val STALE_MS = 6 * 60 * 60 * 1000L
        private const val ACTION_WARMUP = "run.warmup"
        private const val ACTION_START = "run.start"
        private const val ACTION_TOGGLE_PAUSE = "run.pause"
        private const val ACTION_STOP = "run.stop"
        const val TRACK_AUTO = "AUTO"
        const val TRACK_GPS = "GPS"
        const val TRACK_STEPS = "STEPS"
        private const val GOOD_FIX_M = 25f
        private const val GPS_LOST_MS = 30_000L
        private const val EXTRA_STRIDE = "stride"
        private const val EXTRA_MODE = "mode"
        private const val EXTRA_KM = "km"
        private const val EXTRA_MIN = "min"
        private const val EXTRA_PACE = "pace"
        private const val EXTRA_FAST = "fast"
        private const val EXTRA_EASY = "easy"
        private const val EXTRA_REPS = "reps"
        const val EXTRA_OPEN_RUN = "open_run"

        private val _state = MutableStateFlow(RunUi())
        val state: StateFlow<RunUi> = _state.asStateFlow()

        /** Turn GPS on early (from the "Step outside" alarm) so the run starts with a fix. */
        fun warmUp(context: Context) = send(context, Intent(context, RunService::class.java).setAction(ACTION_WARMUP))

        fun start(context: Context, strideM: Double, plan: RunPlan) = send(
            context,
            Intent(context, RunService::class.java).setAction(ACTION_START)
                .putExtra(EXTRA_STRIDE, strideM)
                .putExtra(EXTRA_MODE, plan.mode.ordinal).putExtra(EXTRA_KM, plan.distanceKm).putExtra(EXTRA_MIN, plan.minutes)
                .putExtra(EXTRA_PACE, plan.paceSecPerKm).putExtra(EXTRA_FAST, plan.fastSec).putExtra(EXTRA_EASY, plan.easySec)
                .putExtra(EXTRA_REPS, plan.reps),
        )

        /** Continue a run that was saved but whose service is gone (e.g. killed). */
        fun resumeIfSaved(context: Context) {
            if (_state.value.status == RunUi.Status.IDLE && ActiveRunStore.exists(context)) {
                send(context, Intent(context, RunService::class.java))
            }
        }

        fun togglePause(context: Context) = context.startService(Intent(context, RunService::class.java).setAction(ACTION_TOGGLE_PAUSE))

        fun stop(context: Context) = context.startService(Intent(context, RunService::class.java).setAction(ACTION_STOP))

        /** Back to the Run home after looking at a finished run. */
        fun reset() {
            if (_state.value.status == RunUi.Status.FINISHED) _state.value = RunUi()
        }

        private fun send(context: Context, intent: Intent) {
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }
    }
}
