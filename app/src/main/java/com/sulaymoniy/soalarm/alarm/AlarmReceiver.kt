package com.sulaymoniy.soalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserManager
import com.sulaymoniy.soalarm.data.AlarmDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

/** Called by AlarmManager when an alarm is due. Starts the ringing service. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == RingSession.ACTION_SNOOZE_FIRE) {
            val snoozedId = intent.getLongExtra(RingSession.EXTRA_ALARM_ID, -1L)
            if (snoozedId >= 0) RingSession.onSnoozeFired(context, snoozedId)
            return
        }
        if (intent.action != AlarmScheduler.ACTION_FIRE) return
        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
        if (alarmId < 0) return
        // "Test it now": not a saved alarm, nothing to reschedule.
        if (alarmId == RingExtras.PREVIEW_ID) {
            AlarmScheduler.fireTest(context)
            return
        }

        // Smart wake: an early ring for this alarm already happened, so the set-time fire only
        // reschedules. (The early ring itself carries EXTRA_SMART and always rings.)
        val skipRing = !intent.getBooleanExtra(SmartWake.EXTRA_SMART, false) && SmartWake.consumeEarly(context, alarmId)

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val unlocked = context.getSystemService(UserManager::class.java)?.isUserUnlocked != false
                if (unlocked) {
                    // Normal case: read the alarm, ring it, and set up the next occurrence.
                    val dao = AlarmDatabase.get(context).alarmDao()
                    val alarm = dao.get(alarmId)
                    if (alarm == null || !alarm.enabled) return@launch
                    if (!skipRing) AlarmService.start(context, alarmId, alarm.soundUri, alarm.label)
                    if (alarm.repeats) {
                        // Look one minute ahead so the alarm that is ringing now is not picked again.
                        AlarmScheduler.schedule(context, alarm, ZonedDateTime.now().plusMinutes(1))
                    } else {
                        dao.update(alarm.copy(enabled = false))
                        // Also forget its stored time, or a reboot within the missed-alarm
                        // window would ring it again.
                        AlarmScheduler.cancel(context, alarmId)
                    }
                } else {
                    // Before the first unlock the database is locked: ring from device-protected
                    // data. The database (enable/reschedule) is sorted out on unlock.
                    val stored = AlarmScheduler.storedFor(context, alarmId)
                    if (!skipRing) AlarmService.start(context, alarmId, stored?.soundUri, stored?.label ?: "")
                    AlarmScheduler.markRangUnsynced(context, alarmId)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
