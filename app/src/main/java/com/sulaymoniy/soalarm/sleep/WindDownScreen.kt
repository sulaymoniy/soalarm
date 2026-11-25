package com.sulaymoniy.soalarm.sleep

import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.PromiseReminder
import com.sulaymoniy.soalarm.alarm.PromiseStore
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ui.BreathingScreen
import com.sulaymoniy.soalarm.ui.rememberGoodNight
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

/**
 * The guided wind-down, every step skippable: how much sleep you'd get now → tomorrow's
 * promise → the breathing bubble → Good night (starts the sleep session).
 */
@Composable
fun WindDownScreen(onClose: () -> Unit, onSleeping: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableIntStateOf(0) }
    val goodNight = rememberGoodNight(onStarted = onSleeping)
    val next by produceState<ZonedDateTime?>(null) { value = WindDown.nextAlarm(context) }
    if (step == 2) {
        BreathingScreen(onDone = { step = 3 })
        return
    }
    if (step == 1) {
        com.sulaymoniy.soalarm.ui.PromiseEditorScreen(
            initial = remember { PromiseReminder.current(context).orEmpty() },
            onDone = { text ->
                if (text.isNotBlank()) scope.launch { PromiseReminder.savePromise(context, text) }
                step = 2
            },
            onCancel = { step = 2 },
        )
        return
    }
    Box(Modifier.fillMaxSize().background(NightGradient)) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(str(R.string.wind_down_step, step + 1, 4), color = TextSoft, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose) { Text(str(R.string.close), color = TextSoft) }
            }
            Spacer(Modifier.weight(1f))
            when (step) {
                0 -> {
                    Text(str(R.string.wind_down_title), color = FirstLight, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        next?.let { str(R.string.wind_down_if_you_sleep_now, WindDown.hm(WindDown.sleepIfNow(ZonedDateTime.now(), it))) }
                            ?: str(R.string.no_alarm_set),
                        color = TextMain, fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.weight(1f))
                    Button(onClick = { step = 1 }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(str(R.string.wind_down_next), fontSize = 18.sp) }
                }
                1 -> {
                    var text by remember { mutableStateOf(PromiseReminder.current(context).orEmpty()) }
                    Text(str(R.string.tomorrow_s_promise), color = TextMain, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text(str(R.string.one_goal_for_tomorrow_you_ll), color = TextSoft, textAlign = TextAlign.Center)
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(PromiseStore.MAX_LENGTH) },
                        placeholder = { Text(str(R.string.e_g_run_5_km_before)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            if (text.isNotBlank()) scope.launch { PromiseReminder.savePromise(context, text) }
                            step = 2
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) { Text(str(if (text.isNotBlank()) R.string.save else R.string.wind_down_skip), fontSize = 18.sp) }
                }
                else -> {
                    Text("🌙", fontSize = 64.sp)
                    Text(str(R.string.wind_down_ready), color = TextMain, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.weight(1f))
                    Button(onClick = { if (SleepService.active.value) onSleeping() else goodNight() }, modifier = Modifier.fillMaxWidth().height(60.dp)) {
                        Text(str(R.string.good_night_3), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (step < 3) TextButton(onClick = { step++ }) { Text(str(R.string.wind_down_skip), color = TextSoft) }
        }
    }
}
