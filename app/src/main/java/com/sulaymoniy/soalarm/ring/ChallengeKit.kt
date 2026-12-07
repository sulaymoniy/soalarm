package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.sulaymoniy.soalarm.alarm.RingExtras
import com.sulaymoniy.soalarm.ui.theme.SoAlarmTheme
import kotlinx.coroutines.delay

/**
 * The shared shape of the sensor/camera challenges (stairs, push-ups, water, promise).
 * Wash hands, math and scan predate this and keep their own screens.
 */
interface ChallengeKind {
    /** Challenge.* value stored on the alarm. */
    val type: String
    val title: String

    /** Runtime permissions, asked for when the challenge is picked in the editor. */
    val permissions: List<String>

    /** Null when the challenge works on this phone, else a short reason it doesn't. */
    fun unavailableReason(context: Context): String?

    /** True to leave the challenge out of the editor entirely (rather than disabled) when unavailable. */
    fun hiddenOn(context: Context): Boolean = false

    /** Optional note for the editor, e.g. "Less precise on this phone." */
    fun note(context: Context): String? = null

    /** The challenge itself. [testMode] shows raw readings and never touches an alarm. */
    @Composable
    fun Screen(extras: RingExtras, testMode: Boolean, onPassed: () -> Unit, onCantDo: () -> Unit)

    fun missingPermissions(context: Context): List<String> = permissions.filter {
        ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
    }
}

/** Camera challenges use only the rear camera; without one they're hidden and alarms use math. */
fun hasRearCamera(context: Context): Boolean =
    context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA)

val NEEDS_REAR_CAMERA: String get() = str(R.string.needs_rear_camera)

/** Registry of the new challenges, in editor order. */
object Challenges {
    val NEW: List<ChallengeKind> = listOf(StairsChallenge, PushupChallenge, SquatChallenge) + FLAVOR_CHALLENGES + listOf(PromiseChallenge, RunStartChallenge)

    fun byType(type: String): ChallengeKind? = NEW.firstOrNull { it.type == type }
}

/** Plain dark background behind every challenge. */
val ChallengeBackground = Color(0xFF0E1116)

/** The app's dark colours with the challenge background, so every challenge looks the same. */
@Composable
fun ChallengeTheme(content: @Composable () -> Unit) {
    SoAlarmTheme(darkTheme = true) {
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme.copy(
                background = ChallengeBackground,
                surface = ChallengeBackground,
                onBackground = Color.White,
                onSurface = Color.White,
            ),
            content = content,
        )
    }
}

/** Like wash hands: after this long, "Can't do it right now?" switches to math. */
const val CANT_DO_AFTER_MS = 3 * 60 * 1000L

/**
 * Common layout: title, the challenge's content, optional test-mode readings, and the
 * "Can't do it right now?" button that unlocks after [CANT_DO_AFTER_MS] so nobody is trapped.
 */
@Composable
fun ChallengeScaffold(
    title: String,
    debug: String?,
    onCantDo: () -> Unit,
    modifier: Modifier = Modifier,
    /** Drawn edge to edge behind everything (the camera preview for camera challenges). */
    backdrop: (@Composable () -> Unit)? = null,
    /** Faint water ripples behind the text (math-like challenges without a camera). */
    ripples: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    // During an alarm: since this step was first shown (kept across breaks); in test screens: since now.
    val ringContext = androidx.compose.ui.platform.LocalContext.current
    val ringing = androidx.compose.runtime.remember { com.sulaymoniy.soalarm.alarm.RingState.current(ringContext) != null }
    val startedAt by rememberSaveable { mutableLongStateOf(SystemClock.elapsedRealtime() - (if (ringing) com.sulaymoniy.soalarm.alarm.RingState.stepElapsedMs(ringContext) else 0L)) }
    val elapsed by produceState(0L) {
        while (true) {
            value = SystemClock.elapsedRealtime() - startedAt
            delay(1000)
        }
    }
    // Over a camera, text sits on dark translucent panels so it stays readable.
    val panel = if (backdrop != null) {
        Modifier.background(Color.Black.copy(alpha = 0.55f), MaterialTheme.shapes.large).padding(14.dp)
    } else {
        Modifier
    }
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
      Box(Modifier.fillMaxSize()) {
        backdrop?.invoke()
        if (ripples && backdrop == null) SubtleRipples()
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = panel,
            )
            Box(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = if (backdrop != null) Alignment.BottomCenter else Alignment.Center,
            ) {
                Column(
                    modifier = panel,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    content = content,
                )
            }
            if (debug != null) {
                Text(
                    debug,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CantDoButton(elapsed, onCantDo)
        }
      }
    }
}

@Composable
private fun CantDoButton(elapsed: Long, onCantDo: () -> Unit) {
    if (elapsed >= CANT_DO_AFTER_MS) {
        Button(onClick = onCantDo, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(str(R.string.can_t_do_it_right_now_2))
        }
    } else {
        val left = (CANT_DO_AFTER_MS - elapsed).coerceAtLeast(0) / 1000
        OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
            Text(str(R.string.can_t_do_it_right_now_3).format(left / 60, left % 60))
        }
    }
}
