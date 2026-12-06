package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

/** After this long, "Can't find it?" switches to hard math so nobody is ever trapped. */
const val SCAN_FALLBACK_MS = 3 * 60 * 1000L

/**
 * Stop the alarm by scanning the code registered in the editor. A different code shows a
 * hint. Without a camera (no permission, broken camera) the fallback is offered at once.
 */
@Composable
fun ScanChallengeScreen(expected: String, onPassed: () -> Unit, onFallback: () -> Unit) {
    val context = LocalContext.current
    val cameraAllowed = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    // Since this step was first shown in the ring (kept across "Roger that" breaks).
    val startedAt by rememberSaveable { mutableLongStateOf(SystemClock.elapsedRealtime() - com.sulaymoniy.soalarm.alarm.RingState.stepElapsedMs(context)) }
    var cameraError by rememberSaveable { mutableStateOf<String?>(if (cameraAllowed) null else str(R.string.camera_access_is_off)) }
    var wrongCodeAt by rememberSaveable { mutableLongStateOf(0L) }
    var done by rememberSaveable { mutableStateOf(false) }

    val elapsed by produceState(SystemClock.elapsedRealtime() - startedAt) {
        while (true) {
            value = SystemClock.elapsedRealtime() - startedAt
            delay(1000)
        }
    }
    val fallbackReady = cameraError != null || elapsed >= SCAN_FALLBACK_MS

    // Grace timer: the phone moving (carried to the code) is activity too.
    androidx.compose.runtime.DisposableEffect(Unit) {
        val sm = context.getSystemService(android.hardware.SensorManager::class.java)
        val listener = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(event: android.hardware.SensorEvent) {
                val v = event.values
                val g = kotlin.math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
                if (kotlin.math.abs(g - android.hardware.SensorManager.GRAVITY_EARTH) > 1.5f) com.sulaymoniy.soalarm.alarm.RingFlow.activity()
            }

            override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) = Unit
        }
        sm?.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)?.let {
            sm.registerListener(listener, it, android.hardware.SensorManager.SENSOR_DELAY_NORMAL)
        }
        onDispose { sm?.unregisterListener(listener) }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (cameraError == null) {
            CodeScannerView(
                onCode = { code ->
                    // Grace timer: any code-like pattern in view is activity.
                    com.sulaymoniy.soalarm.alarm.RingFlow.activity()
                    com.sulaymoniy.soalarm.stats.Attempts.probe("codeSeen", 1f)
                    if (done) return@CodeScannerView
                    if (code == expected) {
                        done = true
                        onPassed()
                    } else {
                        wrongCodeAt = SystemClock.elapsedRealtime()
                    }
                },
                onError = { cameraError = it },
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                cameraError?.let { str(R.string.x_you_can_switch_to_hard, it) }
                    ?: str(R.string.scan_your_registered_code_to_stop),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                    .padding(12.dp),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LaunchedEffect(wrongCodeAt) {
                    if (wrongCodeAt > 0) {
                        delay(2000)
                        wrongCodeAt = 0
                    }
                }
                if (wrongCodeAt > 0) {
                    Text(
                        str(R.string.that_s_a_different_code_find),
                        color = Color.White,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.error, MaterialTheme.shapes.small)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                if (fallbackReady) {
                    Button(onClick = onFallback, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                        Text(str(R.string.can_t_find_it_solve_hard), fontWeight = FontWeight.Bold)
                    }
                } else {
                    val left = (SCAN_FALLBACK_MS - elapsed).coerceAtLeast(0) / 1000
                    OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            str(R.string.can_t_find_it_available_in).format(left / 60, left % 60),
                            color = Color.White.copy(alpha = 0.8f),
                        )
                    }
                }
            }
        }
    }
}
