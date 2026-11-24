package com.sulaymoniy.soalarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.os.UserManager
import android.util.Log
import androidx.core.content.edit
import com.sulaymoniy.soalarm.MainActivity
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.data.WakeLog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * One "ring session": from the first ring of an alarm, through any snoozes, to the
 * dismissal. Kept in device-protected storage so snoozes and the wake log work before the
 * first unlock after a reboot. Previews never touch it.
 */
object RingSession {
    private const val PREFS = "ring_session"
    private const val TAG = "RingSession"

    /** A snoozed ring older than this is treated as a new ring (e.g. a stale session). */
    private const val SESSION_MAX_AGE_MS = 3 * 60 * 60 * 1000L

    const val ACTION_SNOOZE_FIRE = "com.sulaymoniy.soalarm.action.SNOOZE_FIRE"
    const val EXTRA_ALARM_ID = "alarm_id"

    /** Called when the service starts ringing [alarmId]. Keeps the session if this is a snooze ring. */
    fun onRingStart(context: Context, alarmId: Long, soundUri: String?) {
        if (alarmId == RingExtras.PREVIEW_ID) return
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val same = p.getLong("id", -1L) == alarmId && now - p.getLong("ring_at", 0L) < SESSION_MAX_AGE_MS
        p.edit {
            if (!same) {
                putLong("id", alarmId)
                putLong("ring_at", now)
                putInt("snoozes", 0)
                putLong("challenge_at", 0L)
            }
            putString("sound", soundUri)
        }
    }

    fun snoozesUsed(context: Context, alarmId: Long): Int {
        val p = prefs(context)
        return if (p.getLong("id", -1L) == alarmId) p.getInt("snoozes", 0) else 0
    }

    /** Snoozes still allowed for the ringing alarm (the full count during a preview). */
    fun snoozesLeft(context: Context, alarmId: Long, extras: RingExtras): Int =
        if (extras.preview) extras.snoozeMaxCount
        else (extras.snoozeMaxCount - snoozesUsed(context, alarmId)).coerceAtLeast(0)

    fun markChallengeStarted(context: Context) {
        val p = prefs(context)
        if (p.getLong("challenge_at", 0L) == 0L) p.edit { putLong("challenge_at", System.currentTimeMillis()) }
    }

    /**
     * Snoozes the ringing alarm: stops the sound now and rings again in the alarm's snooze
     * interval. Returns false (and does nothing) when no snoozes are left or in a preview.
     */
    fun snooze(context: Context): Boolean {
        val id = RingState.current(context) ?: return false
        val extras = RingExtras.load(context, id)
        if (extras.preview || snoozesLeft(context, id, extras) <= 0) return false
        val p = prefs(context)
        p.edit {
            putInt("snoozes", snoozesUsed(context, id) + 1)
            putLong("challenge_at", 0L)
        }
        val at = System.currentTimeMillis() + extras.snoozeMinutes.coerceIn(1, 60) * 60_000L
        scheduleSnooze(context, id, at)
        AlarmService.stopForSnooze(context)
        return true
    }

    /** The snooze alarm went off: ring the same alarm again, same session. */
    fun onSnoozeFired(context: Context, alarmId: Long) {
        val extras = RingExtras.load(context, alarmId)
        AlarmService.start(context, alarmId, prefs(context).getString("sound", null), extras.label)
    }

    /**
     * The challenge was passed on a real alarm: writes the wake log (queued until the
     * database can be read) and updates the streak. Returns the current streak in days.
     */
    fun finish(context: Context, alarmId: Long): Int {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val ringAt = if (p.getLong("id", -1L) == alarmId) p.getLong("ring_at", now) else now
        val challengeAt = p.getLong("challenge_at", 0L).takeIf { it > 0 } ?: now
        val snoozes = snoozesUsed(context, alarmId)
        val date = Instant.ofEpochMilli(ringAt).atZone(ZoneId.systemDefault()).toLocalDate()
        WakeLogQueue.add(
            context,
            WakeLog(
                date = date.toString(),
                alarmId = alarmId,
                ringAt = ringAt,
                dismissedAt = now,
                snoozesUsed = snoozes,
                challengeSeconds = ((now - challengeAt) / 1000).toInt(),
                challengeType = RingExtras.load(context, alarmId).challenge,
            ),
        )
        p.edit { clear() }
        return StreakStore.record(context, date, snoozes)
    }

