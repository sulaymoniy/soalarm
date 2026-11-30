package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str
import android.Manifest
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.alarm.RingExtras
import com.sulaymoniy.soalarm.data.Challenge
import java.util.Locale

/** Walk up a flight of stairs and back down. Step detector + barometer. */
object StairsChallenge : ChallengeKind {
    override val type = Challenge.STAIRS
    override val title = str(R.string.stairs)

    /** Levels Easy → Holy moly, in stair steps. */
    val LEVELS = listOf(10 to str(R.string.easy), 15 to str(R.string.medium), 20 to str(R.string.hard), 25 to str(R.string.very_hard), 30 to str(R.string.holy_moly))

    override val permissions: List<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) listOf(Manifest.permission.ACTIVITY_RECOGNITION) else emptyList()

    override fun unavailableReason(context: Context): String? =
        if (sensors(context).getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) == null) str(R.string.this_phone_has_no_step_sensor) else null

    override fun note(context: Context): String? =
        if (!hasBarometer(context)) str(R.string.less_precise_on_this_phone_no) else null

    fun hasBarometer(context: Context) = sensors(context).getDefaultSensor(Sensor.TYPE_PRESSURE) != null

    private fun sensors(context: Context) = context.getSystemService(SensorManager::class.java)

    @Composable
    override fun Screen(extras: RingExtras, testMode: Boolean, onPassed: () -> Unit, onCantDo: () -> Unit) {
        val context = LocalContext.current
        val target = extras.stairsSteps.coerceIn(5, 50)
        val tracker = remember { StairsTracker(target, hasBarometer(context)) }
        // Bumped on every sensor event so Compose re-reads the tracker.
        var tick by remember { mutableIntStateOf(0) }
        var lastHPa by remember { mutableStateOf(Double.NaN) }
        val currentOnPassed by rememberUpdatedState(onPassed)

        DisposableEffect(Unit) {
            val sm = sensors(context)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    when (event.sensor.type) {
                        Sensor.TYPE_STEP_DETECTOR -> {
                            tracker.onStep()
                            // Grace timer: a step is activity.
                            com.sulaymoniy.soalarm.alarm.RingFlow.activity()
                            com.sulaymoniy.soalarm.stats.Attempts.probe("steps", tracker.steps.toFloat()); com.sulaymoniy.soalarm.stats.Attempts.probe("heightM", tracker.heightM.toFloat())
                        }
                        Sensor.TYPE_PRESSURE -> {
                            lastHPa = event.values[0].toDouble()
                            tracker.onPressure(lastHPa, SystemClock.elapsedRealtime())
                        }
                    }
                    tick++
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_FASTEST) }
            sm.getDefaultSensor(Sensor.TYPE_PRESSURE)?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
            onDispose { sm.unregisterListener(listener) }
        }

        LaunchedEffect(tick) { if (tracker.done) currentOnPassed() }

        check(tick >= 0) // reading the counter makes the UI below refresh on every sensor event
        val goingUp = tracker.phase == StairsTracker.Phase.UP
        val debug = if (testMode) {
            String.format(
                Locale.US,
                "steps %d/%d  phase %s\nhPa %.3f  h %.2f m  peak %.2f m\nexpected %.2f m  return ±%.2f m  calibrated %b  baro %b",
                tracker.steps, tracker.stepsNeeded, tracker.phase, lastHPa, tracker.heightM, tracker.peakM,
                tracker.expectedHeightM, tracker.returnToleranceM(), tracker.calibrated, tracker.hasBarometer,
            )
        } else {
            null
        }
        ChallengeScaffold(title = str(R.string.stairs_x_up_x_down, target, target), debug = debug, onCantDo = onCantDo) {
            // Water rises on the way up and falls on the way down.
            val waterLevel = when {
                tracker.hasBarometer && tracker.calibrated -> (tracker.heightM / tracker.expectedHeightM).toFloat()
                goingUp -> tracker.steps / target.toFloat()
                else -> (tracker.stepsNeeded - tracker.steps) / target.toFloat()
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Text(
                    if (goingUp) "↑" else "↓",
                    fontSize = 120.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { contentDescription = if (goingUp) str(R.string.going_up) else str(R.string.going_down) },
                )
                WaterColumn(waterLevel)
            }
            Text(
                if (goingUp) plural(R.plurals.pl_walk_up_steps, target, target) else str(R.string.now_come_back_down),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text("${tracker.steps} / ${tracker.stepsNeeded}", fontSize = 56.sp, fontWeight = FontWeight.Bold)
            Text(plural(R.plurals.pl_step_word, tracker.stepsNeeded), style = MaterialTheme.typography.labelLarge)
            LinearProgressIndicator(
                progress = { (tracker.steps.toFloat() / tracker.stepsNeeded).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            if (tracker.hasBarometer) {
                val trend = when (tracker.direction) {
                    1 -> str(R.string.you_re_going_up)
                    -1 -> str(R.string.you_re_going_down)
                    else -> if (tracker.calibrated) str(R.string.level) else str(R.string.calibrating_stand_still_for_2_s)
                }
                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text(trend, style = MaterialTheme.typography.bodyLarge)
                }
                if (tracker.steps >= tracker.stepsNeeded && !tracker.done) {
                    Text(
                        if (goingUp) str(R.string.keep_climbing_the_height_change_isn) else str(R.string.go_all_the_way_back_down),
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
