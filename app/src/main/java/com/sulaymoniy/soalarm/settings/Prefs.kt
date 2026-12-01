package com.sulaymoniy.soalarm.settings

import android.content.Context
import androidx.core.content.edit

/**
 * The user's choices for the opt-in alarm-protection features. Stored on the phone;
 * nothing leaves the device.
 *
 * A toggle being "on" here is the user's intent. Whether the feature can actually act
 * also depends on the matching system permission (accessibility service enabled, or
 * device admin active), which is checked separately in [Protection].
 */
class Prefs private constructor(private val sp: android.content.SharedPreferences) {

    /** Close the power menu while an alarm is ringing (needs the accessibility service). */
    var preventPowerOff: Boolean
        get() = sp.getBoolean(KEY_POWER_OFF, false)
        set(value) = sp.edit { putBoolean(KEY_POWER_OFF, value) }

    /** Keep SoAlarm from being uninstalled (needs device admin to be active). */
    var preventUninstall: Boolean
        get() = sp.getBoolean(KEY_UNINSTALL, false)
        set(value) = sp.edit { putBoolean(KEY_UNINSTALL, value) }

    /** The user ticked the manual "Never sleeping apps" step (Samsung only). */
    var samsungNeverSleepDone: Boolean
        get() = sp.getBoolean(KEY_SAMSUNG_SLEEP, false)
        set(value) = sp.edit { putBoolean(KEY_SAMSUNG_SLEEP, value) }

    /** Classic card list instead of soap bubbles on the alarm list. */
    var simpleList: Boolean
        get() = sp.getBoolean(KEY_SIMPLE_LIST, false)
        set(value) = sp.edit { putBoolean(KEY_SIMPLE_LIST, value) }

    /** The optional water-glass time picker in the alarm editor (off by default). */
    var waterClock: Boolean
        get() = sp.getBoolean(KEY_WATER_CLOCK, false)
        set(value) = sp.edit { putBoolean(KEY_WATER_CLOCK, value) }

    /** Treadmill stride length in metres. */
    var strideM: Double
        get() = sp.getFloat(KEY_STRIDE, 0.75f).toDouble()
        set(value) = sp.edit { putFloat(KEY_STRIDE, value.toFloat()) }

    /** Weekly run streak target: runs per week. */
    var runsPerWeek: Int
        get() = sp.getInt(KEY_RUNS_PER_WEEK, 3)
        set(value) = sp.edit { putInt(KEY_RUNS_PER_WEEK, value) }

    /** "Prevent power-off" setup: Accessibility was opened once / App info was opened (restricted settings). */
    var powerTriedAccessibility: Boolean
        get() = sp.getBoolean("power_tried_accessibility", false)
        set(value) = sp.edit { putBoolean("power_tried_accessibility", value) }
    var powerOpenedAppInfo: Boolean
        get() = sp.getBoolean("power_opened_app_info", false)
        set(value) = sp.edit { putBoolean("power_opened_app_info", value) }

    /** The user agreed to the accessibility disclosure for "Prevent power-off". */
    var powerConsent: Boolean
        get() = sp.getBoolean("power_consent", false)
        set(value) = sp.edit { putBoolean("power_consent", value) }

    /** Send crash reports to Crashlytics (crashes only; on by default, Settings → Privacy). */
    var sendCrashReports: Boolean
        get() = sp.getBoolean("send_crash_reports", true)
        set(value) = sp.edit { putBoolean("send_crash_reports", value) }

    /** Include GPS routes of runs in the cloud backup (off by default). */
    var backupRoutes: Boolean
        get() = sp.getBoolean("backup_routes", false)
        set(value) = sp.edit { putBoolean("backup_routes", value) }

    /** Achievements already seen (null = the screen was never opened). */
    var achievementsSeen: Set<String>?
        get() = if (sp.contains("achievements_seen")) sp.getStringSet("achievements_seen", emptySet())!!.toSet() else null
        set(value) = sp.edit { putStringSet("achievements_seen", value ?: emptySet()) }

    /** The "Why SoAlarm" story was shown (in onboarding, or once after the update). */
    var storySeen: Boolean
        get() = sp.getBoolean("story_seen", false)
        set(value) = sp.edit { putBoolean("story_seen", value) }

    /** The first-launch intro was shown (or skipped). */
    var onboardingDone: Boolean
        get() = sp.getBoolean("onboarding_done", false)
        set(value) = sp.edit { putBoolean("onboarding_done", value) }

    /** The sleep-tracking explanation was shown once. */
    var sleepExplained: Boolean
        get() = sp.getBoolean(KEY_SLEEP_EXPLAINED, false)
        set(value) = sp.edit { putBoolean(KEY_SLEEP_EXPLAINED, value) }

