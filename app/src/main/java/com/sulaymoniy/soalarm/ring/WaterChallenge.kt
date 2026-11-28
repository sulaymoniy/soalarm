package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.Manifest
import androidx.compose.runtime.DisposableEffect
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.common.InputImage
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import kotlinx.coroutines.delay
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Bitmap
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

/** Drink some water: photo of the glass, drink any amount, another photo; the two are compared. */
object WaterChallenge : ChallengeKind {
    override val type = Challenge.WATER
    override val title = str(R.string.drink_water)
    override val permissions = listOf(Manifest.permission.CAMERA)

    override fun unavailableReason(context: Context): String? = if (!hasRearCamera(context)) NEEDS_REAR_CAMERA else null

    override fun hiddenOn(context: Context) = !com.sulaymoniy.soalarm.Features.WATER_CHALLENGE || !hasRearCamera(context)

    override fun note(context: Context) = str(R.string.tip_clear_glass)

    /** The photographed area of the preview (the user's frame sits inside it). */
    private const val AREA_LEFT = 0.15f
    private const val AREA_RIGHT = 0.85f
    private const val AREA_TOP = 0.10f
    private const val AREA_BOTTOM = 0.66f
    private const val GRID_W = 48
    private const val GRID_H = 96
    private const val PHOTO_W = 192
    private const val PHOTO_H = 384

