package com.sulaymoniy.soalarm.ring

import android.Manifest
import android.content.Context
import androidx.compose.runtime.Composable
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.RingExtras
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.i18n.str

/**
 * Squats (Pro), counted like push-ups but from the knee angle (hip-knee-ankle): stand up
 * straight, bend the knees past ~110°, stand up again. Same camera, voice and fallback.
 */
object SquatChallenge : ChallengeKind {
    override val type = Challenge.SQUATS
    override val title = str(R.string.squats)
    override val permissions = listOf(Manifest.permission.CAMERA)

    val LEVELS = listOf(10 to str(R.string.easy), 15 to str(R.string.medium), 20 to str(R.string.hard), 30 to str(R.string.very_hard))

    override fun unavailableReason(context: Context): String? = if (!hasRearCamera(context)) NEEDS_REAR_CAMERA else null

    override fun hiddenOn(context: Context) = !hasRearCamera(context)

    override fun note(context: Context) = str(R.string.tip_bright)

    private fun kneeAngle(pose: List<NormalizedLandmark>, w: Int, h: Int): Double? = PushupChallenge.bestAngle(
        pose, w, h,
        Triple(PushupChallenge.L_HIP, PushupChallenge.L_KNEE, PushupChallenge.L_ANKLE),
        Triple(PushupChallenge.R_HIP, PushupChallenge.R_KNEE, PushupChallenge.R_ANKLE),
    )

    @Composable
    override fun Screen(extras: RingExtras, testMode: Boolean, onPassed: () -> Unit, onCantDo: () -> Unit) =
        PushupChallenge.PoseRepScreen(
            target = extras.squatCount.coerceIn(1, 60),
            title = { str(R.string.x_squats, it) },
            setup = str(R.string.squat_setup),
            testMode = testMode,
            onPassed = onPassed,
            onCantDo = onCantDo,
            newCounter = { PushupCounter(straightDeg = PushupCounter.SQUAT_STRAIGHT_DEG, bentDeg = PushupCounter.SQUAT_BENT_DEG) },
            angleOf = ::kneeAngle,
        )
}
