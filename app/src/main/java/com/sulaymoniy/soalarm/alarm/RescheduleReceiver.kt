package com.sulaymoniy.soalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * After a reboot (or a time/timezone change, or an app update) alarms must be put back.
 * On boot it also makes an interrupted alarm ring again, and rings an alarm that was due
 * while the phone was off — both work before the first unlock via device-protected storage.
 */
class RescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val isBoot = intent.action in BOOT_ACTIONS
        // Device-protected storage, so this works before the first unlock too.
        com.sulaymoniy.soalarm.sound.SoAlarmSounds.ensureAllAsync(context)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (isBoot) {
                    ringInterruptedOrMissed(context)
                } else {
                    // Time or time zone changed (or the app was updated): put a pending snooze back.
                    RingSession.resumeSnooze(context, MISSED_WINDOW_MS)
                }
                // Rescheduling reads the database, which is locked until the first unlock.
                if (isUserUnlocked(context)) AlarmScheduler.rescheduleAll(context)
            } finally {
                pending.finish()
            }
        }
    }

    private fun ringInterruptedOrMissed(context: Context) {
        // A ring that the reboot interrupted keeps ringing.
        if (RingState.resumeIfInterrupted(context)) return
        // A snooze that came due while the phone was off rings now; a later one is armed again.
        if (RingSession.resumeSnooze(context, MISSED_WINDOW_MS)) return
        // Otherwise, an alarm that was due while the phone was off (within the window) rings now.
        val missed = AlarmScheduler.mostRecentMissed(context, MISSED_WINDOW_MS) ?: return
        AlarmService.start(context, missed.id, missed.soundUri, missed.label)
        // So the second boot event (or a later reboot) doesn't replay it, and a one-time alarm
        // is switched off rather than set for tomorrow.
        AlarmScheduler.markRangUnsynced(context, missed.id)
    }

    private fun isUserUnlocked(context: Context): Boolean =
        context.getSystemService(UserManager::class.java)?.isUserUnlocked != false

    private companion object {
        val BOOT_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
        )

        /** Ring an alarm missed during power-off only if it was due at most this long ago. */
        const val MISSED_WINDOW_MS = 2 * 60 * 60 * 1000L
    }
}