    @Composable
    override fun Screen(extras: RingExtras, testMode: Boolean, onPassed: () -> Unit, onCantDo: () -> Unit) {
        val context = LocalContext.current
        val steps = remember { WaterPhotoSteps(strictChecks = testMode) }
        var stage by remember { mutableIntStateOf(0) }
        var frame by remember { mutableStateOf(GlassFrame.DEFAULT) }
        var walls by remember { mutableStateOf(0.2f to 0.8f) }
        var cameraError by remember { mutableStateOf<String?>(null) }
        // The frozen photo being marked (null = live preview).
        var photo by remember { mutableStateOf<Bitmap?>(null) }
        var photoGrid by remember { mutableStateOf<LumaGrid?>(null) }
        var suggested by remember { mutableFloatStateOf(0f) }
        var level by remember { mutableFloatStateOf(0.5f) }
        var message by remember { mutableStateOf<String?>(null) }
        // ML Kit: is there a cup or glass in the photo? (null = still looking)
        var glassSeen by remember { mutableStateOf<Boolean?>(null) }
        var labels by remember { mutableStateOf("") }
        val labeler = remember {
            MlKitInit.ensure(context)
            ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(WaterPhotos.GLASS_CONFIDENCE).build())
        }
        DisposableEffect(Unit) { onDispose { labeler.close() } }
        val viewSize = remember { java.util.concurrent.atomic.AtomicReference(IntSize.Zero) }
        val frameRef = remember { java.util.concurrent.atomic.AtomicReference(GlassFrame.DEFAULT) }
        val capture = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
        val mainExecutor = remember { ContextCompat.getMainExecutor(context) }
        val currentOnPassed by rememberUpdatedState(onPassed)
        LaunchedEffect(stage) { if (stage >= 2) currentOnPassed() }
        val now by produceState(SystemClock.elapsedRealtime()) {
            while (true) {
                value = SystemClock.elapsedRealtime()
                delay(500)
            }
        }
        val debuggable = remember { (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0 }

        val debug = if (testMode) {
            val v = steps.last
            val st = steps.strict
            String.format(
                Locale.US,
                "stage %d  suggested %.2f  line %.2f  before %.2f  glass %s\nlabels: %s\ncheck: %s  whole diff %.1f\nstrict (info only): above %.1f band %.1f below %.1f gain %.2f %s",
                stage, suggested, level, steps.beforeLevel, glassSeen?.toString() ?: "…", labels,
                v?.let { if (it.pass) "PASS" else it.reasons.joinToString("; ") } ?: "", v?.diffWhole ?: -1f,
                st?.diffAbove ?: -1f, st?.diffBand ?: -1f, st?.diffBelow ?: -1f, st?.gain ?: 1f,
                st?.let { if (it.pass) "pass" else it.reasons.joinToString("; ") } ?: "",
            )
        } else {
            null
        }

        fun retake() {
            glassSeen = null
            labels = ""
            photo = null
            photoGrid = null
            message = null
        }

        ChallengeScaffold(
            title = str(R.string.drink_a_glass_of_water),
            debug = debug,
            onCantDo = onCantDo,
            backdrop = {
                Box(Modifier.fillMaxSize().background(Color.Black).onSizeChanged { viewSize.set(it) }) {
                    val shot = photo
                    if (cameraError != null) {
                        Text(
                            str(R.string.x_use_can_t_do_it, cameraError.orEmpty()),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.align(Alignment.Center).padding(32.dp),
                        )
                    } else if (shot == null) {
                        CameraFeed(
                            analyze = { proxy ->
                                val view = viewSize.get()
                                val big = capture.getAndSet(false)
                                val grid = lumaGrid(proxy, view, if (big) PHOTO_W else GRID_W, if (big) PHOTO_H else GRID_H)
                                // The full colour frame, for finding the glass.
                                val color = if (big) runCatching { proxy.toBitmap() }.getOrNull() else null
                                val rotation = proxy.imageInfo.rotationDegrees
                                proxy.close()
                                if (color != null) {
                                    labeler.process(InputImage.fromBitmap(color, rotation))
                                        .addOnSuccessListener { found ->
                                            labels = found.joinToString { "%s %.2f".format(Locale.US, it.text, it.confidence) }
                                            glassSeen = found.any { WaterPhotos.isGlassLabel(it.text, it.confidence) }
                                        }
                                        // If labeling itself fails, don't block the person.
                                        .addOnFailureListener { labels = "labeling failed"; glassSeen = true }
                                } else if (big) {
                                    mainExecutor.execute { glassSeen = true }
                                }
                                if (grid != null) {
                                    val fr = frameRef.get()
                                    val small = if (big) WaterPhotos.downscale(grid, GRID_W, GRID_H) else grid
                                    val sig = WaterLevel.signature(small, fr)
                                    val f = WaterLevel.fillRatio(small, fr, sig)
                                    val bmp = if (big) grayBitmap(grid) else null
                                    mainExecutor.execute {
                                        if (WaterLevel.glassInView(sig)) walls = sig.leftWall to sig.rightWall
                                        if (bmp != null) {
                                            photo = bmp
                                            photoGrid = small
                                            suggested = f
                                            // Start the line at the suggestion (or mid-glass when nothing was found).
                                            level = if (f > 0f) f else if (steps.stage == 0) 0.5f else 0f
                                        }
                                    }
                                }
                            },
                            onError = { cameraError = it },
                            modifier = Modifier.fillMaxSize(),
                        )
                        LiveFrame(frame, walls, steps.beforeLevel, movable = stage == 0) { frame = it; frameRef.set(it) }
                    } else {
                        PhotoOverlay(shot, frame, walls, level, steps.beforeLevel, if (testMode) suggested else null) {
                            // Grace timer: touching the glass is activity.
                            com.sulaymoniy.soalarm.alarm.RingFlow.activity()
                            level = it
                        }
                    }
                }
            },
        ) {
            val hint = when {
                message != null -> message!!
                photo != null -> str(R.string.water_drag_line)
                stage == 0 -> str(R.string.water_fit_frame_photo)
                else -> str(R.string.water_after_photo)
            }
            Text(hint, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
            if (photo == null) {
                val ready = stage == 0 || steps.canTakeAfter(now)
                Button(
                    onClick = { message = null; capture.set(true) },
                    enabled = ready && cameraError == null,
                    shape = CircleShape,
                    modifier = Modifier.size(84.dp).semantics { contentDescription = str(R.string.water_take_photo) },
                ) { Text("📸", fontSize = 30.sp) }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = ::retake) { Text(str(R.string.water_retake)) }
                    val canGo = glassSeen != null && (stage != 0 || level >= WaterPhotos.MIN_START)
                    Button(
                        enabled = canGo,
                        onClick = {
                            val grid = photoGrid ?: return@Button
                            val t = SystemClock.elapsedRealtime()
                            if (stage == 0) {
                                when (steps.setBefore(grid, frame, level, t, glass = glassSeen == true)) {
                                    WaterPhotoSteps.Before.NO_GLASS -> message = str(R.string.water_no_glass)
                                    WaterPhotoSteps.Before.NO_WATER -> message = str(R.string.water_need_water)
                                    WaterPhotoSteps.Before.OK -> {
                                        if (debuggable) saveDebug(context, "before", photo)
                                        stage = steps.stage
                                        retake()
                                    }
                                }
                            } else {
                                val v = steps.checkAfter(grid, level, t, glass = glassSeen == true)
                                if (debuggable) saveDebug(context, "after", photo)
                                stage = steps.stage
                                if (!v.pass) {
                                    message = when {
                                        v.reasons.any { it.startsWith("no glass") } -> str(R.string.water_no_glass)
                                        v.reasons.any { it.startsWith("line drop") } -> str(R.string.water_need_lower)
                                        v.reasons.any { it.startsWith("too soon") } -> str(R.string.water_after_photo)
                                        else -> str(R.string.water_verify_failed)
                                    }
                                }
                            }
                        },
                    ) { Text(str(if (stage == 0) R.string.wind_down_next else R.string.check)) }
                }
                if (stage == 0 && level < WaterPhotos.MIN_START) Text(str(R.string.water_need_water), color = TextSoft, textAlign = TextAlign.Center)
            }
        }
    }

    private fun areaRect(w: Float, h: Float) = androidx.compose.ui.geometry.Rect(w * AREA_LEFT, h * AREA_TOP, w * AREA_RIGHT, h * AREA_BOTTOM)

    /** Live preview: the frame with draggable rim and base handles (before the first photo). */
    @Composable
    private fun LiveFrame(frame: GlassFrame, walls: Pair<Float, Float>, before: Float, movable: Boolean, onFrame: (GlassFrame) -> Unit) {
        val current by rememberUpdatedState(frame)
        Canvas(
            Modifier.fillMaxSize().pointerInput(movable) {
                if (!movable) return@pointerInput
                var dragging = 0
                detectDragGestures(
                    onDragStart = { p ->
                        val a = areaRect(size.width.toFloat(), size.height.toFloat())
                        val rimY = a.top + a.height * current.top
                        val baseY = a.top + a.height * current.bottom
                        dragging = if (abs(p.y - rimY) < abs(p.y - baseY)) 1 else 2
                    },
                ) { _, drag ->
                    val a = areaRect(size.width.toFloat(), size.height.toFloat())
                    val d = drag.y / a.height
                    val f = current
                    onFrame(
                        if (dragging == 1) f.copy(top = (f.top + d).coerceIn(0f, f.bottom - 0.25f))
                        else f.copy(bottom = (f.bottom + d).coerceIn(f.top + 0.25f, 1f)),
                    )
                }
            },
        ) {
            val a = areaRect(size.width, size.height)
            drawGlassFrame(a, frame, walls, handles = movable)
            if (!before.isNaN()) drawLevel(a, frame, walls, before, dashed = true)
        }
    }

    /** The frozen photo with the peach water line to drag (and the BEFORE line, dashed). */
    @Composable
    private fun PhotoOverlay(photo: Bitmap, frame: GlassFrame, walls: Pair<Float, Float>, level: Float, before: Float, suggested: Float?, onLevel: (Float) -> Unit) {
        val image = remember(photo) { photo.asImageBitmap() }
        val current by rememberUpdatedState(level)
        Canvas(
            Modifier.fillMaxSize().pointerInput(frame) {
                detectDragGestures { _, drag ->
                    val a = areaRect(size.width.toFloat(), size.height.toFloat())
                    onLevel((current - drag.y / (a.height * frame.height)).coerceIn(0f, 1f))
                }
            },
        ) {
            val a = areaRect(size.width, size.height)
            drawImage(
                image,
                dstOffset = androidx.compose.ui.unit.IntOffset(a.left.toInt(), a.top.toInt()),
                dstSize = IntSize(a.width.toInt(), a.height.toInt()),
            )
            drawGlassFrame(a, frame, walls, handles = false)
            if (!before.isNaN()) drawLevel(a, frame, walls, before, dashed = true)
            suggested?.let { drawLevel(a, frame, walls, it, dashed = true, color = Color(0x994FC3F7)) }
            drawLevel(a, frame, walls, level, dashed = false, handle = true)
        }
    }

    private fun DrawScope.drawGlassFrame(a: androidx.compose.ui.geometry.Rect, frame: GlassFrame, walls: Pair<Float, Float>, handles: Boolean) {
        val l = a.left + a.width * walls.first
        val r = a.left + a.width * walls.second
        val top = a.top + a.height * frame.top
        val bottom = a.top + a.height * frame.bottom
        drawRoundRect(Color.White, Offset(l, top), Size(r - l, bottom - top), CornerRadius(20f), style = Stroke(width = 4f))
        if (handles) {
            for (y in listOf(top, bottom)) {
                drawCircle(Color.White, 16.dp.toPx(), Offset((l + r) / 2, y))
                drawCircle(Color(0xFF0B1330), 7.dp.toPx(), Offset((l + r) / 2, y))
            }
        }
    }

    private fun DrawScope.drawLevel(
        a: androidx.compose.ui.geometry.Rect,
        frame: GlassFrame,
        walls: Pair<Float, Float>,
        level: Float,
        dashed: Boolean,
        handle: Boolean = false,
        color: Color = Color(0xFFF4B183),
    ) {
        val l = a.left + a.width * walls.first
        val r = a.left + a.width * walls.second
        val y = a.top + a.height * (frame.bottom - frame.height * level)
        drawLine(
            color, Offset(l - 16f, y), Offset(r + 16f, y), strokeWidth = if (dashed) 4f else 6f,
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(18f, 12f)) else null,
        )
        if (handle) {
            drawCircle(color, 15.dp.toPx(), Offset(r + 16f, y))
            drawCircle(Color(0xFF2A1708), 6.dp.toPx(), Offset(r + 16f, y))
        }
    }

    /** The photo as a grey picture for showing (the comparison uses the same pixels). */
    private fun grayBitmap(g: LumaGrid): Bitmap {
        val px = IntArray(g.w * g.h) { i -> val v = g.values[i]; (0xFF shl 24) or (v shl 16) or (v shl 8) or v }
        return Bitmap.createBitmap(px, g.w, g.h, Bitmap.Config.ARGB_8888)
    }

    /** Debug builds: keep the two photos in app-private storage (files/water_debug). */
    private fun saveDebug(context: Context, name: String, photo: Bitmap?) {
        photo ?: return
        runCatching {
            val dir = java.io.File(context.filesDir, "water_debug").apply { mkdirs() }
            java.io.File(dir, "$name.png").outputStream().use { photo.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    /**
     * Samples the Y (brightness) plane under the photographed area into an upright grid of
     * [gw] × [gh]. Maps it through the preview's fill-and-crop scaling and the sensor rotation.
     */
    private fun lumaGrid(proxy: ImageProxy, view: IntSize, gw: Int, gh: Int): LumaGrid? {
        if (view.width == 0 || view.height == 0) return null
        val plane = proxy.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val rotation = proxy.imageInfo.rotationDegrees
        val sw = proxy.width
        val sh = proxy.height
        val iw = if (rotation % 180 == 0) sw else sh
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
        val values = IntArray(gw * gh)
        for (gy in 0 until gh) {
            val v = v0 + (v1 - v0) * (gy + 0.5f) / gh
            for (gx in 0 until gw) {
                val u = u0 + (u1 - u0) * (gx + 0.5f) / gw
                val (sx, sy) = when (rotation) {
                    90 -> v * sw to (1 - u) * sh
                    180 -> (1 - u) * sw to (1 - v) * sh
                    270 -> (1 - v) * sw to u * sh
                    else -> u * sw to v * sh
                }
                val x = sx.toInt().coerceIn(0, sw - 1)
                val y = sy.toInt().coerceIn(0, sh - 1)
                values[gy * gw + gx] = buffer.get(y * rowStride + x * pixelStride).toInt() and 0xFF
            }
        }
        return LumaGrid(gw, gh, values)
    }
}
