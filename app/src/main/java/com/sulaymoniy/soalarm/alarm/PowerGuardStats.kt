package com.sulaymoniy.soalarm.alarm

/** How often the power menu was closed during alarms ("Blocked N times"). */
object PowerGuardStats {
    private const val PREFS = "power_guard"

    fun blocked(context: android.content.Context): Int = DirectBoot.prefs(context, PREFS).getInt("blocked", 0)

    fun record(context: android.content.Context) {
        val p = DirectBoot.prefs(context, PREFS)
        p.edit().putInt("blocked", p.getInt("blocked", 0) + 1).apply()
    }
}
