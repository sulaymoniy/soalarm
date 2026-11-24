package com.sulaymoniy.soalarm.ring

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
    override val title = "Stairs"

    /** Levels Easy → Holy moly, in stair steps. */
    val LEVELS = listOf(10 to "Easy", 15 to "Medium", 20 to "Hard", 25 to "Very hard", 30 to "Holy moly")

    override val permissions: List<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) listOf(Manifest.permission.ACTIVITY_RECOGNITION) else emptyList()

    override fun unavailableReason(context: Context): String? =
        if (sensors(context).getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) == null) "This phone has no step sensor." else null

    override fun note(context: Context): String? =
        if (!hasBarometer(context)) "Less precise on this phone (no barometer, so only steps are counted)." else null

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
                        Sensor.TYPE_STEP_DETECTOR -> tracker.onStep()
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
        ChallengeScaffold(title = "Stairs: $target up, $target down", debug = debug, onCantDo = onCantDo) {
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
                    modifier = Modifier.semantics { contentDescription = if (goingUp) "Going up" else "Going down" },
                )
                WaterColumn(waterLevel)
            }
            Text(
                if (goingUp) "Walk up $target steps" else "Now come back down",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text("${tracker.steps} / ${tracker.stepsNeeded}", fontSize = 56.sp, fontWeight = FontWeight.Bold)
            Text("steps", style = MaterialTheme.typography.labelLarge)
            LinearProgressIndicator(
                progress = { (tracker.steps.toFloat() / tracker.stepsNeeded).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            if (tracker.hasBarometer) {
                val trend = when (tracker.direction) {
                    1 -> "You're going up ↑"
                    -1 -> "You're going down ↓"
                    else -> if (tracker.calibrated) "Level" else "Calibrating… stand still for 2 s"
                }
                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text(trend, style = MaterialTheme.typography.bodyLarge)
                }
                if (tracker.steps >= tracker.stepsNeeded && !tracker.done) {
                    Text(
                        if (goingUp) "Keep climbing: the height change isn't enough yet." else "Go all the way back down.",
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
