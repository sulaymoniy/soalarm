package com.sulaymoniy.soalarm.alarm

import kotlinx.coroutines.launch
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
        // An older session that never finished (e.g. snoozed, then the phone died): log it as not completed.
        if (!same && p.getLong("id", -1L) >= 0) logUnfinished(context)
        if (!same) StreakStore.noteRing(context, now)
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
    fun snoozesLeft(context: Context, alarmId: Long, extras: RingExtras): Int = when {
        extras.preview -> extras.snoozeMaxCount
        // Rung again by an unanswered wake-up check: no extra snooze.
        WakeCheck.isReRing(context, alarmId) -> 0
        else -> (extras.snoozeMaxCount - snoozesUsed(context, alarmId)).coerceAtLeast(0)
    }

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
        val at = System.currentTimeMillis() + extras.snoozeMinutes.coerceIn(1, 60) * 60_000L
        p.edit {
            putInt("snoozes", snoozesUsed(context, id) + 1)
            putLong("challenge_at", 0L)
            // AlarmManager forgets the snooze on reboot; this lets RescheduleReceiver bring it back.
            putLong(SNOOZE_ID, id)
            putLong(SNOOZE_AT, at)
            putString(SNOOZE_SOUND, p.getString("sound", null))
        }
        scheduleSnooze(context, id, at)
        AlarmService.stopForSnooze(context)
        return true
    }

    /** The snooze alarm went off: ring the same alarm again, same session. */
    fun onSnoozeFired(context: Context, alarmId: Long) {
        val p = prefs(context)
        val sound = p.getString(SNOOZE_SOUND, null) ?: p.getString("sound", null)
        p.edit { remove(SNOOZE_ID); remove(SNOOZE_AT); remove(SNOOZE_SOUND) }
        val extras = RingExtras.load(context, alarmId)
        AlarmService.start(context, alarmId, sound, extras.label)
    }

    /**
     * After a reboot or a clock change: a stored snooze rings now if it's due (at most
     * [maxLateMs] late), otherwise it's armed again. Returns true when it rang. Reads only
     * device-protected prefs, so it works before the first unlock.
     */
    fun resumeSnooze(context: Context, maxLateMs: Long): Boolean {
        val p = prefs(context)
        val id = p.getLong(SNOOZE_ID, -1L)
        val at = p.getLong(SNOOZE_AT, 0L)
        if (id < 0 || at <= 0) return false
        val now = System.currentTimeMillis()
        return when {
            at > now -> { scheduleSnooze(context, id, at); false }
            now - at <= maxLateMs -> { onSnoozeFired(context, id); true }
            else -> { p.edit { remove(SNOOZE_ID); remove(SNOOZE_AT); remove(SNOOZE_SOUND) }; false }
        }
    }

    /** Ends the session; a pending snooze of another alarm (one that rang in between) is kept. */
    private fun endSession(p: android.content.SharedPreferences, alarmId: Long) {
        val id = p.getLong(SNOOZE_ID, -1L)
        val at = p.getLong(SNOOZE_AT, 0L)
        val sound = p.getString(SNOOZE_SOUND, null)
        p.edit {
            clear()
            if (id >= 0 && id != alarmId && at > 0) {
                putLong(SNOOZE_ID, id)
                putLong(SNOOZE_AT, at)
                putString(SNOOZE_SOUND, sound)
            }
        }
    }

    /**
     * The challenge was passed on a real alarm: writes the wake log (queued until the
     * database can be read) and updates the streak. Returns the current streak in days.
     */
    private fun logUnfinished(context: Context) {
        val p = prefs(context)
        val oldId = p.getLong("id", -1L)
        val ringAt = p.getLong("ring_at", 0L).takeIf { it > 0 } ?: return
        val date = Instant.ofEpochMilli(ringAt).atZone(ZoneId.systemDefault()).toLocalDate()
        WakeLogQueue.add(
            context,
            WakeLog(
                date = date.toString(),
                alarmId = oldId,
                ringAt = ringAt,
                dismissedAt = System.currentTimeMillis(),
                snoozesUsed = p.getInt("snoozes", 0),
                challengeSeconds = 0,
                challengeType = RingExtras.load(context, oldId).challenge,
                completed = false,
            ),
        )
        StreakStore.record(context, date, clean = false, ringAt = ringAt)
    }

    fun finish(context: Context, alarmId: Long): StreakResult {
        com.sulaymoniy.soalarm.widget.Widgets.refresh(context)
        val p = prefs(context)
        // The re-ring after an unanswered wake-up check only finishes the same wake-up:
        // no second log, no streak or soap change, and no further check.
        if (WakeCheck.isReRing(context, alarmId)) {
            WakeCheck.clearReRing(context)
            endSession(p, alarmId)
            return StreakStore.peek(context)
        }
        val sound = p.getString("sound", null)
        val now = System.currentTimeMillis()
        val ringAt = if (p.getLong("id", -1L) == alarmId) p.getLong("ring_at", now) else now
        val challengeAt = p.getLong("challenge_at", 0L).takeIf { it > 0 } ?: now
        val snoozes = snoozesUsed(context, alarmId)
        val date = Instant.ofEpochMilli(ringAt).atZone(ZoneId.systemDefault()).toLocalDate()
        // Link this wake-up to the night's sleep session (if "Good night" was used).
        val sleepSessionId = com.sulaymoniy.soalarm.sleep.SleepStore.activeId(context)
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
                sleepSessionId = sleepSessionId,
                challenges = com.sulaymoniy.soalarm.data.ChallengeSteps.encode(
                    RingExtras.load(context, alarmId).let { e ->
                        // "Surprise me": the history shows the one that rang today.
                        if (e.surpriseMe) Surprise.pick(e.steps(), alarmId, java.time.LocalDate.now()) else e.steps()
                    },
                ),
            ),
        )
        endSession(p, alarmId)
        // Into the database now if the phone is unlocked, so Report shows this morning at once
        // (it was only moved at the next app start).
        val app = context.applicationContext
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch { runCatching { WakeLogQueue.flush(app) } }
        // A few minutes from now: "Still awake?"
        val extras = RingExtras.load(context, alarmId)
        WakeCheck.schedule(context, alarmId, com.sulaymoniy.soalarm.pro.ProFeatures.minutesFor(extras.wakeCheckMinutes, com.sulaymoniy.soalarm.pro.ProStatus.isPro(context)), sound, extras.label)
        // Dismissing the alarm ends the night's sleep session.
        com.sulaymoniy.soalarm.sleep.SleepService.stop(context)
        // The soap wears down with every completed alarm, snoozed or not.
        val newSoap = SoapStore.record(context)
        val result = StreakStore.record(context, date, clean = snoozes == 0, ringAt = ringAt).copy(newSoap = newSoap?.name)
        if (result.counted) {
            com.sulaymoniy.soalarm.buddy.Buddy.promptMorning(context, java.time.ZonedDateTime.now(), result.current)
        }
        return result
    }

    private fun snoozeIntent(context: Context, alarmId: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        (alarmId xor SNOOZE_REQUEST_BIT).toInt(),
        Intent(context, AlarmReceiver::class.java)
            .setAction(ACTION_SNOOZE_FIRE)
            .putExtra(EXTRA_ALARM_ID, alarmId),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Cancels a pending snooze of [alarmId] (used when all data on the phone is erased). */
    fun cancelSnooze(context: Context, alarmId: Long) {
        context.getSystemService(AlarmManager::class.java).cancel(snoozeIntent(context, alarmId))
    }

    private fun scheduleSnooze(context: Context, alarmId: Long, atMillis: Long) {
        val am = context.getSystemService(AlarmManager::class.java)
        val operation = snoozeIntent(context, alarmId)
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
    private const val SNOOZE_ID = "snooze_id"
    private const val SNOOZE_AT = "snooze_at"
    private const val SNOOZE_SOUND = "snooze_sound"

    private fun prefs(context: Context) = DirectBoot.prefs(context, PREFS)
}

/**
 * The alarm never gets quieter while the user does a challenge (tapping around must not turn
 * it down). The one exception: while the "Say your promise" check is listening, the alarm is
 * nearly silent so the microphone can hear the voice. Shared in memory with the ring screen.
 */
object ChallengeAudio {
    @Volatile private var listening = false

    fun reset() {
        listening = false
    }

    fun setListening(on: Boolean) {
        listening = on
    }

    /** Multiplier for the alarm volume right now. */
    fun factor(): Float = if (listening) LISTENING else 1f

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
            log.challengeType, log.completed, log.sleepSessionId ?: "", log.challenges.replace(",", ";"),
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
                        sleepSessionId = f.getOrNull(8)?.toLongOrNull(),
                        challenges = f.getOrNull(9).orEmpty().replace(";", ","),
                    ),
                )
            }.onFailure { Log.w("WakeLogQueue", "Bad entry $key", it) }
            p.edit { remove(key) }
        }
    }
}

