package com.sulaymoniy.soalarm.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.AlarmSound
import com.sulaymoniy.soalarm.alarm.AlarmTime
import com.sulaymoniy.soalarm.alarm.PromiseReminder
import com.sulaymoniy.soalarm.alarm.SmartWake
import com.sulaymoniy.soalarm.i18n.L
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ring.ChallengeLabActivity
import com.sulaymoniy.soalarm.ring.Challenges
import com.sulaymoniy.soalarm.ring.WashTestActivity
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.sleep.NightSounds
import com.sulaymoniy.soalarm.sleep.SleepSummary
import com.sulaymoniy.soalarm.sleep.WindDown
import java.time.LocalTime

/*
 * Settings, one row per setting. A row shows the current value; tapping opens a bottom sheet
 * (short choices) or a sub-screen (Wind-down, Wake-up buddy).
 */

fun offOr(n: Int, text: (Int) -> String): String = if (n == 0) str(R.string.off_2) else text(n)

private fun secs(n: Int) = str(R.string.unit_s, n)
private fun mins(n: Int) = str(R.string.x_min, n)

/** Alarms: defaults for new alarms, and how the list looks. */
@Composable
fun AlarmsSection(prefs: Prefs, onPickSound: () -> Unit) {
    val context = LocalContext.current
    var volume by remember { mutableIntStateOf(prefs.defaultVolume) }
    var snooze by remember { mutableIntStateOf(prefs.defaultSnoozeMax) }
    var gentle by remember { mutableIntStateOf(prefs.defaultGentle) }
    var simpleList by remember { mutableStateOf(prefs.simpleList) }
    var waterClock by remember { mutableStateOf(prefs.waterClock) }
    var sheet by remember { mutableStateOf("") }
    SectionHeader(str(R.string.alarms), sticker = SettingsSticker.ALARMS)
    SettingsCard {
        ValueRow(str(R.string.default_sound), AlarmSound.name(context, prefs.defaultSoundUri), onClick = onPickSound)
        CardDivider()
        ValueRow(str(R.string.default_volume), "$volume%", onClick = { sheet = "volume" })
        CardDivider()
        ValueRow(str(R.string.default_snooze), offOr(snooze) { "$it×" }, onClick = { sheet = "snooze" })
        CardDivider()
        ValueRow(str(R.string.default_gentle_wake_up), offOr(gentle, ::secs), onClick = { sheet = "gentle" })
        CardDivider()
        // Extra loud is Pro: the free plan shows the badge and opens the paywall.
        val pro = com.sulaymoniy.soalarm.pro.rememberPro()
        var extraLoud by remember { mutableStateOf(com.sulaymoniy.soalarm.alarm.RingOptions.extraLoud(context)) }
        SwitchRow(
            str(R.string.extra_loud), extraLoud && pro,
            { want ->
                if (want && !pro) com.sulaymoniy.soalarm.pro.Paywall.open()
                else { extraLoud = want; com.sulaymoniy.soalarm.alarm.RingOptions.setExtraLoud(context, want) }
            },
            str(R.string.extra_loud_desc),
            leading = if (pro) null else ({ com.sulaymoniy.soalarm.pro.ProBadge() }),
        )
        CardDivider()
        var sayTime by remember { mutableStateOf(com.sulaymoniy.soalarm.alarm.RingOptions.sayTime(context)) }
        SwitchRow(
            str(R.string.speak_time), sayTime && pro,
            { want ->
                if (want && !pro) com.sulaymoniy.soalarm.pro.Paywall.open()
                else { sayTime = want; com.sulaymoniy.soalarm.alarm.RingOptions.setSayTime(context, want) }
            },
            str(R.string.speak_desc),
            leading = if (pro) null else ({ com.sulaymoniy.soalarm.pro.ProBadge() }),
        )
        CardDivider()
        var sayLabel by remember { mutableStateOf(com.sulaymoniy.soalarm.alarm.RingOptions.sayLabel(context)) }
        SwitchRow(
            str(R.string.speak_label), sayLabel && pro,
            { want ->
                if (want && !pro) com.sulaymoniy.soalarm.pro.Paywall.open()
                else { sayLabel = want; com.sulaymoniy.soalarm.alarm.RingOptions.setSayLabel(context, want) }
            },
            str(R.string.speak_desc),
            leading = if (pro) null else ({ com.sulaymoniy.soalarm.pro.ProBadge() }),
        )
        CardDivider()
        SwitchRow(str(R.string.simple_list), simpleList, { simpleList = it; prefs.simpleList = it }, str(R.string.a_plain_list_instead_of_floating))
        CardDivider()
        SwitchRow(str(R.string.water_clock_time_picker), waterClock, { waterClock = it; prefs.waterClock = it }, str(R.string.fill_a_glass_to_set_the))
    }
    when (sheet) {
        "volume" -> SliderSheet(str(R.string.default_volume), str(R.string.set_for_new_alarms), volume.toFloat(), 10f..100f, label = { "${it.toInt()}%" },
            onChange = { volume = it.toInt(); prefs.defaultVolume = volume }, onDismiss = { sheet = "" })
        "snooze" -> ChoiceSheet(str(R.string.default_snooze), str(R.string.how_many_snoozes_new_alarms_allow), (0..5).map { it to offOr(it) { n -> "$n×" } }, snooze,
            { snooze = it; prefs.defaultSnoozeMax = it }, { sheet = "" })
        "gentle" -> ChoiceSheet(str(R.string.default_gentle_wake_up), str(R.string.volume_rises_slowly_over_this_time), listOf(0, 15, 30, 60).map { it to offOr(it, ::secs) }, gentle,
            { gentle = it; prefs.defaultGentle = it }, { sheet = "" })
    }
}

