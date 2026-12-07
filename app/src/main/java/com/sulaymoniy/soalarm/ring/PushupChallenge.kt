package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.Manifest
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import android.graphics.Bitmap
import android.graphics.Matrix
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.sulaymoniy.soalarm.alarm.RingExtras
import com.sulaymoniy.soalarm.data.Challenge
import kotlinx.coroutines.delay
import java.util.Locale

/** Push-ups counted with on-device pose detection through the rear camera. */
object PushupChallenge : ChallengeKind {
    override val type = Challenge.PUSHUPS
    override val title = str(R.string.push_ups)
    override val permissions = listOf(Manifest.permission.CAMERA)

    val LEVELS = listOf(5 to str(R.string.easy), 10 to str(R.string.medium), 15 to str(R.string.hard), 20 to str(R.string.very_hard))

    override fun unavailableReason(context: Context): String? = if (!hasRearCamera(context)) NEEDS_REAR_CAMERA else null

    override fun hiddenOn(context: Context) = !hasRearCamera(context)

    val SETUP: String get() = str(R.string.pushup_setup)

    override fun note(context: Context) = str(R.string.tip_bright)

    /** Pose points in upright-image fractions (0..1), plus the image size for the overlay. */
    private class Skeleton(val points: Map<Int, Offset>, val imageW: Int, val imageH: Int)

    /** BlazePose landmark numbers (the 33-point body model MediaPipe uses). */
    internal const val L_SHOULDER = 11
    internal const val R_SHOULDER = 12
    internal const val L_ELBOW = 13
    internal const val R_ELBOW = 14
    internal const val L_WRIST = 15
    internal const val R_WRIST = 16
    internal const val L_HIP = 23
    internal const val R_HIP = 24
    internal const val L_KNEE = 25
    internal const val R_KNEE = 26
    internal const val L_ANKLE = 27
    internal const val R_ANKLE = 28

    private val BONES = listOf(
        L_SHOULDER to R_SHOULDER,
        L_SHOULDER to L_ELBOW, L_ELBOW to L_WRIST,
        R_SHOULDER to R_ELBOW, R_ELBOW to R_WRIST,
        L_SHOULDER to L_HIP, R_SHOULDER to R_HIP,
        L_HIP to R_HIP,
        L_HIP to L_KNEE, L_KNEE to L_ANKLE,
        R_HIP to R_KNEE, R_KNEE to R_ANKLE,
    )

    /** MediaPipe's pose model (downloaded on the first build, like the hand model). */
    private const val MODEL_ASSET = "pose_landmarker_lite.task"

    private fun NormalizedLandmark.seen(): Float = visibility().orElse(0f)

    /** Elbow angle from the side the camera sees best, or null if neither arm is clear. */
    private fun elbowAngle(pose: List<NormalizedLandmark>, w: Int, h: Int): Double? =
        bestAngle(pose, w, h, Triple(L_SHOULDER, L_ELBOW, L_WRIST), Triple(R_SHOULDER, R_ELBOW, R_WRIST))

    /** The angle at the middle point of [left] or [right] (a-b-c), whichever side is seen better. */
    internal fun bestAngle(pose: List<NormalizedLandmark>, w: Int, h: Int, left: Triple<Int, Int, Int>, right: Triple<Int, Int, Int>): Double? {
        fun side(j: Triple<Int, Int, Int>): Pair<Double, Float>? {
            val a = pose.getOrNull(j.first) ?: return null
            val b = pose.getOrNull(j.second) ?: return null
            val c = pose.getOrNull(j.third) ?: return null
            val confidence = minOf(a.seen(), b.seen(), c.seen())
            if (confidence < MIN_LIKELIHOOD) return null
            return PushupCounter.angle(a.x() * w, a.y() * h, b.x() * w, b.y() * h, c.x() * w, c.y() * h) to confidence
        }
        return listOfNotNull(side(left), side(right)).maxByOrNull { it.second }?.first
    }

    private fun Bitmap.rotated(degrees: Int): Bitmap {
        if (degrees == 0) return this
        val m = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(this, 0, 0, width, height, m, true).also { if (it !== this) recycle() }
    }

