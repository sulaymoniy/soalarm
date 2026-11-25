package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.Manifest
import kotlin.math.abs
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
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

/** Drink some water: show the glass (BEFORE), drink any amount, show it again (AFTER). */
object WaterChallenge : ChallengeKind {
    override val type = Challenge.WATER
    override val title = str(R.string.drink_water)
    override val permissions = listOf(Manifest.permission.CAMERA)

    override fun unavailableReason(context: Context): String? = if (!hasRearCamera(context)) NEEDS_REAR_CAMERA else null

    override fun hiddenOn(context: Context) = !hasRearCamera(context)

    override fun note(context: Context) = str(R.string.ch_desc_water)

    /** The analysed area of the preview (the user's frame moves inside it). */
    private const val AREA_LEFT = 0.15f
    private const val AREA_RIGHT = 0.85f
    private const val AREA_TOP = 0.10f
    private const val AREA_BOTTOM = 0.66f
    private const val GRID_W = 48
    private const val GRID_H = 96

    @Composable
    override fun Screen(extras: RingExtras, testMode: Boolean, onPassed: () -> Unit, onCantDo: () -> Unit) {
        val context = LocalContext.current
        val steps = remember { WaterSteps() }
        var stage by remember { mutableIntStateOf(0) }
        var hint by remember { mutableStateOf(steps.hint) }
        var fill by remember { mutableFloatStateOf(0f) }
        var walls by remember { mutableStateOf(0.2f to 0.8f) }
        var frame by remember { mutableStateOf(GlassFrame.DEFAULT) }
        var cameraError by remember { mutableStateOf<String?>(null) }
        // Shared with the analyzer thread.
        val viewSize = remember { java.util.concurrent.atomic.AtomicReference(IntSize.Zero) }
        val frameRef = remember { java.util.concurrent.atomic.AtomicReference(GlassFrame.DEFAULT) }
        val mainExecutor = remember { ContextCompat.getMainExecutor(context) }
        val currentOnPassed by rememberUpdatedState(onPassed)
        LaunchedEffect(stage) { if (stage >= 2) currentOnPassed() }

        val debug = if (testMode) {
            String.format(Locale.US, "fill %.2f  before %.2f  stage %d  frame %.2f–%.2f", fill, steps.before, stage, frame.top, frame.bottom)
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
                                    val fr = frameRef.get()
                                    val sig = WaterLevel.signature(grid, fr)
                                    val f = WaterLevel.fillRatio(grid, fr, sig)
                                    val t = SystemClock.elapsedRealtime()
                                    mainExecutor.execute {
                                        steps.onFrame(f, sig, t)
                                        fill = f
                                        hint = steps.hint
                                        stage = steps.stage
                                        if (WaterLevel.glassInView(sig)) walls = sig.leftWall to sig.rightWall
                                    }
                                }
                            },
                            onError = { cameraError = it },
                            modifier = Modifier.fillMaxSize(),
                        )
                        FrameOverlay(
                            frame = frame,
                            walls = walls,
                            fill = fill,
                            before = steps.before,
                            // The frame is set in step 1 and stays put afterwards.
                            movable = stage == 0,
                            onFrame = { frame = it; frameRef.set(it) },
                        )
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
            listOf(str(R.string.water_step_1), str(R.string.water_step_2)).forEachIndexed { i, label ->
                Text(
                    (if (stage > i) "✅ " else "${i + 1}. ") + label,
                    fontWeight = if (stage == i) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(width = 28.dp, height = 44.dp)) { WaterColumn(fill) }
                Text(hint, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }

    /**
     * The user's frame over the glass: side lines follow the detected walls; the rim (top) and
     * base (bottom) lines can be dragged. Shows the locked BEFORE level and the live level.
     */
    @Composable
    private fun FrameOverlay(frame: GlassFrame, walls: Pair<Float, Float>, fill: Float, before: Float, movable: Boolean, onFrame: (GlassFrame) -> Unit) {
        val current by rememberUpdatedState(frame)
        Canvas(
            Modifier.fillMaxSize().pointerInput(movable) {
                if (!movable) return@pointerInput
                var dragging = 0 // 1 = rim, 2 = base
                detectDragGestures(
                    onDragStart = { p ->
                        val areaTop = size.height * AREA_TOP
                        val areaH = size.height * (AREA_BOTTOM - AREA_TOP)
                        val rimY = areaTop + areaH * current.top
                        val baseY = areaTop + areaH * current.bottom
                        dragging = if (abs(p.y - rimY) < abs(p.y - baseY)) 1 else 2
                    },
                    onDragEnd = { dragging = 0 },
                ) { _, drag ->
                    val areaH = size.height * (AREA_BOTTOM - AREA_TOP)
                    val d = drag.y / areaH
                    val f = current
                    val next = if (dragging == 1) {
                        f.copy(top = (f.top + d).coerceIn(0f, f.bottom - 0.25f))
                    } else {
                        f.copy(bottom = (f.bottom + d).coerceIn(f.top + 0.25f, 1f))
                    }
                    onFrame(next)
                }
            },
        ) {
            val areaL = size.width * AREA_LEFT
            val areaW = size.width * (AREA_RIGHT - AREA_LEFT)
            val areaT = size.height * AREA_TOP
            val areaH = size.height * (AREA_BOTTOM - AREA_TOP)
            val l = areaL + areaW * walls.first
            val r = areaL + areaW * walls.second
            val top = areaT + areaH * frame.top
            val bottom = areaT + areaH * frame.bottom
            drawRoundRect(Color.White, Offset(l, top), Size(r - l, bottom - top), CornerRadius(20f), style = Stroke(width = 4f))
            if (movable) {
                // Handles on the rim and the base.
                for (y in listOf(top, bottom)) {
                    drawCircle(Color.White, 16.dp.toPx(), Offset((l + r) / 2, y))
                    drawCircle(Color(0xFF0B1330), 7.dp.toPx(), Offset((l + r) / 2, y))
                }
            }
            fun levelY(v: Float) = bottom - (bottom - top) * v
            if (!before.isNaN()) {
                drawLine(Color(0xFFF4B183), Offset(l - 12f, levelY(before)), Offset(r + 12f, levelY(before)), strokeWidth = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f)))
            }
            if (fill > 0f) drawLine(Color(0xFF4FC3F7), Offset(l, levelY(fill)), Offset(r, levelY(fill)), strokeWidth = 6f)
        }
    }

    /**
     * Samples the Y (brightness) plane under the analysed area into a small upright grid.
     * Maps it through the preview's fill-and-crop scaling and the sensor rotation.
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
        val u0 = toImageU(AREA_LEFT)
        val u1 = toImageU(AREA_RIGHT)
        val v0 = toImageV(AREA_TOP)
        val v1 = toImageV(AREA_BOTTOM)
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