/** Wake-up challenges: try them out, and the wake-up buddy. */
@Composable
fun ChallengesSection(prefs: Prefs, onBuddy: () -> Unit, onAccuracy: () -> Unit = {}) {
    val context = LocalContext.current
    var lab by remember { mutableStateOf(false) }
    SectionHeader(str(R.string.wake_up_challenges), sticker = SettingsSticker.CHALLENGES)
    SettingsCard {
        // Test screens (with their debug overlays and "Save frame"): debug builds and the accuracy kit.
        if (com.sulaymoniy.soalarm.stats.Attempts.kit) {
            ValueRow(str(R.string.accuracy_title), null, str(R.string.accuracy_row_desc), onClick = onAccuracy)
            CardDivider()
            ValueRow(str(R.string.challenge_lab), null, str(R.string.try_a_sensor_or_camera_challenge), onClick = { lab = true })
            CardDivider()
            ValueRow(str(R.string.test_wash_check), null, str(R.string.try_the_hand_washing_camera_check), onClick = {
                context.startActivity(Intent(context, WashTestActivity::class.java))
            })
            CardDivider()
        }
        ValueRow(str(R.string.buddy_title), prefs.buddyName.ifBlank { str(R.string.off_2) }, onClick = onBuddy)
    }
    if (lab) {
        SettingSheet(str(R.string.challenge_lab), str(R.string.try_a_sensor_or_camera_challenge), onDismiss = { lab = false }) {
            Challenges.NEW.forEach { kind ->
                ValueRow(kind.title, null, onClick = { lab = false; context.startActivity(ChallengeLabActivity.intent(context, kind.type)) })
            }
        }
    }
}

