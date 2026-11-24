package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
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
    SettingsGroup(str(R.string.alarms))
    SettingItem(str(R.string.default_sound), AlarmSound.name(context, prefs.defaultSoundUri) + str(R.string.for_new_alarms), onClick = onPickSound) { Text("›") }
    SettingItem(str(R.string.default_volume), str(R.string.x_pct_pct_for_new_alarms, volume))
    Slider(value = volume.toFloat(), onValueChange = { volume = it.toInt(); prefs.defaultVolume = volume }, valueRange = 10f..100f, modifier = Modifier.padding(horizontal = 16.dp))
    SettingItem(str(R.string.default_snooze), str(R.string.how_many_snoozes_new_alarms_allow))
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (0..5).forEach { n -> FilterChip(selected = snooze == n, onClick = { snooze = n; prefs.defaultSnoozeMax = n }, label = { Text(if (n == 0) "Off" else "$n×") }) }
    }
    SettingItem(str(R.string.default_gentle_wake_up), str(R.string.volume_rises_slowly_over_this_time))
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0, 15, 30, 60).forEach { s -> FilterChip(selected = gentle == s, onClick = { gentle = s; prefs.defaultGentle = s }, label = { Text(if (s == 0) "Off" else "$s s") }) }
    }
    SettingItem(str(R.string.simple_list), str(R.string.a_plain_list_instead_of_floating)) {
        Switch(checked = simpleList, onCheckedChange = { simpleList = it; prefs.simpleList = it })
    }
    SettingItem(str(R.string.water_clock_time_picker), str(R.string.fill_a_glass_to_set_the)) {
        Switch(checked = waterClock, onCheckedChange = { waterClock = it; prefs.waterClock = it })
    }
}

/** Sleep: night sounds, smart wake default, bedtime promise reminder. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepSettingsGroup(prefs: Prefs) {
    WindDownSettings(prefs)
    val context = LocalContext.current
    var sounds by remember { mutableStateOf(NightSounds.enabled(context)) }
    var smart by remember { mutableIntStateOf(prefs.defaultSmartWake) }
    var remind by remember { mutableStateOf(PromiseReminder.enabled(context)) }
    var time by remember { mutableStateOf(PromiseReminder.time(context)) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        prefs.nightSounds = ok
        sounds = ok
    }
    SettingsGroup(str(R.string.sleep))
    SettingItem(str(R.string.night_sounds_diary), NightSounds.EXPLANATION) {
        Switch(checked = sounds, onCheckedChange = { want ->
            when {
                !want -> { prefs.nightSounds = false; sounds = false }
                Permissions.granted(context, Manifest.permission.RECORD_AUDIO) -> { prefs.nightSounds = true; sounds = true }
                else -> askMic.launch(Manifest.permission.RECORD_AUDIO)
            }
        })
    }
    SettingItem(str(R.string.smart_wake_for_new_alarms), str(R.string.ring_up_to_this_early_during))
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SmartWake.OPTIONS.forEach { m -> FilterChip(selected = smart == m, onClick = { smart = m; prefs.defaultSmartWake = m }, label = { Text(if (m == 0) "Off" else "$m min") }) }
    }
    SettingItem(
        str(R.string.bedtime_promise_reminder),
        if (remind) str(R.string.every_evening_at_x_tap_to, AlarmTime.formatTime(context, time.hour, time.minute)) else str(R.string.off_2),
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
    SettingItem(str(R.string.how_sleep_tracking_works), SleepSummary.EXPLANATION)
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
    SettingsGroup(str(R.string.run))
    SettingItem(str(R.string.units), str(R.string.kilometres_or_miles_for_distance_and))
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !miles, onClick = { miles = false; prefs.runMiles = false }, label = { Text("km") })
        FilterChip(selected = miles, onClick = { miles = true; prefs.runMiles = true }, label = { Text("mi") })
    }
    SettingItem(str(R.string.voice_updates), str(R.string.spoken_during_a_run))
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(1000 to str(R.string.every_km), 500 to str(R.string.every_0_5_km), 0 to str(R.string.off_2)).forEach { (m, l) ->
            FilterChip(selected = every == m, onClick = { every = m; prefs.runVoiceEveryM = m }, label = { Text(l) })
        }
    }
    if (every > 0) {
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = vDist, onCheckedChange = { vDist = it; prefs.runVoiceDistance = it }); Text(str(R.string.distance))
            Checkbox(checked = vTime, onCheckedChange = { vTime = it; prefs.runVoiceTime = it }); Text(str(R.string.time))
            Checkbox(checked = vPace, onCheckedChange = { vPace = it; prefs.runVoicePace = it }); Text(str(R.string.pace))
        }
    }
    SettingItem(str(R.string.stride_length), str(R.string.used_for_indoor_runs_distance_steps))
    OutlinedTextField(
        value = stride,
        onValueChange = { v -> stride = v.take(5); v.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.3..1.6 }?.let { prefs.strideM = it } },
        label = { Text("Metres") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    SettingItem(str(R.string.auto_pause), str(R.string.pause_the_run_when_you_stop)) {
        Switch(checked = autoPause, onCheckedChange = { autoPause = it; prefs.runAutoPause = it })
    }
}

/** Challenges: the test modes. */
@Composable
fun ChallengeSettingsGroup() {
    val context = LocalContext.current
    var lab by remember { mutableStateOf(false) }
    SettingsGroup(str(R.string.challenges))
    SettingItem(str(R.string.challenge_lab), str(R.string.try_a_sensor_or_camera_challenge), onClick = { lab = true }) { Text("›") }
    SettingItem(str(R.string.test_wash_check), str(R.string.try_the_hand_washing_camera_check), onClick = {
        context.startActivity(Intent(context, WashTestActivity::class.java))
    }) { Text("›") }
    if (lab) {
        AlertDialog(
            onDismissRequest = { lab = false },
            title = { Text(str(R.string.challenge_lab)) },
            text = {
                Column {
                    Challenges.NEW.forEach { kind ->
                        TextButton(onClick = { lab = false; context.startActivity(ChallengeLabActivity.intent(context, kind.type)) }) { Text(kind.title) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { lab = false }) { Text(str(R.string.close)) } },
        )
    }
}

/** Settings → Sleep → Wind-down: on/off, sleep goal, how early. */
@Composable
fun WindDownSettings(prefs: Prefs) {
    val context = LocalContext.current
    var on by remember { mutableStateOf(prefs.windDownOn) }
    var goal by remember { mutableIntStateOf(prefs.windDownGoalMin) }
    var lead by remember { mutableIntStateOf(prefs.windDownLeadMin) }
    val from = remember(on, goal, lead) {
        if (prefs.windDownFrom > 0) java.time.Instant.ofEpochMilli(prefs.windDownFrom).atZone(java.time.ZoneId.systemDefault()) else null
    }
    SettingItem(
        str(R.string.wind_down_title),
        if (on && from != null) str(R.string.wind_down_tonight_at, AlarmTime.formatTime(context, from.hour, from.minute)) else str(R.string.wind_down_desc),
    ) {
        Switch(checked = on, onCheckedChange = {
            on = it
            prefs.windDownOn = it
            com.sulaymoniy.soalarm.sleep.WindDown.reschedule(context)
        })
    }
    if (on) {
        Text(str(R.string.wind_down_sleep_goal), color = TextSoft, modifier = Modifier.padding(start = 16.dp))
        FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(420, 450, 480, 510, 540).forEach { m ->
                FilterChip(selected = goal == m, onClick = {
                    goal = m
                    prefs.windDownGoalMin = m
                    com.sulaymoniy.soalarm.sleep.WindDown.reschedule(context)
                }, label = { Text(str(R.string.x_h_x_min, m / 60, m % 60)) })
            }
        }
        Text(str(R.string.wind_down_start_before), color = TextSoft, modifier = Modifier.padding(start = 16.dp))
        FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 30, 45, 60).forEach { m ->
                FilterChip(selected = lead == m, onClick = {
                    lead = m
                    prefs.windDownLeadMin = m
                    com.sulaymoniy.soalarm.sleep.WindDown.reschedule(context)
                }, label = { Text(str(R.string.x_min, m)) })
            }
        }
    }
}