    private fun scheduleSnooze(context: Context, alarmId: Long, atMillis: Long) {
        val am = context.getSystemService(AlarmManager::class.java)
        val operation = PendingIntent.getBroadcast(
            context,
            (alarmId xor SNOOZE_REQUEST_BIT).toInt(),
            Intent(context, AlarmReceiver::class.java)
                .setAction(ACTION_SNOOZE_FIRE)
                .putExtra(EXTRA_ALARM_ID, alarmId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            if (AlarmScheduler.canScheduleExact(context)) {
                val show = PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(atMillis, show), operation)
                return
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact snooze not allowed", e)
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
    }

    private const val SNOOZE_REQUEST_BIT = 0x40000000L

    private fun prefs(context: Context) = DirectBoot.prefs(context, PREFS)
}

/**
 * While a challenge runs the alarm plays more quietly; after [IDLE_MS] without a touch it
 * goes back to full volume. Shared in memory between the ring screen and the service.
 */
object ChallengeAudio {
    const val IDLE_MS = 30_000L
    const val DUCKED = 0.3f

    @Volatile private var active = false

    @Volatile private var lastInputAt = 0L

    fun start() {
        active = true
        input()
    }

    fun input() {
        lastInputAt = SystemClock.elapsedRealtime()
    }

    @Volatile private var listening = false

    fun reset() {
        active = false
        listening = false
    }

    /** While the speech challenge listens, the alarm is nearly silent so it doesn't drown the voice. */
    fun setListening(on: Boolean) {
        listening = on
        if (on) input()
    }

    /** Multiplier for the alarm volume right now. */
    fun factor(): Float = when {
        listening -> LISTENING
        active && SystemClock.elapsedRealtime() - lastInputAt < IDLE_MS -> DUCKED
        else -> 1f
    }

    private const val LISTENING = 0.05f
}

/**
 * Wake-log entries wait in device-protected storage until the database can be opened
 * (it is locked before the first unlock after a reboot), then move into Room.
 */
object WakeLogQueue {
    private const val PREFS = "wake_log_queue"

    fun add(context: Context, log: WakeLog) {
        val line = listOf(
            log.date, log.alarmId, log.ringAt, log.dismissedAt, log.snoozesUsed, log.challengeSeconds,
            log.challengeType, log.completed,
        )
            .joinToString("|")
        DirectBoot.prefs(context, PREFS).edit { putString("${log.dismissedAt}_${log.alarmId}", line) }
    }

    /** Moves queued entries into the database. Does nothing while the phone is still locked. */
    suspend fun flush(context: Context) {
        if (context.getSystemService(UserManager::class.java)?.isUserUnlocked == false) return
        val p = DirectBoot.prefs(context, PREFS)
        val dao = AlarmDatabase.get(context).wakeLogDao()
        for ((key, value) in p.all) {
            val f = (value as? String)?.split("|") ?: continue
            runCatching {
                dao.insert(
                    WakeLog(
                        date = f[0], alarmId = f[1].toLong(), ringAt = f[2].toLong(), dismissedAt = f[3].toLong(),
                        snoozesUsed = f[4].toInt(), challengeSeconds = f[5].toInt(),
                        // Entries queued by older versions have no type/completed fields.
                        challengeType = f.getOrNull(6) ?: com.sulaymoniy.soalarm.data.Challenge.WASH,
                        completed = f.getOrNull(7)?.toBoolean() ?: true,
                    ),
                )
            }.onFailure { Log.w("WakeLogQueue", "Bad entry $key", it) }
            p.edit { remove(key) }
        }
    }
}

/**
 * The streak shown right after dismissal, kept in device-protected storage so it works
 * on the lock screen. The Streak screen recomputes it from the wake log ([Streaks]).
 */
object StreakStore {
    private const val PREFS = "streak"

    /** Records a dismissal on [day] with [snoozes] used; returns the current streak. */
    fun record(context: Context, day: LocalDate, snoozes: Int): Int {
        val p = DirectBoot.prefs(context, PREFS)
        val last = p.getString("last_clean", null)?.let(LocalDate::parse)
        var current = p.getInt("current", 0)
        if (snoozes > 0) {
            current = 0
            p.edit { putInt("current", 0); remove("last_clean"); putString("snoozed_day", day.toString()) }
            return 0
        }
        // A day that already had a snooze stays broken.
        if (p.getString("snoozed_day", null) == day.toString()) return 0
        current = when (last) {
            day -> current
            day.minusDays(1) -> current + 1
            else -> 1
        }
        p.edit {
            putInt("current", current)
            putInt("best", maxOf(current, p.getInt("best", 0)))
            putString("last_clean", day.toString())
        }
        return current
    }
}

/** Tomorrow's promise, mirrored to device-protected storage for the lock-screen ring. */
object PromiseStore {
    private const val PREFS = "promise"
    const val MAX_LENGTH = 120

    fun save(context: Context, date: LocalDate, text: String) {
        DirectBoot.prefs(context, PREFS).edit { putString(date.toString(), text.take(MAX_LENGTH)) }
    }

    fun forDate(context: Context, date: LocalDate): String? =
        DirectBoot.prefs(context, PREFS).getString(date.toString(), null)?.takeIf { it.isNotBlank() }

    fun today(context: Context): String? = forDate(context, LocalDate.now())
}