/** Sleep: wind-down, night sounds, smart wake, the bedtime promise reminder. */
@Composable
fun SleepSection(prefs: Prefs, onWindDown: () -> Unit) {
    val context = LocalContext.current
    var sounds by remember { mutableStateOf(NightSounds.enabled(context)) }
    var smart by remember { mutableIntStateOf(prefs.defaultSmartWake) }
    var remind by remember { mutableStateOf(PromiseReminder.enabled(context)) }
    var time by remember { mutableStateOf(PromiseReminder.time(context)) }
    var sheet by remember { mutableStateOf("") }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        prefs.nightSounds = ok
        sounds = ok
    }
    val windDownValue = if (!prefs.windDownOn) str(R.string.off_2) else {
        prefs.windDownFrom.takeIf { it > 0 }?.let {
            val t = java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())
            AlarmTime.formatTime(context, t.hour, t.minute)
        } ?: str(R.string.on_short)
    }
    SectionHeader(str(R.string.sleep), sticker = SettingsSticker.SLEEP)
    SettingsCard {
        ValueRow(str(R.string.wind_down_title), windDownValue, onClick = onWindDown)
        CardDivider()
        SwitchRow(str(R.string.night_sounds_diary), sounds, { want ->
            when {
                !want -> { prefs.nightSounds = false; sounds = false }
                // The night sounds diary is Pro.
                !com.sulaymoniy.soalarm.pro.ProStatus.isPro(context) -> com.sulaymoniy.soalarm.pro.Paywall.open()
                Permissions.granted(context, Manifest.permission.RECORD_AUDIO) -> { prefs.nightSounds = true; sounds = true }
                else -> askMic.launch(Manifest.permission.RECORD_AUDIO)
            }
        }, str(R.string.night_sounds_short))
        CardDivider()
        // Smart wake is Pro: the free plan shows the badge and opens the paywall.
        val pro = com.sulaymoniy.soalarm.pro.ProStatus.isPro(context)
        ValueRow(
            str(R.string.smart_wake_for_new_alarms), if (pro) offOr(smart, ::mins) else str(R.string.pro_badge),
            onClick = { if (pro) sheet = "smart" else com.sulaymoniy.soalarm.pro.Paywall.open() },
        )
        CardDivider()
        ValueRow(str(R.string.bedtime_promise_reminder), if (remind) AlarmTime.formatTime(context, time.hour, time.minute) else str(R.string.off_2), onClick = { sheet = "remind" })
        CardDivider()
        var nightDim by remember { mutableStateOf(prefs.nightDim) }
        SwitchRow(str(R.string.night_dim_title), nightDim, { nightDim = it; prefs.nightDim = it; com.sulaymoniy.soalarm.sleep.NightDim.changes.value++ }, str(R.string.night_dim_desc))
        CardDivider()
        ValueRow(str(R.string.how_sleep_tracking_works), null, onClick = { sheet = "how" })
    }
    when (sheet) {
        "smart" -> ChoiceSheet(str(R.string.smart_wake_for_new_alarms), str(R.string.ring_up_to_this_early_during), SmartWake.OPTIONS.map { it to offOr(it, ::mins) }, smart,
            { smart = it; prefs.defaultSmartWake = it }, { sheet = "" })
        "remind" -> SettingSheet(str(R.string.bedtime_promise_reminder), str(R.string.asks_for_one_goal_for_tomorrow), onDismiss = { sheet = "" }) {
            SwitchRow(str(R.string.bedtime_promise_reminder), remind, { remind = it; PromiseReminder.update(context, it, time) })
            if (remind) ValueRow(str(R.string.time), AlarmTime.formatTime(context, time.hour, time.minute), onClick = {
                TimePickerDialog(context, { _, h, m ->
                    time = LocalTime.of(h, m)
                    PromiseReminder.update(context, remind, time)
                }, time.hour, time.minute, DateFormat.is24HourFormat(context)).show()
            })
        }
        "how" -> AlertDialog(
            onDismissRequest = { sheet = "" },
            title = { Text(str(R.string.how_sleep_tracking_works)) },
            text = { Text(SleepSummary.EXPLANATION) },
            confirmButton = { TextButton(onClick = { sheet = "" }) { Text(str(R.string.close)) } },
        )
    }
}

