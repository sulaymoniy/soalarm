package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.alarm.StreakResult
import com.sulaymoniy.soalarm.ui.SteamStreak
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Full-screen streak moment after the first real alarm of the day: the steam puffs up from
 * the badge, the number counts up from N−1 to N with a small bounce, and a light tick. It
 * stays about 3 s, then "Continue" appears (tapping anywhere also closes). A broken streak
 * shows a single faint grey wisp and "Start again today."
 */
@Composable
fun StreakCelebration(result: StreakResult, promise: String?, onClose: () -> Unit) {
    var ready by remember { mutableStateOf(false) }
    var stay by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val logs by remember { com.sulaymoniy.soalarm.data.AlarmDatabase.get(context).wakeLogDao().observeAll() }
        .collectAsState(initial = emptyList())
    LaunchedEffect(Unit) {
        com.sulaymoniy.soalarm.sound.SoAlarmSounds.playJingle(context)
        // A short moment, then on with the day (and never left on the lock screen).
        delay(1_500)
        ready = true
        delay(4_500)
        if (!stay) onClose()
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(NightGradient)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            com.sulaymoniy.soalarm.ui.Bubo(if (result.broken) com.sulaymoniy.soalarm.ui.BuboMood.SAD else com.sulaymoniy.soalarm.ui.BuboMood.CHEERING, 72.dp)
            SteamStreak(count = result.current, size = 220.dp, animate = true, celebrate = !result.broken)
            // One short line, never a wall of stats: a new soap if one was earned, else the promise.
            val line = result.newSoap?.let { str(R.string.bar_used_up_new_soap_unlocked, it) }
                ?: promise?.let { str(R.string.today_you_promised_x, it) }
            if (line != null) {
                Text(
                    line,
                    color = if (result.newSoap != null) FirstLight else Color.White.copy(alpha = 0.85f),
                    fontWeight = if (result.newSoap != null) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
            Spacer(Modifier.height(36.dp))
            Box(Modifier.height(56.dp)) {
                if (ready) {
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = FirstLight, contentColor = Color(0xFF2A1708)),
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                    ) { Text(str(R.string.continue_text), fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                }
            }
            if (ready && com.sulaymoniy.soalarm.buddy.Buddy.isSet(context)) {
                Button(
                    onClick = {
                        stay = true
                        com.sulaymoniy.soalarm.buddy.Buddy.open(context, com.sulaymoniy.soalarm.buddy.Buddy.upMessage(context, java.time.ZonedDateTime.now(), result.current))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = com.sulaymoniy.soalarm.ui.theme.RogerNavy, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(50.dp),
                ) { Text(str(R.string.buddy_tell_x, com.sulaymoniy.soalarm.settings.Prefs.get(context).buddyName), fontWeight = FontWeight.SemiBold) }
            }
            if (ready) {
                com.sulaymoniy.soalarm.share.ShareCardButton(
                    card = {
                        val level = com.sulaymoniy.soalarm.data.Levels.wakeProgress(logs).level
                        com.sulaymoniy.soalarm.share.ShareCards.Card.Streak(result.current, level.name, level.color.toInt())
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    color = Color.White,
                    onOpen = { stay = true },
                )
            }
        }
    }
}
