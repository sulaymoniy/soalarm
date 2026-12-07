package com.sulaymoniy.soalarm.ring

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.DirectBoot
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.data.ChallengeSteps
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ui.ChallengeDemo
import com.sulaymoniy.soalarm.ui.DemoKind
import kotlinx.coroutines.delay

/**
 * How often each challenge's demo was shown before it started. Device-protected storage, so
 * it works when an alarm rings before the phone is unlocked.
 */
object DemoSeen {
    const val AUTO_TIMES = 3
    private const val PREFS = "challenge_demos"

    fun autoShow(context: Context, type: String): Boolean =
        DemoKind.of(type) != null && DirectBoot.prefs(context, PREFS).getInt(type, 0) < AUTO_TIMES

    fun bump(context: Context, type: String) {
        val p = DirectBoot.prefs(context, PREFS)
        p.edit { putInt(type, p.getInt(type, 0) + 1) }
    }
}

/** The setting the demo should show for this step (math level, push-ups, stairs). */
fun demoAmount(type: String, amount: Int): Int? =
    amount.takeIf { type in setOf(Challenge.MATH, Challenge.PUSHUPS, Challenge.SQUATS, Challenge.STAIRS) && it >= 0 }

private const val AUTO_START_MS = 3_000L

/**
 * Right after "Roger that!": the challenge's demo full-width with "Tap to start". Starts by
 * itself after 3 s; a tap anywhere starts it at once.
 */
@Composable
fun ChallengeDemoIntro(type: String, amount: Int, onStart: () -> Unit) {
    LaunchedEffect(type) {
        delay(AUTO_START_MS)
        onStart()
    }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .clickable(role = Role.Button, onClickLabel = str(R.string.demo_tap_to_start), onClick = onStart)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        val side = min(maxWidth, maxHeight * 0.55f)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(ChallengeSteps.title(type), fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            ChallengeDemo(type, side, amount = demoAmount(type, amount))
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(str(R.string.demo_tap_to_start), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Small "?" during a challenge: reopens its demo. Sits in its own row above the challenge (never
 * over it), and the "?" is sized in dp so the largest font setting can't push it out of its circle.
 */
@Composable
fun DemoHelpButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val glyph = with(androidx.compose.ui.platform.LocalDensity.current) { 22.dp.toSp() }
    Box(
        modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(start = 10.dp, top = 4.dp, bottom = 4.dp)
            .size(44.dp)
            .background(Color.White.copy(alpha = 0.12f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = str(R.string.demo_how) },
        contentAlignment = Alignment.Center,
    ) { Text("?", color = Color.White, fontSize = glyph, fontWeight = FontWeight.Bold) }
}

/** The demo over the running challenge; a tap anywhere goes back to it. */
@Composable
fun DemoHelpOverlay(type: String, amount: Int, onClose: () -> Unit) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color(0xE60B1026))
            .clickable(role = Role.Button, onClickLabel = str(R.string.demo_back), onClick = onClose)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        val side = min(maxWidth, maxHeight * 0.6f)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ChallengeDemo(type, side, amount = demoAmount(type, amount))
            Text(str(R.string.demo_back), color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center)
        }
    }
}
