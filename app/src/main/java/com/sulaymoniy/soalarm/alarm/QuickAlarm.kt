package com.sulaymoniy.soalarm.alarm

import android.content.Context
import android.os.UserManager
import androidx.core.content.edit
import com.sulaymoniy.soalarm.data.Alarm
import com.sulaymoniy.soalarm.data.AlarmDatabase
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * Quick alarms ("ring in 10 minutes"): one-off alarms that delete themselves after ringing.
 *
 * When one starts ringing its id is written to device-protected storage. The database row is
 * deleted as soon as the database can be read (right away, or after the first unlock when
 * [AlarmScheduler.rescheduleAll] runs), so a quick alarm never comes back the next day.
 */
object QuickAlarm {
    private const val PREFS = "quick_alarms"

    val PRESETS_MINUTES = listOf(5, 10, 15, 30, 60)
    const val MAX_MINUTES = 24 * 60 - 1

    /** When a quick alarm set now rings: [minutes] from [now], rounded to the nearest minute. */
    fun ringTime(minutes: Int, now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime =
        now.plusMinutes(minutes.toLong()).plusSeconds(30).truncatedTo(ChronoUnit.MINUTES)

    /** A one-off alarm at [ringTime], labelled in the app's language ("Quick alarm · 10 min"). */
    fun create(minutes: Int, now: ZonedDateTime = ZonedDateTime.now()): Alarm {
        val at = ringTime(minutes, now)
        return Alarm(
            hour = at.hour,
            minute = at.minute,
            label = com.sulaymoniy.soalarm.i18n.str(com.sulaymoniy.soalarm.R.string.quick_alarm) + " · " +
                com.sulaymoniy.soalarm.i18n.str(com.sulaymoniy.soalarm.R.string.x_min, minutes),
            quick = true,
        )
    }

    /** Called when a quick alarm starts ringing. */
    fun markRang(context: Context, alarmId: Long) {
        prefs(context).edit { putBoolean(alarmId.toString(), true) }
    }

    /** Deletes quick alarms that have rung. Does nothing until the database can be read. */
    suspend fun cleanUp(context: Context) {
        if (context.getSystemService(UserManager::class.java)?.isUserUnlocked == false) return
        val p = prefs(context)
        val ids = p.all.keys.mapNotNull { it.toLongOrNull() }
        if (ids.isEmpty()) return
        val dao = AlarmDatabase.get(context).alarmDao()
        for (id in ids) {
            dao.get(id)?.takeIf { it.quick }?.let { dao.delete(it) }
            AlarmScheduler.cancel(context, id)
            p.edit { remove(id.toString()) }
        }
    }

    private fun prefs(context: Context) = DirectBoot.prefs(context, PREFS)
}
