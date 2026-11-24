package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.Manifest
import android.content.Context
import android.os.SystemClock
import androidx.camera.core.ImageProxy
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.sulaymoniy.soalarm.alarm.RingExtras
import com.sulaymoniy.soalarm.data.Challenge
import java.util.Locale

/** Drink a glass of water in three camera-checked stages: full → some drunk → empty. */
object WaterChallenge : ChallengeKind {
    override val type = Challenge.WATER
    override val title = str(R.string.drink_water)
    override val permissions = listOf(Manifest.permission.CAMERA)

    override fun unavailableReason(context: Context): String? = if (!hasRearCamera(context)) NEEDS_REAR_CAMERA else null

    override fun hiddenOn(context: Context) = !hasRearCamera(context)

    override fun note(context: Context) = str(R.string.use_a_clear_glass_so_the)

    /** The on-screen frame, as fractions of the preview. */
    private const val FRAME_LEFT = 0.25f
    private const val FRAME_RIGHT = 0.75f
    private const val FRAME_TOP = 0.17f
    private const val FRAME_BOTTOM = 0.60f
    private const val GRID_W = 48
    private const val GRID_H = 96

    @Composable
    override fun Screen(extras: RingExtras, testMode: Boolean, onPassed: () -> Unit, onCantDo: () -> Unit) {
        val context = LocalContext.current
        val stages = remember { WaterStages() }
        var done by remember { mutableIntStateOf(0) }
        var hint by remember { mutableStateOf(stages.hint) }
        var fill by remember { mutableFloatStateOf(0f) }
        var cameraError by remember { mutableStateOf<String?>(null) }
        // Preview size, read by the analyzer to map the frame onto the camera image.
        val viewSize = remember { java.util.concurrent.atomic.AtomicReference(IntSize.Zero) }
        val mainExecutor = remember { ContextCompat.getMainExecutor(context) }
        val currentOnPassed by rememberUpdatedState(onPassed)
        LaunchedEffect(done) { if (done >= 3) currentOnPassed() }

        val debug = if (testMode) {
            String.format(Locale.US, "fill %.2f  stage %d/3  fills %.2f %.2f %.2f", fill, done, stages.fills[0], stages.fills[1], stages.fills[2])
        } else {
            null
        }

        ChallengeScaffold(
            title = str(R.string.drink_a_glass_of_water),
            debug = debug,
            onCantDo = onCantDo,
            backdrop = {
                Box(Modifier.fillMaxSize().background(Color.Black).onSizeChanged { viewSize.set(it) }) {
                    if (cameraError == null) {
                        CameraFeed(
                            analyze = { proxy ->
                                val grid = lumaGrid(proxy, viewSize.get())
                                proxy.close()
                                if (grid != null) {
                                    val f = WaterLevel.fillRatio(grid)
                                    val sig = WaterLevel.signature(grid)
                                    val t = SystemClock.elapsedRealtime()
                                    mainExecutor.execute {
                                        stages.onFrame(f, sig, t)
                                        fill = f
                                        hint = stages.hint
                                        done = stages.done
                                    }
                                }
                            },
                            onError = { cameraError = it },
                            modifier = Modifier.fillMaxSize(),
                        )
                        GlassFrame(fill)
                    } else {
                        Text(
                            str(R.string.x_use_can_t_do_it, cameraError.orEmpty()),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.align(Alignment.Center).padding(32.dp),
                        )
                    }
                }
            },
        ) {
            if (done == 0) {
                Text(str(R.string.use_a_clear_glass_fit_it), textAlign = TextAlign.Center)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(str(R.string.full), str(R.string.half), str(R.string.empty)).forEachIndexed { i, label ->
                    Text(
                        (if (done > i) "✅ " else "${i + 1}. ") + label,
                        fontWeight = if (done == i) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                EmptyingGlass(done)
                Text(hint, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            LinearProgressIndicator(progress = { fill }, modifier = Modifier.fillMaxWidth())
        }
    }

    /** The frame the glass goes in, with a marker at the measured water line. */
    @Composable
    private fun GlassFrame(fill: Float) {
        Canvas(Modifier.fillMaxSize()) {
            val l = size.width * FRAME_LEFT
            val t = size.height * FRAME_TOP
            val w = size.width * (FRAME_RIGHT - FRAME_LEFT)
            val h = size.height * (FRAME_BOTTOM - FRAME_TOP)
            drawRoundRect(Color.White, Offset(l, t), Size(w, h), CornerRadius(24f), style = Stroke(width = 5f))
            if (fill > 0f) {
                val y = t + h * (1 - fill)
                drawLine(Color(0xFF4FC3F7), Offset(l, y), Offset(l + w, y), strokeWidth = 6f)
            }
        }
    }

    /**
     * Samples the Y (brightness) plane under the on-screen frame into a small upright grid.
     * Maps the frame through the preview's fill-and-crop scaling and the sensor rotation.
     */
    private fun lumaGrid(proxy: ImageProxy, view: IntSize): LumaGrid? {
        if (view.width == 0 || view.height == 0) return null
        val plane = proxy.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val rotation = proxy.imageInfo.rotationDegrees
        val sw = proxy.width
        val sh = proxy.height
        val iw = if (rotation % 180 == 0) sw else sh // upright size
        val ih = if (rotation % 180 == 0) sh else sw
        val scale = maxOf(view.width.toFloat() / iw, view.height.toFloat() / ih)
        val dx = (view.width - iw * scale) / 2
        val dy = (view.height - ih * scale) / 2
        fun toImageU(fx: Float) = ((fx * view.width - dx) / (iw * scale)).coerceIn(0f, 1f)
        fun toImageV(fy: Float) = ((fy * view.height - dy) / (ih * scale)).coerceIn(0f, 1f)
        val u0 = toImageU(FRAME_LEFT)
        val u1 = toImageU(FRAME_RIGHT)
        val v0 = toImageV(FRAME_TOP)
        val v1 = toImageV(FRAME_BOTTOM)
        val values = IntArray(GRID_W * GRID_H)
        for (gy in 0 until GRID_H) {
            val v = v0 + (v1 - v0) * (gy + 0.5f) / GRID_H
            for (gx in 0 until GRID_W) {
                val u = u0 + (u1 - u0) * (gx + 0.5f) / GRID_W
                // Upright (u, v) → sensor pixel.
                val (sx, sy) = when (rotation) {
                    90 -> v * sw to (1 - u) * sh
                    180 -> (1 - u) * sw to (1 - v) * sh
                    270 -> (1 - v) * sw to u * sh
                    else -> u * sw to v * sh
                }
                val x = sx.toInt().coerceIn(0, sw - 1)
                val y = sy.toInt().coerceIn(0, sh - 1)
                values[gy * GRID_W + gx] = buffer.get(y * rowStride + x * pixelStride).toInt() and 0xFF
            }
        }
        return LumaGrid(GRID_W, GRID_H, values)
    }
}