/** What a dismissal did to the streak, for the celebration screen. */
data class StreakResult(
    val previous: Int,
    val current: Int,
    /** False when an earlier alarm already decided today (only the first alarm of a day counts). */
    val counted: Boolean,
    /** Days of the current week (Mon..Sun) that were done. */
    val week: List<Boolean>,
    /** Name of a soap unlocked by this completion, if a bar was just used up. */
    val newSoap: String? = null,
) {
    val broken: Boolean get() = current == 0
}

/**
 * The streak, kept in device-protected storage so the celebration works on the lock screen
 * right after a reboot. Same rules as [com.sulaymoniy.soalarm.data.Streaks]: the first real
 * alarm of a day decides it; done (challenge, no snooze) adds a day, anything else resets to
 * 0; days with no alarm don't count either way.
 */
object StreakStore {
    private const val PREFS = "streak"

    fun current(context: Context): Int = DirectBoot.prefs(context, PREFS).getInt("current", 0)

    /** The streak as it is, without recording anything. */
    fun peek(context: Context): StreakResult {
        val p = DirectBoot.prefs(context, PREFS)
        val current = p.getInt("current", 0)
        val done = p.getString("done_days", "").orEmpty().split(",").filter { it.isNotEmpty() }.toSet()
        return StreakResult(current, current, counted = false, week = week(LocalDate.now(), done))
    }

