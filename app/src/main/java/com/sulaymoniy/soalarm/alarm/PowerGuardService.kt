package com.sulaymoniy.soalarm.alarm

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.sulaymoniy.soalarm.ring.AlarmRingActivity
import com.sulaymoniy.soalarm.settings.Prefs

/**
 * Closes the power menu ONLY while an alarm is ringing and only if the user turned on
 * "Prevent power-off", so you can't switch the phone off instead of waking up.
 *
 * It does nothing at any other time, never reads or stores screen content, and nothing
 * leaves the phone. A hardware force-restart (Power + Volume Down) can't be blocked; that
 * case is handled by the alarm ringing again after the phone turns back on.
 */
class PowerGuardService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        // Act only during a ringing alarm the user hasn't passed yet...
        val ringing = RingState.current(this) ?: return
        // ...and only if the user opted in: globally, or for this alarm in the editor.
        val global = runCatching { Prefs.get(this).preventPowerOff }.getOrDefault(false)
        if (!global && !RingExtras.load(this, ringing).preventPowerOff) return
        if (!looksLikePowerMenu(event)) return

        // Back out of the power menu and bring the alarm screen back to the front.
        performGlobalAction(GLOBAL_ACTION_BACK)
        PowerGuardStats.record(this)
        try {
            startActivity(AlarmRingActivity.intent(this))
        } catch (e: Exception) {
            Log.i(TAG, "Alarm screen is already in front")
        }
    }

    override fun onInterrupt() {}

    /**
     * The system power / "global actions" menu. Detected by the window's package and class
     * (and, as a fallback, a few visible labels) — never by reading the screen's contents.
     */
    private fun looksLikePowerMenu(event: AccessibilityEvent): Boolean {
        val pkg = event.packageName?.toString().orEmpty()
        val cls = event.className?.toString().orEmpty()

        if (pkg == SAMSUNG_GLOBAL_ACTIONS) return true
        if (pkg != SYSTEM_UI && pkg != ANDROID) return false
        if (cls.contains("GlobalActions", ignoreCase = true)) return true

        // Some phones use a generic dialog class; fall back to the labels on the event itself.
        val text = event.text.joinToString(" ").lowercase()
        return POWER_WORDS.any { text.contains(it) }
    }

    private companion object {
        const val TAG = "PowerGuardService"
        const val SYSTEM_UI = "com.android.systemui"
        const val ANDROID = "android"
        const val SAMSUNG_GLOBAL_ACTIONS = "com.samsung.android.globalactions"
        val POWER_WORDS = listOf("power off", "restart", "reboot")
    }
}

/** How often the power menu was closed during alarms ("Blocked N times"). */
object PowerGuardStats {
    private const val PREFS = "power_guard"

    fun blocked(context: android.content.Context): Int = DirectBoot.prefs(context, PREFS).getInt("blocked", 0)

    fun record(context: android.content.Context) {
        val p = DirectBoot.prefs(context, PREFS)
        p.edit().putInt("blocked", p.getInt("blocked", 0) + 1).apply()
    }
}
