package com.sulaymoniy.soalarm.ui

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * How far the phone is tilted from where the user first held it, -1..1 on each axis, as
 * State. Read it only in the draw/layer phase (graphicsLayer { }) so nothing recomposes
 * when it changes. Gravity (or the accelerometer) at the UI rate, low-pass filtered so it
 * glides instead of jittering; only while the screen is resumed, and off when [enabled] is
 * false (Simple list, "Remove animations").
 */
@Composable
fun rememberTilt(enabled: Boolean): State<Offset> {
    val context = LocalContext.current
    val tilt = remember { mutableStateOf(Offset.Zero) }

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
                // Low-pass filter (alpha 0.1): smooth, no hand-shake jitter.
                fx += ALPHA * (-gx - fx)
                fy += ALPHA * ((gy - baseY) - fy)
                tilt.value = Offset(fx.coerceIn(-1f, 1f), fy.coerceIn(-1f, 1f))
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onPauseOrDispose {
            sm.unregisterListener(listener)
            tilt.value = Offset.Zero
        }
    }
    return tilt
}

private const val ALPHA = 0.1f
