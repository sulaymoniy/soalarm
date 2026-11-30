package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.sulaymoniy.soalarm.alarm.RingExtras
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.run.RunStartChecker
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * "Step outside": walk 50 m from where you are. GPS checks the straight-line distance.
 * No good fix within 3 minutes (or no location permission) → a 60-step challenge instead;
 * if steps can't be counted either → math (the usual fallback). Never traps the user.
 */
object RunStartChallenge : ChallengeKind {
    override val type = Challenge.RUN_START
    override val title = str(R.string.step_outside)
    /** Location for the 50 m check; activity recognition for the step fallback (Android 10+). */
    override val permissions: List<String>
        get() = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION) +
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) listOf(Manifest.permission.ACTIVITY_RECOGNITION) else emptyList()

    /** One short line: where it works and what happens without GPS. */
    val HOW_IT_WORKS: String get() = str(R.string.tip_gps)

    const val GPS_WAIT_MS = 3 * 60 * 1000L
    const val FALLBACK_STEPS = 60

    override fun unavailableReason(context: Context): String? =
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS)) str(R.string.this_phone_has_no_gps) else null

    override fun note(context: Context) = HOW_IT_WORKS

    private enum class Mode { GPS, STEPS }

    @SuppressLint("MissingPermission")
    @Composable
    override fun Screen(extras: RingExtras, testMode: Boolean, onPassed: () -> Unit, onCantDo: () -> Unit) {
        val context = LocalContext.current
        val locationAllowed = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        var mode by rememberSaveable { mutableStateOf(if (locationAllowed) Mode.GPS else Mode.STEPS) }
        val checker = remember { RunStartChecker() }
        var distance by remember { mutableDoubleStateOf(0.0) }
        var accuracy by remember { mutableStateOf<Float?>(null) }
        var hasStart by remember { mutableStateOf(false) }
        var steps by remember { mutableIntStateOf(0) }
        val currentOnPassed by rememberUpdatedState(onPassed)
        val currentOnCantDo by rememberUpdatedState(onCantDo)

        if (mode == Mode.GPS) {
            DisposableEffect(Unit) {
                val lm = context.getSystemService(LocationManager::class.java)
                val listener = LocationListener { loc ->
                    checker.onFix(loc.latitude, loc.longitude, loc.accuracy)
                    // Grace timer: distance increasing is activity.
                    if (checker.distanceM > distance + 1.0) com.sulaymoniy.soalarm.alarm.RingFlow.activity()
                    com.sulaymoniy.soalarm.stats.Attempts.probe("gpsAccM", loc.accuracy)
                    com.sulaymoniy.soalarm.stats.Attempts.probe("distM", checker.distanceM.toFloat())
                    distance = checker.distanceM
                    accuracy = loc.accuracy
                    hasStart = checker.start != null
                    if (checker.done) currentOnPassed()
                }
                runCatching { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper()) }
                    .onFailure { mode = Mode.STEPS }
                onDispose { lm.removeUpdates(listener) }
            }
            // No accurate start within 3 minutes → step challenge.
            LaunchedEffect(Unit) {
                val started = SystemClock.elapsedRealtime()
                while (SystemClock.elapsedRealtime() - started < GPS_WAIT_MS) delay(1000)
                if (!hasStart) mode = Mode.STEPS
            }
        } else {
            DisposableEffect(Unit) {
                val sm = context.getSystemService(SensorManager::class.java)
                val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
                val stepsAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        steps++
                        // Grace timer: a step is activity.
                        com.sulaymoniy.soalarm.alarm.RingFlow.activity()
                        if (steps >= FALLBACK_STEPS) currentOnPassed()
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                if (sensor == null || !stepsAllowed) {
                    currentOnCantDo() // the math fallback
                } else {
                    sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
                }
                onDispose { sm.unregisterListener(listener) }
            }
        }

        val debug = if (testMode) {
            String.format(Locale.US, "mode %s  start %b  dist %.1f m  acc %s", mode, hasStart, distance, accuracy?.let { "%.0f m".format(Locale.US, it) } ?: "—")
        } else {
            null
        }

        ChallengeScaffold(title = str(R.string.step_outside), debug = debug, onCantDo = onCantDo) {
            when (mode) {
                Mode.GPS -> {
                    val progress = (distance / RunStartChecker.TARGET_M).toFloat().coerceIn(0f, 1f)
                    ProgressRing(progress) {
                        if (!hasStart) {
                            Text(str(R.string.finding_gps), style = MaterialTheme.typography.titleLarge)
                        } else {
                            Text(com.sulaymoniy.soalarm.i18n.str(R.string.unit_m, distance.toInt()), fontSize = 56.sp, fontWeight = FontWeight.Black)
                            Text(str(R.string.of_x_m, RunStartChecker.TARGET_M.toInt()), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Text(
                        accuracy?.let { str(R.string.gps_accuracy_x_m, it.toInt()) + if (it > RunStartChecker.MAX_ACCURACY_M) str(R.string.waiting_for_better) else "" }
                            ?: str(R.string.waiting_for_a_gps_signal),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Mode.STEPS -> {
                    ProgressRing(steps / FALLBACK_STEPS.toFloat()) {
                        Text("$steps", fontSize = 56.sp, fontWeight = FontWeight.Black)
                        Text(plural(R.plurals.pl_of_steps, FALLBACK_STEPS, FALLBACK_STEPS), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(str(R.string.no_good_gps_signal_so_walk, FALLBACK_STEPS), textAlign = TextAlign.Center)
                }
            }
            Text(HOW_IT_WORKS, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }

    @Composable
    private fun ProgressRing(progress: Float, content: @Composable () -> Unit) {
        val track = MaterialTheme.colorScheme.surfaceVariant
        val fill = MaterialTheme.colorScheme.primary
        Box(
            Modifier.size(220.dp).semantics { contentDescription = str(R.string.x_percent_done, (progress * 100).toInt()) },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(220.dp)) {
                val stroke = 16.dp.toPx()
                val inset = stroke / 2
                val arc = Size(size.width - stroke, size.height - stroke)
                drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
                drawArc(fill, -90f, 360f * progress, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
        }
    }
}
