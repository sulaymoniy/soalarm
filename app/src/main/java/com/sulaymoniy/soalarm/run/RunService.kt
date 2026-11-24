package com.sulaymoniy.soalarm.run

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
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.sulaymoniy.soalarm.MainActivity
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.SoAlarmApp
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
    val goalKm: Double = 0.0,
    val distanceM: Double = 0.0,
    val movingMs: Long = 0,
    val currentPace: Double? = null,
    val averagePace: Double? = null,
    val paused: Boolean = false,
    val autoPaused: Boolean = false,
    val route: List<RunTracker.Point> = emptyList(),
    val gpsAccuracyM: Float? = null,
    val splitsMs: List<Long> = emptyList(),
    /** Id of the saved run after "Stop" (0 until saved). */
    val savedRunId: Long = 0,
) {
    enum class Status { IDLE, WARMING, RUNNING, FINISHED }
}

/**
 * Foreground service for a run (visible notification; type location outdoors, health on the
 * treadmill). GPS or the step sensor run only while this service runs. Everything stays on
 * the phone.
 */
class RunService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var tracker: RunTracker? = null
    private var locationListener: LocationListener? = null
    private var stepListener: SensorEventListener? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var goalAnnounced = false
    private var startedAtWall = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this) { ttsReady = it == TextToSpeech.SUCCESS }.apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).build())
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_WARMUP -> warmUp()
            ACTION_START -> start(
                indoor = intent.getBooleanExtra(EXTRA_INDOOR, false),
                goalKm = intent.getDoubleExtra(EXTRA_GOAL_KM, 0.0),
                stride = intent.getDoubleExtra(EXTRA_STRIDE, RunTracker.DEFAULT_STRIDE_M),
            )
            ACTION_TOGGLE_PAUSE -> tracker?.let { it.manualPaused = !it.manualPaused; publish() }
            ACTION_STOP -> finish()
            else -> if (tracker == null && _state.value.status != RunUi.Status.WARMING) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun warmUp() {
        if (!goForeground(indoor = false)) return
        _state.value = RunUi(status = RunUi.Status.WARMING)
        listenGps()
    }

    private fun start(indoor: Boolean, goalKm: Double, stride: Double) {
        if (!goForeground(indoor)) return
        val t = RunTracker(indoor, stride)
        t.onKilometre = { km -> speak(RunTracker.announcement(km, t.movingMs, t.averagePaceSecPerKm())) }
        tracker = t
        goalAnnounced = false
        startedAtWall = System.currentTimeMillis()
        _state.value = RunUi(status = RunUi.Status.RUNNING, indoor = indoor, goalKm = goalKm)
        if (indoor) {
            stopGps()
            listenSteps()
        } else {
            listenGps()
        }
        scope.launch {
            while (isActive && tracker === t) {
                t.tick(SystemClock.elapsedRealtime())
                if (!goalAnnounced && goalKm > 0 && t.distanceM >= goalKm * 1000) {
                    goalAnnounced = true
                    speak("Goal reached. Well done.")
                }
                publish()
                delay(1000)
            }
        }
        scope.launch {
            while (isActive && tracker === t) {
                updateNotification()
                delay(5000)
            }
        }
    }

    private fun finish() {
        val t = tracker ?: run { stopEverything(); return }
        tracker = null
        stopGps()
        stopSteps()
        val ui = _state.value
        scope.launch {
            val id = RunRepository.save(applicationContext, t, startedAtWall, ui.goalKm)
            _state.value = ui.copy(status = RunUi.Status.FINISHED, savedRunId = id)
            stopEverything()
        }
    }

    private fun stopEverything() {
        stopGps()
        stopSteps()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun publish() {
        val t = tracker
        _state.value = if (t == null) _state.value else _state.value.copy(
            distanceM = t.distanceM,
            movingMs = t.movingMs,
            currentPace = t.currentPaceSecPerKm(),
            averagePace = t.averagePaceSecPerKm(),
            paused = t.paused,
            autoPaused = t.autoPaused,
            route = t.route.toList(),
            splitsMs = t.splitsMs.toList(),
        )
    }

    @SuppressLint("MissingPermission")
    private fun listenGps() {
        if (locationListener != null) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val lm = getSystemService(LocationManager::class.java)
        val l = LocationListener { loc ->
            _state.value = _state.value.copy(gpsAccuracyM = loc.accuracy)
            tracker?.onFix(loc.latitude, loc.longitude, loc.accuracy, SystemClock.elapsedRealtime())
        }
        runCatching { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, l, Looper.getMainLooper()) }
        locationListener = l
    }

    private fun stopGps() {
        locationListener?.let { getSystemService(LocationManager::class.java).removeUpdates(it) }
        locationListener = null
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

    private fun goForeground(indoor: Boolean): Boolean {
        val type = when {
            indoor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
            indoor -> 0
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            else -> 0
        }
        return try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type)
            true
        } catch (e: Exception) {
            stopSelf()
            false
        }
    }

    private fun notification(): Notification {
        val ui = _state.value
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).putExtra(EXTRA_OPEN_RUN, true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = if (ui.status == RunUi.Status.RUNNING) {
            "%.2f km · %s".format(ui.distanceM / 1000, RunTracker.formatDuration(ui.movingMs)) + if (ui.paused) " · paused" else ""
        } else {
            "Getting GPS ready…"
        }
        return NotificationCompat.Builder(this, SoAlarmApp.CHANNEL_RUN)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Run")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .build()
    }

    private fun updateNotification() {
        runCatching { NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification()) }
    }

    override fun onDestroy() {
        scope.cancel()
        stopGps()
        stopSteps()
        tts?.shutdown()
        if (_state.value.status != RunUi.Status.FINISHED) _state.value = RunUi()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 3001
        private const val ACTION_WARMUP = "run.warmup"
        private const val ACTION_START = "run.start"
        private const val ACTION_TOGGLE_PAUSE = "run.pause"
        private const val ACTION_STOP = "run.stop"
        private const val EXTRA_INDOOR = "indoor"
        private const val EXTRA_GOAL_KM = "goal_km"
        private const val EXTRA_STRIDE = "stride"
        const val EXTRA_OPEN_RUN = "open_run"

        private val _state = MutableStateFlow(RunUi())
        val state: StateFlow<RunUi> = _state.asStateFlow()

        /** Turn GPS on early (from the "Step outside" alarm) so the run starts with a fix. */
        fun warmUp(context: Context) = send(context, Intent(context, RunService::class.java).setAction(ACTION_WARMUP))

        fun start(context: Context, indoor: Boolean, goalKm: Double, strideM: Double) = send(
            context,
            Intent(context, RunService::class.java).setAction(ACTION_START)
                .putExtra(EXTRA_INDOOR, indoor).putExtra(EXTRA_GOAL_KM, goalKm).putExtra(EXTRA_STRIDE, strideM),
        )

        fun togglePause(context: Context) = context.startService(Intent(context, RunService::class.java).setAction(ACTION_TOGGLE_PAUSE))

        fun stop(context: Context) = context.startService(Intent(context, RunService::class.java).setAction(ACTION_STOP))

        /** Back to the setup screen after looking at a finished run. */
        fun reset() {
            if (_state.value.status == RunUi.Status.FINISHED) _state.value = RunUi()
        }

        private fun send(context: Context, intent: Intent) {
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }
    }
}
