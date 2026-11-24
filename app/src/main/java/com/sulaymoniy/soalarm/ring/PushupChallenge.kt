package com.sulaymoniy.soalarm.ring

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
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
import java.util.Locale

/** Push-ups counted with on-device pose detection through the front camera. */
object PushupChallenge : ChallengeKind {
    override val type = Challenge.PUSHUPS
    override val title = "Push-ups"
    override val permissions = listOf(Manifest.permission.CAMERA)

    val LEVELS = listOf(5 to "Easy", 10 to "Medium", 15 to "Hard", 20 to "Very hard")

    override fun unavailableReason(context: Context): String? =
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT)) "This phone has no front camera." else null

    override fun note(context: Context) = "Put the phone on the floor 1–2 m away, so it sees you from the side or front."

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
            PoseDetection.getClient(PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.STREAM_MODE).build())
        }
        val mainExecutor = remember { ContextCompat.getMainExecutor(context) }
        val currentOnPassed by rememberUpdatedState(onPassed)
        DisposableEffect(Unit) { onDispose { detector.close() } }
        LaunchedEffect(count) { if (count >= target) currentOnPassed() }

        val debug = if (testMode) {
            String.format(
                Locale.US, "frames %d  angle %s  state %s  reps %d/%d",
                frames, counter.lastAngle?.let { "%.0f°".format(Locale.US, it) } ?: "—", counter.state, count, target,
            )
        } else {
            null
        }

        ChallengeScaffold(title = "$target push-ups", debug = debug, onCantDo = onCantDo) {
            Text("$count", fontSize = 96.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
            Text("of $target", style = MaterialTheme.typography.titleMedium)
            Text(
                "Put your phone on the floor, 1–2 m away, so it sees your whole body from the side or front.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Surface(
                shape = MaterialTheme.shapes.large,
                color = Color.Black,
                modifier = Modifier.fillMaxWidth().height(300.dp).clip(MaterialTheme.shapes.large),
            ) {
                Box {
                    if (cameraError == null) {
                        CameraFeed(
                            front = true,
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
                            "${cameraError.orEmpty()} Use \"Can't do it right now?\" below when it unlocks.",
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.align(Alignment.Center).padding(16.dp),
                        )
                    }
                }
            }
        }
    }

    /** Lines between pose points, mapped like the preview (fill + crop, mirrored for the front camera). */
    @Composable
    private fun SkeletonOverlay(skeleton: Skeleton?) {
        Canvas(Modifier.fillMaxSize()) {
            val s = skeleton ?: return@Canvas
            val scale = maxOf(size.width / s.imageW, size.height / s.imageH)
            val dx = (size.width - s.imageW * scale) / 2
            val dy = (size.height - s.imageH * scale) / 2
            fun map(p: Offset) = Offset(size.width - (p.x * s.imageW * scale + dx), p.y * s.imageH * scale + dy)
            BONES.forEach { (a, b) ->
                val pa = s.points[a] ?: return@forEach
                val pb = s.points[b] ?: return@forEach
                drawLine(Color(0xFF7CF5C4), map(pa), map(pb), strokeWidth = 6f)
            }
            s.points.values.forEach { drawCircle(Color.White, 7f, map(it)) }
        }
    }
}
