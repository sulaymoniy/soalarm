package com.sulaymoniy.soalarm.sleep

import com.sulaymoniy.soalarm.i18n.str
import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.SleepClassifyEvent
import com.google.android.gms.location.SleepSegmentEvent
import com.google.android.gms.location.SleepSegmentRequest
import com.sulaymoniy.soalarm.MainActivity
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.SoAlarmApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * A night of sleep tracking, in a foreground service with a visible notification.
 * - Google Sleep API (sleep segments and classify events) for when you sleep and how still.
 * - While charging only: the accelerometer at a low, batched rate to sense bed movement.
 * Sensors run only during the session. Nothing leaves the phone.
 */
class SleepService : Service() {
    private var moveListener: SensorEventListener? = null
    private var chargingReceiver: BroadcastReceiver? = null
    private var sleepApiIntent: PendingIntent? = null

    // Movement counting for the current minute.
    private var minuteStart = 0L
    private var movesThisMinute = 0
    private var lastMagnitude = Float.NaN

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                SleepStore.finish(this)
                stopTracking()
                return START_NOT_STICKY
            }
            else -> {
                if (!SleepStore.isActive(this)) SleepStore.start(this)
                if (!goForeground()) return START_NOT_STICKY
                _active.value = true
                startSleepApi()
                watchCharging()
                onStartExtras(intent)
            }
        }
        return START_STICKY
    }

    /** Hook for later features (sounds, smart wake) to start with the session. */
    private fun onStartExtras(intent: Intent?) {
        if (!micBlocked) extraStarters.forEach { it(this, intent) }
    }

    /** True when the microphone couldn't be used for this run of the service. */
    private var micBlocked = false

    private fun goForeground(): Boolean {
        var type = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wantsMicrophone(this)) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        return try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type)
            true
        } catch (e: Exception) {
            // Restarted from the background (Android 14+ forbids the microphone type then):
            // keep tracking sleep without the night sounds diary.
            micBlocked = true
            try {
                val noMic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH else 0
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), noMic)
                true
            } catch (e2: Exception) {
                stopSelf()
                false
            }
        }
    }

    private fun notification(): Notification {
        val open = PendingIntent.getActivity(
            this, 1,
            Intent(this, MainActivity::class.java).putExtra(EXTRA_OPEN_SLEEP, true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val up = PendingIntent.getService(
            this, 2, Intent(this, SleepService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, SoAlarmApp.CHANNEL_RUN)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(str(R.string.good_night))
            .setContentText(str(R.string.sleep_tracking_is_on_it_ends))
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(0, str(R.string.i_m_up), up)
            .build()
    }

    @SuppressLint("MissingPermission")
    private fun startSleepApi() {
        if (sleepApiIntent != null || !hasActivityPermission(this)) return
        val pi = PendingIntent.getBroadcast(
            this, 0, Intent(this, SleepApiReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        runCatching {
            ActivityRecognition.getClient(this).requestSleepSegmentUpdates(pi, SleepSegmentRequest.getDefaultSleepSegmentRequest())
        }
        sleepApiIntent = pi
    }

    private fun watchCharging() {
        if (chargingReceiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = updateMovementSensing()
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        ContextCompat.registerReceiver(this, r, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        chargingReceiver = r
        updateMovementSensing()
    }

    private fun isCharging(): Boolean {
        val status = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        return status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    }

    /** Accelerometer on only while charging (light sampling, batched so the CPU can sleep). */
    private fun updateMovementSensing() {
        val sm = getSystemService(SensorManager::class.java)
        if (isCharging()) {
            if (moveListener != null) return
            val sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
            val l = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) = onMovementSample(event)
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_NORMAL, MAX_BATCH_US)
            moveListener = l
        } else {
            moveListener?.let { sm.unregisterListener(it) }
            moveListener = null
        }
    }

    private fun onMovementSample(event: SensorEvent) {
        val (x, y, z) = event.values
        val magnitude = sqrt(x * x + y * y + z * z)
        val t = System.currentTimeMillis()
        if (!lastMagnitude.isNaN() && abs(magnitude - lastMagnitude) > MOVE_THRESHOLD) movesThisMinute++
        lastMagnitude = magnitude
        if (minuteStart == 0L) minuteStart = t
        if (t - minuteStart >= 60_000) {
            // ~0 moves = still, 20+ moves in a minute = very restless.
            SleepStore.recordRestlessness(this, t, (movesThisMinute * 5).coerceAtMost(100))
            movesThisMinute = 0
            minuteStart = t
        }
    }

    private fun stopTracking() {
        moveListener?.let { getSystemService(SensorManager::class.java).unregisterListener(it) }
        moveListener = null
        chargingReceiver?.let { runCatching { unregisterReceiver(it) } }
        chargingReceiver = null
        sleepApiIntent?.let(::removeSleepApi)
        sleepApiIntent = null
        extraStoppers.forEach { it(this) }
        _active.value = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    @SuppressLint("MissingPermission")
    private fun removeSleepApi(pi: PendingIntent) {
        if (hasActivityPermission(this)) runCatching { ActivityRecognition.getClient(this).removeSleepSegmentUpdates(pi) }
    }

    override fun onDestroy() {
        moveListener?.let { getSystemService(SensorManager::class.java).unregisterListener(it) }
        chargingReceiver?.let { runCatching { unregisterReceiver(it) } }
        _active.value = SleepStore.isActive(this)
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 4001
        private const val ACTION_STOP = "sleep.stop"
        const val EXTRA_OPEN_SLEEP = "open_sleep"
        private const val MOVE_THRESHOLD = 0.35f
        private const val MAX_BATCH_US = 60_000_000

        private val _active = MutableStateFlow(false)
        val active: StateFlow<Boolean> = _active.asStateFlow()

        /** Later features plug in here (night sounds, smart wake). */
        internal val extraStarters = mutableListOf<(SleepService, Intent?) -> Unit>()
        internal val extraStoppers = mutableListOf<(SleepService) -> Unit>()

        /** Microphone type is only claimed when the night sounds diary is on and allowed. */
        var wantsMicrophone: (Context) -> Boolean = { false }

        fun hasActivityPermission(context: Context) =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

        /** "Good night": start the session. Call while the app is in the foreground. */
        fun start(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, SleepService::class.java)) }
            _active.value = true
        }

        /** "I'm up", or the alarm was dismissed: end the session. */
        fun stop(context: Context) {
            if (!SleepStore.isActive(context)) return
            runCatching { context.startService(Intent(context, SleepService::class.java).setAction(ACTION_STOP)) }
                .onFailure { SleepStore.finish(context) }
            _active.value = false
        }

        fun refresh(context: Context) {
            _active.value = SleepStore.isActive(context)
        }
    }
}

/** Receives Sleep API data and turns it into restlessness and asleep time. */
class SleepApiReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (SleepClassifyEvent.hasEvents(intent)) {
            SleepClassifyEvent.extractEvents(intent).forEach { e ->
                // confidence = how likely asleep (0..100); motion 1..6. Turn into restlessness 0..100.
                val restless = ((100 - e.confidence) * 0.6 + (e.motion - 1).coerceAtLeast(0) * 10).toInt()
                SleepStore.recordRestlessness(context, e.timestampMillis, restless)
            }
        }
        if (SleepSegmentEvent.hasEvents(intent)) {
            SleepSegmentEvent.extractEvents(intent)
                .filter { it.status == SleepSegmentEvent.STATUS_SUCCESSFUL }
                .forEach { SleepStore.addSleepSegment(context, it.startTimeMillis, it.endTimeMillis) }
        }
    }
}
