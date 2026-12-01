package com.sulaymoniy.soalarm.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.RingExtras
import com.sulaymoniy.soalarm.data.Alarm
import com.sulaymoniy.soalarm.data.ChallengeSteps
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ring.RingIntro
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft

/** The phone the preview is drawn for, scaled down to the card. */
private val PHONE_W = 360.dp
private val PHONE_H = 780.dp

/**
 * The top of the alarm editor: the real ringing screen, scaled down into a phone-shaped card
 * (updates as the alarm changes), with the challenges in order and the sound beside it.
 * Tapping the phone opens the full preview.
 */
@Composable
fun EditorPreview(
    draft: Alarm,
    promise: String,
    soundName: String,
    previewing: Boolean,
    onPlay: () -> Unit,
    onOpenPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = remember(draft) { RingExtras.from(draft, preview = true) }
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth(0.4f)
                .aspectRatio(9f / 19.5f)
                .clip(RoundedCornerShape(18.dp))
                .border(BorderStroke(2.dp, DividerNavy), RoundedCornerShape(18.dp))
                .clickable(role = Role.Button, onClickLabel = str(R.string.preview_alarm), onClick = onOpenPreview)
                .semantics { contentDescription = str(R.string.preview_alarm) },
            contentAlignment = Alignment.Center,
        ) {
            val scale = maxWidth / PHONE_W
            // A picture for TalkBack too: its tiny buttons aren't read out (the frame is "Preview alarm").
            Box(Modifier.requiredSize(PHONE_W, PHONE_H).graphicsLayer { scaleX = scale; scaleY = scale }.clearAndSetSemantics { }) {
                RingIntro(
                    extras = extras,
                    promise = promise.ifBlank { str(R.string.preview_promise_placeholder) },
                    snoozesLeft = draft.snoozeMaxCount,
                    onRoger = {},
                    onSnooze = {},
                )
            }
            // The preview is a picture: taps go to the full preview, not its buttons.
            Box(Modifier.fillMaxSize().clickable(onClick = onOpenPreview).clearAndSetSemantics { })
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(str(R.string.wake_up_challenges), color = TextSoft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ChallengeSteps.of(draft).forEachIndexed { i, s ->
                    if (i > 0) Text("›", color = TextSoft, fontSize = 18.sp)
                    Text(ChallengeSteps.icon(s.type), fontSize = 22.sp)
                }
            }
            Text(str(R.string.sound), color = TextSoft, fontSize = 13.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(soundName, color = TextMain, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                FilledTonalIconButton(onClick = onPlay) { Text(if (previewing) "■" else "▶", fontWeight = FontWeight.Bold) }
            }
        }
    }
}