    /** A real alarm started ringing at [ringAt]: remember it if it's the day's first. */
    fun noteRing(context: Context, ringAt: Long) {
        val p = DirectBoot.prefs(context, PREFS)
        val day = Instant.ofEpochMilli(ringAt).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        if (p.getString("first_ring_day", null) != day) p.edit { putString("first_ring_day", day); putLong("first_ring_at", ringAt) }
    }

    private fun isFirstRing(context: Context, ringAt: Long): Boolean {
        val p = DirectBoot.prefs(context, PREFS)
        val day = Instant.ofEpochMilli(ringAt).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        // No mark (e.g. rang before this version): treat the first recorded ring as the first.
        return p.getString("first_ring_day", null) != day || p.getLong("first_ring_at", ringAt) == ringAt
    }

    /** Records how the ring that started at [ringAt] ended. Only the day's first ring counts. */
    fun record(context: Context, day: LocalDate, clean: Boolean, ringAt: Long): StreakResult {
        val p = DirectBoot.prefs(context, PREFS)
        val previous = p.getInt("current", 0)
        val lastDay = p.getString("last_day", null)?.let(LocalDate::parse)
        val doneDays = p.getString("done_days", "").orEmpty().split(",").filter { it.isNotEmpty() }.toMutableSet()
        val (current, counted) = com.sulaymoniy.soalarm.data.StreakRules.next(previous, lastDay, day, clean, isFirstRing(context, ringAt))
        if (!counted) return StreakResult(previous, previous, counted = false, week = week(day, doneDays))
        if (clean) doneDays += day.toString()
        // Keep only the last two weeks of done days.
        val kept = doneDays.filter { !LocalDate.parse(it).isBefore(day.minusDays(14)) }
        p.edit {
            putInt("current", current)
            putInt("best", maxOf(current, p.getInt("best", 0)))
            putString("last_day", day.toString())
            putString("done_days", kept.joinToString(","))
        }
        return StreakResult(previous, current, counted = true, week = week(day, kept.toSet()))
    }

    private fun week(day: LocalDate, done: Set<String>): List<Boolean> {
        val monday = day.minusDays((day.dayOfWeek.value - 1).toLong())
        return (0L..6L).map { monday.plusDays(it).toString() in done }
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