    private const val MIN_LIKELIHOOD = 0.5f

    @OptIn(ExperimentalGetImage::class)
    @Composable
    override fun Screen(extras: RingExtras, testMode: Boolean, onPassed: () -> Unit, onCantDo: () -> Unit) =
        PoseRepScreen(
            target = extras.pushupCount.coerceIn(1, 50),
            title = { str(R.string.x_push_ups, it) },
            setup = SETUP,
            testMode = testMode,
            onPassed = onPassed,
            onCantDo = onCantDo,
            newCounter = { PushupCounter() },
            angleOf = ::elbowAngle,
        )

    /**
     * Reps counted from one joint angle of the pose seen by the rear camera (push-ups, squats),
     * each rep spoken out loud. "Can't do it right now?" leads to math, like every challenge.
     */
    @OptIn(ExperimentalGetImage::class)
    @Composable
    internal fun PoseRepScreen(
        target: Int,
        title: (Int) -> String,
        setup: String,
        testMode: Boolean,
        onPassed: () -> Unit,
        onCantDo: () -> Unit,
        newCounter: () -> PushupCounter,
        angleOf: (List<NormalizedLandmark>, Int, Int) -> Double?,
    ) {
        val context = LocalContext.current
        val counter = remember { newCounter() }
        var count by remember { mutableIntStateOf(0) }
        var skeleton by remember { mutableStateOf<Skeleton?>(null) }
        var cameraError by remember { mutableStateOf<String?>(null) }
        var frames by remember { mutableIntStateOf(0) }
        // MediaPipe pose landmarker (on the phone). If it can't start, the screen offers its fallback.
        val detector = remember {
            try {
                PoseLandmarker.createFromOptions(
                    context,
                    PoseLandmarker.PoseLandmarkerOptions.builder()
                        .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL_ASSET).setDelegate(Delegate.CPU).build())
                        .setRunningMode(RunningMode.VIDEO)
                        .setNumPoses(1)
                        .setMinPoseDetectionConfidence(0.5f)
                        .setMinPosePresenceConfidence(0.5f)
                        .setMinTrackingConfidence(0.5f)
                        .build(),
                )
            } catch (e: Throwable) {
                android.util.Log.e("PushupChallenge", "Pose landmarker could not start", e)
                cameraError = str(R.string.the_hand_tracker_could_not_start)
                null
            }
        }
        var lastTs by remember { mutableStateOf(0L) }
        val mainExecutor = remember { ContextCompat.getMainExecutor(context) }
        val currentOnPassed by rememberUpdatedState(onPassed)
        // The screen faces away from the user, so every rep and the finish are heard, not seen.
        val voice = remember { RepVoice(context) }
        DisposableEffect(Unit) {
            onDispose {
                detector?.close()
                voice.release()
            }
        }
        LaunchedEffect(count) {
            if (count >= target) {
                voice.done()
                delay(1_500) // let "Done!" play before the screen changes
                currentOnPassed()
            } else if (count > 0) {
                voice.rep(count)
            }
        }

        val debug = if (testMode) {
            String.format(
                Locale.US, "frames %d  angle %s  state %s  reps %d/%d",
                frames, counter.lastAngle?.let { "%.0f°".format(Locale.US, it) } ?: "—", counter.state, count, target,
            )
        } else {
            null
        }

        ChallengeScaffold(
            title = title(target),
            debug = debug,
            onCantDo = onCantDo,
            backdrop = {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    if (cameraError == null) {
                        CameraFeed(
                            analyze = { proxy ->
                                val pose = detector
                                if (pose == null) {
                                    proxy.close()
                                    return@CameraFeed
                                }
                                val time = SystemClock.elapsedRealtime()
                                val landmarks = try {
                                    val bitmap = proxy.toBitmap().rotated(proxy.imageInfo.rotationDegrees)
                                    // VIDEO mode needs strictly increasing timestamps.
                                    val ts = maxOf(proxy.imageInfo.timestamp / 1_000_000, lastTs + 1).also { lastTs = it }
                                    val result = pose.detectForVideo(BitmapImageBuilder(bitmap).build(), ts)
                                    if (com.sulaymoniy.soalarm.stats.Attempts.kit) com.sulaymoniy.soalarm.stats.Attempts.probe("light", com.sulaymoniy.soalarm.stats.Attempts.light(bitmap))
                                    Triple(result.landmarks().firstOrNull().orEmpty(), bitmap.width, bitmap.height)
                                } catch (e: Throwable) {
                                    null
                                } finally {
                                    proxy.close()
                                }
                                if (landmarks != null) mainExecutor.execute {
                                    val (body, w, h) = landmarks
                                    frames++
                                    val points = body.withIndex()
                                        .filter { it.value.seen() >= MIN_LIKELIHOOD }
                                        .associate { it.index to Offset(it.value.x(), it.value.y()) }
                                    skeleton = if (points.isEmpty()) null else Skeleton(points, w, h)
                                    val angle = angleOf(body, w, h)
                                    counter.onAngle(angle, time)
                                    if (com.sulaymoniy.soalarm.stats.Attempts.kit) {
                                        // Accuracy kit: how sure the pose model was, and the elbow angle it saw.
                                        com.sulaymoniy.soalarm.stats.Attempts.probe("pose", if (body.isEmpty()) 0f else body.map { it.seen() }.average().toFloat())
                                        com.sulaymoniy.soalarm.stats.Attempts.probe("points", points.size.toFloat())
                                        angle?.let { com.sulaymoniy.soalarm.stats.Attempts.probe("elbowDeg", it.toFloat()) }
                                        com.sulaymoniy.soalarm.stats.Attempts.probe("reps", counter.count.toFloat())
                                    }
                                    // Grace timer: a person in pose, or a rep, is activity.
                                    if (points.isNotEmpty() || counter.count > count) com.sulaymoniy.soalarm.alarm.RingFlow.activity()
                                    count = counter.count
                                }
                            },
                            onError = { cameraError = it },
                            modifier = Modifier.fillMaxSize(),
                        )
                        SkeletonOverlay(skeleton)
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("$count", fontSize = 96.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                DropJar(count, target)
            }
            Text(str(R.string.of_x, target), style = MaterialTheme.typography.titleMedium)
            Text(setup, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }

    /** Lines between pose points, mapped like the preview (fill + crop; the rear camera isn't mirrored). */
    @Composable
    private fun SkeletonOverlay(skeleton: Skeleton?) {
        Canvas(Modifier.fillMaxSize()) {
            val s = skeleton ?: return@Canvas
            val scale = maxOf(size.width / s.imageW, size.height / s.imageH)
            val dx = (size.width - s.imageW * scale) / 2
            val dy = (size.height - s.imageH * scale) / 2
            fun map(p: Offset) = Offset(p.x * s.imageW * scale + dx, p.y * s.imageH * scale + dy)
            BONES.forEach { (a, b) ->
                val pa = s.points[a] ?: return@forEach
                val pb = s.points[b] ?: return@forEach
                drawLine(Color(0xFF7CF5C4), map(pa), map(pb), strokeWidth = 6f)
            }
            s.points.values.forEach { drawCircle(Color.White, 7f, map(it)) }
        }
    }
}

/**
 * Says each push-up count out loud (TextToSpeech on the alarm stream, so it's heard even if
 * media is muted). Falls back to a short beep when speech isn't ready, e.g. before the first
 * unlock after a reboot.
 */
private class RepVoice(context: Context) {
    private var ready = false
    private val tts: TextToSpeech? = runCatching {
        TextToSpeech(context.applicationContext) { status -> ready = status == TextToSpeech.SUCCESS }
    }.getOrNull()?.apply {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
    }
    private val tone = runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 90) }.getOrNull()

    fun rep(n: Int) = say(n.toString(), ToneGenerator.TONE_PROP_BEEP, 150)

    fun done() = say(str(R.string.done_2), ToneGenerator.TONE_PROP_ACK, 600)

    private fun say(text: String, beep: Int, beepMs: Int) {
        val spoken = ready && tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, text) == TextToSpeech.SUCCESS
        if (!spoken) runCatching { tone?.startTone(beep, beepMs) }
    }

    fun release() {
        runCatching { tts?.shutdown() }
        runCatching { tone?.release() }
    }
}
