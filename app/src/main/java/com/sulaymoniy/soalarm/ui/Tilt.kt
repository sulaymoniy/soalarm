package com.sulaymoniy.soalarm.ui

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlin.math.abs

/**
 * How far the phone is tilted from where the user first held it, about -1..1 on each axis.
 * Reads gravity (or the accelerometer) at the slow "normal" rate, only while the screen is
 * resumed, and not at all when [enabled] is false (Simple list, "Remove animations").
 */
@Composable
fun rememberTilt(enabled: Boolean): Offset {
    val context = LocalContext.current
    var x by remember { mutableFloatStateOf(0f) }
    var y by remember { mutableFloatStateOf(0f) }

    LifecycleResumeEffect(enabled) {
        val sm = context.getSystemService(SensorManager::class.java)
        val sensor = if (enabled) sm.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null
        var baseY = Float.NaN
        var fx = 0f
        var fy = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val gx = event.values[0] / SensorManager.GRAVITY_EARTH
                val gy = event.values[1] / SensorManager.GRAVITY_EARTH
                if (baseY.isNaN()) baseY = gy
                // Low-pass filter against hand shake.
                fx += 0.2f * (-gx - fx)
                fy += 0.2f * ((gy - baseY) - fy)
                // Only publish noticeable changes, so the list isn't redrawn for noise.
                if (abs(fx - x) > 0.03f) x = fx.coerceIn(-1f, 1f)
                if (abs(fy - y) > 0.03f) y = fy.coerceIn(-1f, 1f)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) }
        onPauseOrDispose {
            sm.unregisterListener(listener)
            x = 0f
            y = 0f
        }
    }

    val sx by animateFloatAsState(if (enabled) x else 0f, spring(stiffness = Spring.StiffnessVeryLow), label = "tiltX")
    val sy by animateFloatAsState(if (enabled) y else 0f, spring(stiffness = Spring.StiffnessVeryLow), label = "tiltY")
    return Offset(sx, sy)
}