    /** Optional night sounds diary (off by default; needs the microphone). */
    var nightSounds: Boolean
        get() = sp.getBoolean(KEY_NIGHT_SOUNDS, false)
        set(value) = sp.edit { putBoolean(KEY_NIGHT_SOUNDS, value) }

    // ---- Defaults for new alarms ----
    var defaultSoundUri: String?
        get() = sp.getString("default_sound", null)
        set(value) = sp.edit { putString("default_sound", value) }

    var defaultVolume: Int
        get() = sp.getInt("default_volume", 100)
        set(value) = sp.edit { putInt("default_volume", value) }

    var defaultSnoozeMax: Int
        get() = sp.getInt("default_snooze_max", 3)
        set(value) = sp.edit { putInt("default_snooze_max", value) }

    var defaultGentle: Int
        get() = sp.getInt("default_gentle", 60)
        set(value) = sp.edit { putInt("default_gentle", value) }

    var defaultSmartWake: Int
        get() = sp.getInt("default_smart_wake", 0)
        set(value) = sp.edit { putInt("default_smart_wake", value) }

    // ---- Run ----
    var runMiles: Boolean
        get() = sp.getBoolean("run_miles", false)
        set(value) = sp.edit { putBoolean("run_miles", value) }

    /** Voice updates every this many metres (0 = off). */
    var runVoiceEveryM: Int
        get() = sp.getInt("run_voice_every", 1000)
        set(value) = sp.edit { putInt("run_voice_every", value) }

    var runVoiceDistance: Boolean
        get() = sp.getBoolean("run_voice_distance", true)
        set(value) = sp.edit { putBoolean("run_voice_distance", value) }

    var runVoiceTime: Boolean
        get() = sp.getBoolean("run_voice_time", true)
        set(value) = sp.edit { putBoolean("run_voice_time", value) }

    var runVoicePace: Boolean
        get() = sp.getBoolean("run_voice_pace", true)
        set(value) = sp.edit { putBoolean("run_voice_pace", value) }

    /** Last level shown, to celebrate a new one once (0 = not yet seen). */
    var runLevelSeen: Int
        get() = sp.getInt("run_level_seen", 0)
        set(value) = sp.edit { putInt("run_level_seen", value) }

    var wakeLevelSeen: Int
        get() = sp.getInt("wake_level_seen", 0)
        set(value) = sp.edit { putInt("wake_level_seen", value) }

    /** Challenge templates the user hid ("month_50", "theme", "custom_3"). */
    var hiddenChallenges: Set<String>
        get() = sp.getStringSet("hidden_challenges", emptySet())!!.toSet()
        set(value) = sp.edit { putStringSet("hidden_challenges", value) }

    /** Completed challenges already celebrated (keys); null = never looked yet. */
    var celebratedChallenges: Set<String>?
        get() = if (sp.contains("celebrated_challenges")) sp.getStringSet("celebrated_challenges", emptySet())!!.toSet() else null
        set(value) = sp.edit { putStringSet("celebrated_challenges", value ?: emptySet()) }

    /** Where the start map last showed the user (lat, lon), so it never opens on the world. */
    var lastMapArea: Pair<Double, Double>?
        get() = sp.getString("last_map_area", null)?.split(",")?.let { p ->
            val lat = p.getOrNull(0)?.toDoubleOrNull()
            val lon = p.getOrNull(1)?.toDoubleOrNull()
            if (lat != null && lon != null) lat to lon else null
        }
        set(value) = sp.edit { if (value == null) remove("last_map_area") else putString("last_map_area", "${value.first},${value.second}") }

    /** Wind-down: an evening nudge before bed (off by default). */
    var windDownOn: Boolean
        get() = sp.getBoolean("wind_down_on", false)
        set(value) = sp.edit { putBoolean("wind_down_on", value) }

    /** Sleep goal in minutes (bedtime = next alarm − this). */
    var windDownGoalMin: Int
        get() = sp.getInt("wind_down_goal", 8 * 60)
        set(value) = sp.edit { putInt("wind_down_goal", value) }

    /** How long before bedtime the wind-down starts. */
    var windDownLeadMin: Int
        get() = sp.getInt("wind_down_lead", 30)
        set(value) = sp.edit { putInt("wind_down_lead", value) }

    /** The sound picker as the old list instead of albums on a shelf. */
    var soundsAsList: Boolean
        get() = sp.getBoolean("sounds_as_list", false)
        set(value) = sp.edit { putBoolean("sounds_as_list", value) }

    /** The wallpaper picker as the old tabs and grid instead of albums on a shelf. */
    var wallpapersAsList: Boolean
        get() = sp.getBoolean("wallpapers_as_list", false)
        set(value) = sp.edit { putBoolean("wallpapers_as_list", value) }