/** Sub-screen: Wind-down on/off, sleep goal and how early. */
@Composable
fun WindDownPage(prefs: Prefs) {
    val context = LocalContext.current
    var on by remember { mutableStateOf(prefs.windDownOn) }
    var goal by remember { mutableIntStateOf(prefs.windDownGoalMin) }
    var lead by remember { mutableIntStateOf(prefs.windDownLeadMin) }
    var sheet by remember { mutableStateOf("") }
    fun apply() = WindDown.reschedule(context)
    SectionHeader(str(R.string.wind_down_title))
    SettingsCard {
        SwitchRow(str(R.string.wind_down_title), on, { on = it; prefs.windDownOn = it; apply() }, str(R.string.wind_down_desc))
        if (on) {
            CardDivider()
            ValueRow(str(R.string.wind_down_sleep_goal), str(R.string.x_h_x_min, goal / 60, goal % 60), onClick = { sheet = "goal" })
            CardDivider()
            ValueRow(str(R.string.wind_down_start_before), mins(lead), onClick = { sheet = "lead" })
        }
    }
    when (sheet) {
        "goal" -> ChoiceSheet(str(R.string.wind_down_sleep_goal), str(R.string.wind_down_goal_desc), listOf(420, 450, 480, 510, 540).map { it to str(R.string.x_h_x_min, it / 60, it % 60) }, goal,
            { goal = it; prefs.windDownGoalMin = it; apply() }, { sheet = "" })
        "lead" -> ChoiceSheet(str(R.string.wind_down_start_before), str(R.string.wind_down_desc), listOf(15, 30, 45, 60).map { it to mins(it) }, lead,
            { lead = it; prefs.windDownLeadMin = it; apply() }, { sheet = "" })
    }
}

/** Run: units, voice, stride, auto-pause. */
@Composable
fun RunSection(prefs: Prefs) {
    var miles by remember { mutableStateOf(prefs.runMiles) }
    var every by remember { mutableIntStateOf(prefs.runVoiceEveryM) }
    var vDist by remember { mutableStateOf(prefs.runVoiceDistance) }
    var vTime by remember { mutableStateOf(prefs.runVoiceTime) }
    var vPace by remember { mutableStateOf(prefs.runVoicePace) }
    var stride by remember { mutableFloatStateOf(prefs.strideM.toFloat()) }
    var autoPause by remember { mutableStateOf(prefs.runAutoPause) }
    var sheet by remember { mutableStateOf("") }
    val voices = listOf(1000 to str(R.string.every_km), 500 to str(R.string.every_0_5_km), 0 to str(R.string.off_2))
    SectionHeader(str(R.string.run), sticker = SettingsSticker.RUN)
    SettingsCard {
        ValueRow(str(R.string.units), if (miles) str(R.string.miles) else str(R.string.kilometres), onClick = { sheet = "units" })
        CardDivider()
        ValueRow(str(R.string.voice_updates), voices.first { it.first == every }.second, onClick = { sheet = "voice" })
        CardDivider()
        ValueRow(str(R.string.stride_length), str(R.string.unit_m, String.format(L.locale, "%.2f", stride)), onClick = { sheet = "stride" })
        CardDivider()
        SwitchRow(str(R.string.auto_pause), autoPause, { autoPause = it; prefs.runAutoPause = it }, str(R.string.pause_the_run_when_you_stop))
    }
    when (sheet) {
        "units" -> ChoiceSheet(str(R.string.units), str(R.string.kilometres_or_miles_for_distance_and), listOf(false to str(R.string.kilometres), true to str(R.string.miles)), miles,
            { miles = it; prefs.runMiles = it }, { sheet = "" })
        "voice" -> SettingSheet(str(R.string.voice_updates), str(R.string.spoken_during_a_run), onDismiss = { sheet = "" }) {
            voices.forEach { (m, l) -> ChoiceLine(l, every == m) { every = m; prefs.runVoiceEveryM = m } }
            if (every > 0) {
                SectionHeader(str(R.string.voice_says))
                SwitchRow(str(R.string.distance), vDist, { vDist = it; prefs.runVoiceDistance = it })
                SwitchRow(str(R.string.time), vTime, { vTime = it; prefs.runVoiceTime = it })
                SwitchRow(str(R.string.pace), vPace, { vPace = it; prefs.runVoicePace = it })
            }
        }
        "stride" -> SliderSheet(str(R.string.stride_length), str(R.string.used_for_indoor_runs_distance_steps), stride, 0.4f..1.4f, steps = 19,
            label = { str(R.string.unit_m, String.format(L.locale, "%.2f", it)) },
            onChange = { stride = (it * 20).toInt() / 20f; prefs.strideM = stride.toDouble() }, onDismiss = { sheet = "" })
    }
}

