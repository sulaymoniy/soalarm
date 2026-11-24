package com.sulaymoniy.soalarm.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sulaymoniy.soalarm.alarm.AlarmSound
import com.sulaymoniy.soalarm.alarm.AlarmTime
import com.sulaymoniy.soalarm.alarm.PromiseReminder
import com.sulaymoniy.soalarm.alarm.SmartWake
import com.sulaymoniy.soalarm.ring.ChallengeLabActivity
import com.sulaymoniy.soalarm.ring.Challenges
import com.sulaymoniy.soalarm.ring.WashTestActivity
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.sleep.NightSounds
import com.sulaymoniy.soalarm.sleep.SleepSummary
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import java.time.LocalTime

/** A group heading in Settings. */
@Composable
fun SettingsGroup(title: String) {
    HorizontalDivider(Modifier.padding(top = 8.dp))
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

/** One plain setting: a title, a one-line description, and its control on the right. */
@Composable
fun SettingItem(title: String, description: String, onClick: (() -> Unit)? = null, control: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodySmall, color = TextSoft)
        }
        control()
    }
}

/** Alarms: defaults for new alarms, and how the list looks. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlarmSettingsGroup(prefs: Prefs, onPickSound: () -> Unit) {
    val context = LocalContext.current
    var volume by remember { mutableIntStateOf(prefs.defaultVolume) }
    var snooze by remember { mutableIntStateOf(prefs.defaultSnoozeMax) }
    var gentle by remember { mutableIntStateOf(prefs.defaultGentle) }
    var simpleList by remember { mutableStateOf(prefs.simpleList) }
    var waterClock by remember { mutableStateOf(prefs.waterClock) }
    SettingsGroup("Alarms")
    SettingItem("Default sound", AlarmSound.name(context, prefs.defaultSoundUri) + " · for new alarms", onClick = onPickSound) { Text("›") }
    SettingItem("Default volume", "$volume% · for new alarms")
    Slider(value = volume.toFloat(), onValueChange = { volume = it.toInt(); prefs.defaultVolume = volume }, valueRange = 10f..100f, modifier = Modifier.padding(horizontal = 16.dp))
    SettingItem("Default snooze", "How many snoozes new alarms allow (Off = none).")
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (0..5).forEach { n -> FilterChip(selected = snooze == n, onClick = { snooze = n; prefs.defaultSnoozeMax = n }, label = { Text(if (n == 0) "Off" else "$n×") }) }
    }
    SettingItem("Default gentle wake-up", "Volume rises slowly over this time.")
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0, 15, 30, 60).forEach { s -> FilterChip(selected = gentle == s, onClick = { gentle = s; prefs.defaultGentle = s }, label = { Text(if (s == 0) "Off" else "$s s") }) }
    }
    SettingItem("Simple list", "A plain list instead of floating bubbles.") {
        Switch(checked = simpleList, onCheckedChange = { simpleList = it; prefs.simpleList = it })
    }
    SettingItem("Water clock time picker", "Fill a glass to set the time. Off = the usual clock.") {
        Switch(checked = waterClock, onCheckedChange = { waterClock = it; prefs.waterClock = it })
    }
}

/** Sleep: night sounds, smart wake default, bedtime promise reminder. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepSettingsGroup(prefs: Prefs) {
    val context = LocalContext.current
    var sounds by remember { mutableStateOf(NightSounds.enabled(context)) }
    var smart by remember { mutableIntStateOf(prefs.defaultSmartWake) }
    var remind by remember { mutableStateOf(PromiseReminder.enabled(context)) }
    var time by remember { mutableStateOf(PromiseReminder.time(context)) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        prefs.nightSounds = ok
        sounds = ok
    }
    SettingsGroup("Sleep")
    SettingItem("Night sounds diary", NightSounds.EXPLANATION) {
        Switch(checked = sounds, onCheckedChange = { want ->
            when {
                !want -> { prefs.nightSounds = false; sounds = false }
                Permissions.granted(context, Manifest.permission.RECORD_AUDIO) -> { prefs.nightSounds = true; sounds = true }
                else -> askMic.launch(Manifest.permission.RECORD_AUDIO)
            }
        })
    }
    SettingItem("Smart wake for new alarms", "Ring up to this early during light sleep (needs Good night).")
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SmartWake.OPTIONS.forEach { m -> FilterChip(selected = smart == m, onClick = { smart = m; prefs.defaultSmartWake = m }, label = { Text(if (m == 0) "Off" else "$m min") }) }
    }
    SettingItem(
        "Bedtime promise reminder",
        if (remind) "Every evening at ${AlarmTime.formatTime(context, time.hour, time.minute)}. Tap to change the time." else "Off",
        onClick = {
            if (remind) {
                TimePickerDialog(context, { _, h, m ->
                    time = LocalTime.of(h, m)
                    PromiseReminder.update(context, remind, time)
                }, time.hour, time.minute, DateFormat.is24HourFormat(context)).show()
            }
        },
    ) {
        Switch(checked = remind, onCheckedChange = { remind = it; PromiseReminder.update(context, it, time) })
    }
    SettingItem("How sleep tracking works", SleepSummary.EXPLANATION)
}

/** Run: units, voice updates, stride, auto-pause. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RunSettingsGroup(prefs: Prefs) {
    var miles by remember { mutableStateOf(prefs.runMiles) }
    var every by remember { mutableIntStateOf(prefs.runVoiceEveryM) }
    var vDist by remember { mutableStateOf(prefs.runVoiceDistance) }
    var vTime by remember { mutableStateOf(prefs.runVoiceTime) }
    var vPace by remember { mutableStateOf(prefs.runVoicePace) }
    var stride by remember { mutableStateOf(prefs.strideM.toString()) }
    var autoPause by remember { mutableStateOf(prefs.runAutoPause) }
    SettingsGroup("Run")
    SettingItem("Units", "Kilometres or miles for distance and pace.")
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !miles, onClick = { miles = false; prefs.runMiles = false }, label = { Text("km") })
        FilterChip(selected = miles, onClick = { miles = true; prefs.runMiles = true }, label = { Text("mi") })
    }
    SettingItem("Voice updates", "Spoken during a run.")
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(1000 to "Every km", 500 to "Every 0.5 km", 0 to "Off").forEach { (m, l) ->
            FilterChip(selected = every == m, onClick = { every = m; prefs.runVoiceEveryM = m }, label = { Text(l) })
        }
    }
    if (every > 0) {
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = vDist, onCheckedChange = { vDist = it; prefs.runVoiceDistance = it }); Text("Distance")
            Checkbox(checked = vTime, onCheckedChange = { vTime = it; prefs.runVoiceTime = it }); Text("Time")
            Checkbox(checked = vPace, onCheckedChange = { vPace = it; prefs.runVoicePace = it }); Text("Pace")
        }
    }
    SettingItem("Stride length", "Used for indoor runs: distance = steps × stride.")
    OutlinedTextField(
        value = stride,
        onValueChange = { v -> stride = v.take(5); v.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.3..1.6 }?.let { prefs.strideM = it } },
        label = { Text("Metres") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    SettingItem("Auto-pause", "Pause the run when you stop moving for 10 s.") {
        Switch(checked = autoPause, onCheckedChange = { autoPause = it; prefs.runAutoPause = it })
    }
}

/** Challenges: the test modes. */
@Composable
fun ChallengeSettingsGroup() {
    val context = LocalContext.current
    var lab by remember { mutableStateOf(false) }
    SettingsGroup("Challenges")
    SettingItem("Challenge Lab", "Try a sensor or camera challenge without an alarm.", onClick = { lab = true }) { Text("›") }
    SettingItem("Test wash check", "Try the hand-washing camera check.", onClick = {
        context.startActivity(Intent(context, WashTestActivity::class.java))
    }) { Text("›") }
    if (lab) {
        AlertDialog(
            onDismissRequest = { lab = false },
            title = { Text("Challenge Lab") },
            text = {
                Column {
                    Challenges.NEW.forEach { kind ->
                        TextButton(onClick = { lab = false; context.startActivity(ChallengeLabActivity.intent(context, kind.type)) }) { Text(kind.title) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { lab = false }) { Text("Close") } },
        )
    }
}

/** About: version and credits. */
@Composable
fun AboutGroup() {
    val context = LocalContext.current
    var credits by remember { mutableStateOf(false) }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?" }
    SettingsGroup("About")
    SettingItem("Version", "SoAlarm $version")
    SettingItem("Credits", "Wallpaper images (NASA, public domain) and map data © OpenStreetMap contributors.", onClick = { credits = true }) { Text("›") }
    if (credits) {
        val text = remember { runCatching { context.assets.open("wallpapers/CREDITS.md").bufferedReader().readText() }.getOrDefault("") }
        AlertDialog(
            onDismissRequest = { credits = false },
            title = { Text("Credits") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Maps: © OpenStreetMap contributors (openstreetmap.org/copyright).\n")
                    Text("Font: Barlow Condensed © The Barlow Project Authors, SIL Open Font License 1.1.\n")
                    Text(text, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { credits = false }) { Text("Close") } },
        )
    }
}