    /** The challenge picker as the old grid instead of the bookshelf. */
    var pickerAsGrid: Boolean
        get() = sp.getBoolean("picker_as_grid", false)
        set(value) = sp.edit { putBoolean("picker_as_grid", value) }

    /** Night-friendly: the app opens dimmed between bedtime and the next alarm (on by default). */
    var nightDim: Boolean
        get() = sp.getBoolean("night_dim", true)
        set(value) = sp.edit { putBoolean("night_dim", value) }

    /** The planned wind-down period (epoch ms), kept for dimming and the widget. */
    var windDownFrom: Long
        get() = sp.getLong("wind_down_from", 0)
        set(value) = sp.edit { putLong("wind_down_from", value) }

    var windDownUntil: Long
        get() = sp.getLong("wind_down_until", 0)
        set(value) = sp.edit { putLong("wind_down_until", value) }

    /** Wake-up buddy: name and number from the contact picker, and how to message them. */
    var buddyName: String
        get() = sp.getString("buddy_name", "") ?: ""
        set(value) = sp.edit { putString("buddy_name", value) }

    var buddyPhone: String
        get() = sp.getString("buddy_phone", "") ?: ""
        set(value) = sp.edit { putString("buddy_phone", value) }

    /** TELEGRAM, WHATSAPP, SMS or ANY (share sheet). */
    var buddyChannel: String
        get() = sp.getString("buddy_channel", "ANY") ?: "ANY"
        set(value) = sp.edit { putString("buddy_channel", value) }

    /** A notification after each first alarm of the day: "Tell your buddy?" */
    var buddyAutoPrompt: Boolean
        get() = sp.getBoolean("buddy_auto", false)
        set(value) = sp.edit { putBoolean("buddy_auto", value) }

    /** Honesty mode: if the alarm wasn't finished by [buddyHonestyMinute], offer to tell. */
    var buddyHonesty: Boolean
        get() = sp.getBoolean("buddy_honesty", false)
        set(value) = sp.edit { putBoolean("buddy_honesty", value) }

    var buddyHonestyMinute: Int
        get() = sp.getInt("buddy_honesty_at", 9 * 60)
        set(value) = sp.edit { putInt("buddy_honesty_at", value) }

    /** How runs are tracked: AUTO (GPS outside, steps inside), GPS or STEPS. */
    var runTrackMode: String
        get() = sp.getString("run_track_mode", "AUTO") ?: "AUTO"
        set(value) = sp.edit { putString("run_track_mode", value) }

    /** The "allow background" screen was shown before the first run. */
    var runBatteryAsked: Boolean
        get() = sp.getBoolean("run_battery_asked", false)
        set(value) = sp.edit { putBoolean("run_battery_asked", value) }

    /** 3-2-1 before a run starts. */
    var runCountdown: Boolean
        get() = sp.getBoolean("run_countdown", true)
        set(value) = sp.edit { putBoolean("run_countdown", value) }

    var runAutoPause: Boolean
        get() = sp.getBoolean("run_auto_pause", true)
        set(value) = sp.edit { putBoolean("run_auto_pause", value) }

    /** Distance goal in km (0 = none), per week or per month. */
    var runGoalKm: Int
        get() = sp.getInt("run_goal_km", 0)
        set(value) = sp.edit { putInt("run_goal_km", value) }

    var runGoalMonthly: Boolean
        get() = sp.getBoolean("run_goal_monthly", false)
        set(value) = sp.edit { putBoolean("run_goal_monthly", value) }

    var activeShoeId: Long
        get() = sp.getLong("active_shoe", 0L)
        set(value) = sp.edit { putLong("active_shoe", value) }

    var nightRunTipShown: Boolean
        get() = sp.getBoolean("night_run_tip", false)
        set(value) = sp.edit { putBoolean("night_run_tip", value) }

    companion object {
        private const val KEY_NIGHT_SOUNDS = "night_sounds"
        private const val KEY_SLEEP_EXPLAINED = "sleep_explained"
        private const val KEY_RUNS_PER_WEEK = "runs_per_week"
        private const val KEY_STRIDE = "stride_m"
        private const val KEY_WATER_CLOCK = "water_clock"
        private const val KEY_SIMPLE_LIST = "simple_list"
        private const val KEY_POWER_OFF = "prevent_power_off"
        private const val KEY_UNINSTALL = "prevent_uninstall"
        private const val KEY_SAMSUNG_SLEEP = "samsung_never_sleep_done"

        fun get(context: Context): Prefs =
            Prefs(context.applicationContext.getSharedPreferences("soalarm_settings", Context.MODE_PRIVATE))
    }
}