/** Language: System / English / O'zbekcha / Русский (per-app language). */
@Composable
fun LanguageGroup() {
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    var open by remember { mutableStateOf(false) }
    val current = remember { com.sulaymoniy.soalarm.i18n.L.chosen(context) }
    fun name(tag: String) = when (tag) {
        "en" -> "English"
        "uz" -> "O'zbekcha"
        "ru" -> "Русский"
        else -> str(R.string.language_system)
    }
    SettingsGroup(str(R.string.language))
    SettingItem(str(R.string.language), name(current), onClick = { open = true }) { Text("›") }
    if (open && activity != null) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(str(R.string.language)) },
            text = {
                Column {
                    com.sulaymoniy.soalarm.i18n.L.CHOICES.forEach { tag ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                open = false
                                if (tag != current) {
                                    // A run or sleep session keeps going: then only the screens restart.
                                    val busy = com.sulaymoniy.soalarm.run.RunService.state.value.status == com.sulaymoniy.soalarm.run.RunUi.Status.RUNNING ||
                                        com.sulaymoniy.soalarm.sleep.SleepService.active.value ||
                                        com.sulaymoniy.soalarm.alarm.RingState.ringingId.value != null
                                    com.sulaymoniy.soalarm.i18n.L.set(activity, tag, restartProcess = !busy)
                                }
                            }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.RadioButton(selected = tag == current, onClick = null)
                            Text(name(tag), modifier = Modifier.padding(start = 12.dp), fontSize = androidx.compose.ui.unit.TextUnit(18f, androidx.compose.ui.unit.TextUnitType.Sp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(str(R.string.cancel)) } },
        )
    }
}

/** About: version and credits. */
@Composable
fun AboutGroup() {
    val context = LocalContext.current
    var credits by remember { mutableStateOf(false) }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?" }
    SettingsGroup(str(R.string.about))
    SettingItem(str(R.string.version), str(R.string.soalarm_x, version))
    SettingItem(str(R.string.credits), str(R.string.wallpaper_images_nasa_public_domain_and), onClick = { credits = true }) { Text("›") }
    if (credits) {
        val text = remember { runCatching { context.assets.open("wallpapers/CREDITS.md").bufferedReader().readText() }.getOrDefault("") }
        AlertDialog(
            onDismissRequest = { credits = false },
            title = { Text(str(R.string.credits)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(str(R.string.maps_openstreetmap_contributors_openstreetmap_or))
                    Text(str(R.string.font_barlow_condensed_the_barlow_project))
                    Text(text, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { credits = false }) { Text(str(R.string.close)) } },
        )
    }
}
