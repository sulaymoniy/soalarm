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
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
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

    private val BONES = listOf(
        PoseLandmark.LEFT_SHOULDER to PoseLandmark.RIGHT_SHOULDER,
        PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_ELBOW, PoseLandmark.LEFT_ELBOW to PoseLandmark.LEFT_WRIST,
        PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_ELBOW, PoseLandmark.RIGHT_ELBOW to PoseLandmark.RIGHT_WRIST,
        PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_HIP, PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_HIP,
        PoseLandmark.LEFT_HIP to PoseLandmark.RIGHT_HIP,
        PoseLandmark.LEFT_HIP to PoseLandmark.LEFT_KNEE, PoseLandmark.LEFT_KNEE to PoseLandmark.LEFT_ANKLE,
        PoseLandmark.RIGHT_HIP to PoseLandmark.RIGHT_KNEE, PoseLandmark.RIGHT_KNEE to PoseLandmark.RIGHT_ANKLE,
    )

    /** Elbow angle from the side the camera sees best, or null if neither arm is clear. */
    private fun elbowAngle(pose: Pose): Double? {
        fun side(s: Int, e: Int, w: Int): Pair<Double, Float>? {
            val a = pose.getPoseLandmark(s) ?: return null
            val b = pose.getPoseLandmark(e) ?: return null
            val c = pose.getPoseLandmark(w) ?: return null
            val confidence = minOf(a.inFrameLikelihood, b.inFrameLikelihood, c.inFrameLikelihood)
            if (confidence < MIN_LIKELIHOOD) return null
            return PushupCounter.angle(a.position.x, a.position.y, b.position.x, b.position.y, c.position.x, c.position.y) to confidence
        }
        val left = side(PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_ELBOW, PoseLandmark.LEFT_WRIST)
        val right = side(PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_ELBOW, PoseLandmark.RIGHT_WRIST)
        return listOfNotNull(left, right).maxByOrNull { it.second }?.first
    }

    private const val MIN_LIKELIHOOD = 0.5f

    @OptIn(ExperimentalGetImage::class)
    @Composable
    override fun Screen(extras: RingExtras, testMode: Boolean, onPassed: () -> Unit, onCantDo: () -> Unit) {
        val context = LocalContext.current
        val target = extras.pushupCount.coerceIn(1, 50)
        val counter = remember { PushupCounter() }
        var count by remember { mutableIntStateOf(0) }
        var skeleton by remember { mutableStateOf<Skeleton?>(null) }
        var cameraError by remember { mutableStateOf<String?>(null) }
        var frames by remember { mutableIntStateOf(0) }
        val detector = remember {
            MlKitInit.ensure(context)
            PoseDetection.getClient(PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.STREAM_MODE).build())
        }
        val mainExecutor = remember { ContextCompat.getMainExecutor(context) }
        val currentOnPassed by rememberUpdatedState(onPassed)
        // The screen faces away from the user, so every rep and the finish are heard, not seen.
        val voice = remember { RepVoice(context) }
        DisposableEffect(Unit) {
            onDispose {
                detector.close()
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
            title = str(R.string.x_push_ups, target),
            debug = debug,
            onCantDo = onCantDo,
            backdrop = {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    if (cameraError == null) {
                        CameraFeed(
                            analyze = { proxy ->
                                val media = proxy.image
                                if (media == null) {
                                    proxy.close()
                                    return@CameraFeed
                                }
                                val rotation = proxy.imageInfo.rotationDegrees
                                val w = if (rotation % 180 == 0) proxy.width else proxy.height
                                val h = if (rotation % 180 == 0) proxy.height else proxy.width
                                val time = SystemClock.elapsedRealtime()
                                detector.process(InputImage.fromMediaImage(media, rotation))
                                    .addOnSuccessListener(mainExecutor) { pose ->
                                        frames++
                                        val points = pose.allPoseLandmarks
                                            .filter { it.inFrameLikelihood >= MIN_LIKELIHOOD }
                                            .associate { it.landmarkType to Offset(it.position.x / w, it.position.y / h) }
                                        skeleton = if (points.isEmpty()) null else Skeleton(points, w, h)
                                        counter.onAngle(elbowAngle(pose), time)
                                        // Grace timer: a person in pose, or a rep, is activity.
                                        if (points.isNotEmpty() || counter.count > count) com.sulaymoniy.soalarm.alarm.RingFlow.activity()
                                        count = counter.count
                                    }
                                    .addOnCompleteListener { proxy.close() }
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
            Text(SETUP, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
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