/** Language & region: the app language. */
@Composable
fun LanguageSection() {
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    var open by remember { mutableStateOf(false) }
    val current = remember { L.chosen(context) }
    fun name(tag: String) = when (tag) {
        "en" -> "English"
        "uz" -> "O'zbekcha"
        "ru" -> "Русский"
        else -> str(R.string.language_system)
    }
    SectionHeader(str(R.string.sec_language_region), sticker = SettingsSticker.LANGUAGE)
    SettingsCard {
        ValueRow(str(R.string.language), name(current), onClick = { open = true })
    }
    if (open && activity != null) {
        ChoiceSheet(str(R.string.language), str(R.string.language_desc), L.CHOICES.map { it to name(it) }, current, { tag ->
            if (tag != current) {
                // A run or sleep session keeps going: then only the screens restart.
                val busy = com.sulaymoniy.soalarm.run.RunService.state.value.status == com.sulaymoniy.soalarm.run.RunUi.Status.RUNNING ||
                    com.sulaymoniy.soalarm.sleep.SleepService.active.value ||
                    com.sulaymoniy.soalarm.alarm.RingState.ringingId.value != null
                L.set(activity, tag, restartProcess = !busy)
            }
        }, { open = false })
    }
}

/** "SoAlarm Pro": what Pro adds (opens the paywall). */
@Composable
fun ProRow() {
    SettingsCard {
        ValueRow(
            str(R.string.pro_title), null, str(R.string.pro_settings_sub),
            leading = { com.sulaymoniy.soalarm.pro.ProBadge() },
            onClick = { com.sulaymoniy.soalarm.pro.Paywall.open() },
        )
    }
}

/** "Why SoAlarm": a row right under the profile card that opens the story. */
@Composable
fun WhyStoryRow() {
    var story by remember { mutableStateOf(false) }
    SettingsCard {
        ValueRow(
            str(R.string.why_app), null, str(R.string.why_app_subtitle),
            leading = { Bubo(BuboMood.HAPPY, androidx.compose.ui.unit.Dp(34f), animate = false) },
            onClick = { story = true },
        )
    }
    if (story) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { story = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) { NoSharedTransitions { WhyStory(onboarding = false) { story = false } } }
    }
}

/** About: version and credits. */
@Composable
fun AboutSection(onShowIntro: () -> Unit = {}) {
    val context = LocalContext.current
    var credits by remember { mutableStateOf(false) }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?" }
    SectionHeader(str(R.string.about), sticker = SettingsSticker.ABOUT)
    SettingsCard {
        ValueRow(str(R.string.version), version)
        CardDivider()
        ValueRow(str(R.string.about_contact), null, com.sulaymoniy.soalarm.Features.SUPPORT_EMAIL, onClick = {
            val mail = Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:" + com.sulaymoniy.soalarm.Features.SUPPORT_EMAIL))
                .putExtra(Intent.EXTRA_SUBJECT, "SoAlarm")
            try {
                context.startActivity(mail)
            } catch (_: android.content.ActivityNotFoundException) {
                // No email app: copy the address instead.
                context.getSystemService(android.content.ClipboardManager::class.java)
                    ?.setPrimaryClip(android.content.ClipData.newPlainText("email", com.sulaymoniy.soalarm.Features.SUPPORT_EMAIL))
                android.widget.Toast.makeText(context, str(R.string.email_copied), android.widget.Toast.LENGTH_SHORT).show()
            }
        })
        CardDivider()
        ValueRow(str(R.string.show_intro_again), null, onClick = onShowIntro)
        CardDivider()
        ValueRow(str(R.string.credits), null, str(R.string.wallpaper_images_nasa_public_domain_and), onClick = { credits = true })
    }
    if (credits) {
        val text = remember { runCatching { context.assets.open("wallpapers/CREDITS.md").bufferedReader().readText() }.getOrDefault("") }
        SettingSheet(str(R.string.credits), null, onDismiss = { credits = false }) {
            Text(str(R.string.maps_openstreetmap_contributors_openstreetmap_or))
            Text(str(R.string.font_barlow_condensed_the_barlow_project))
            Text(str(R.string.font_cormorant_credit))
            Text(str(R.string.material_symbols_credit))
            Text(str(R.string.ml_models_credit))
            Text(text, color = com.sulaymoniy.soalarm.ui.theme.TextSoft)
        }
    }
}
