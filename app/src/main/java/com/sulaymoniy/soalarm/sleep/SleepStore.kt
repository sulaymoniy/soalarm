package com.sulaymoniy.soalarm.sleep

import android.content.Context
import android.os.UserManager
import androidx.core.content.edit
import com.sulaymoniy.soalarm.alarm.DirectBoot
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.data.SleepSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * The night in progress, kept in device-protected storage (the alarm can end it before the
 * first unlock). The session id is its start time, so a wake-up can be linked to it before
 * it's in the database. Finished nights go to Room, or wait here until the phone is unlocked.
 */
object SleepStore {
    private const val PREFS = "sleep_session"
    private const val PENDING = "sleep_pending"
    private const val SLOT_MS = SleepSummary.SLOT_MINUTES * 60_000L
    private const val MIN_SESSION_MS = 20 * 60_000L

    fun isActive(context: Context): Boolean = prefs(context).getLong("start", 0L) > 0

    /** Id (= start time) of the active session, or null. */
    fun activeId(context: Context): Long? = prefs(context).getLong("start", 0L).takeIf { it > 0 }

    fun start(context: Context, now: Long = System.currentTimeMillis()) {
        prefs(context).edit {
            clear()
            putLong("start", now)
        }
    }

    /** Restlessness 0..100 at [timeMs]; each 5-minute slot keeps its highest value. */
    fun recordRestlessness(context: Context, timeMs: Long, value: Int) {
        val start = activeId(context) ?: return
        val slot = ((timeMs - start) / SLOT_MS).toInt()
        if (slot < 0) return
        val p = prefs(context)
        p.edit { putInt("s$slot", max(p.getInt("s$slot", -1), value.coerceIn(0, 100))) }
    }

    fun recordSound(context: Context, timeMs: Long) {
        val start = activeId(context) ?: return
        prefs(context).edit { putBoolean("snd${(timeMs - start) / SLOT_MS}", true) }
    }

    /** Sleep API "asleep" segments, summed in minutes. */
    fun addSleepSegment(context: Context, startMs: Long, endMs: Long) {
        val sessionStart = activeId(context) ?: return
        val from = max(startMs, sessionStart)
        if (endMs <= from) return
        val p = prefs(context)
        p.edit { putLong("segMs", p.getLong("segMs", 0L) + (endMs - from)) }
    }

    /** Current restlessness of the last few minutes (for smart wake), or null without data. */
    fun recentRestlessness(context: Context, now: Long = System.currentTimeMillis()): Int? {
        val start = activeId(context) ?: return null
        val slot = ((now - start) / SLOT_MS).toInt()
        val p = prefs(context)
        return listOf(slot, slot - 1).map { p.getInt("s$it", -1) }.filter { it >= 0 }.maxOrNull()
    }

    /** Ends the night. Returns its id, or null if no session was active. */
    fun finish(context: Context, now: Long = System.currentTimeMillis()): Long? {
        val p = prefs(context)
        val start = activeId(context) ?: return null
        // Started by mistake (or a quick test): not a night, so it isn't saved.
        if (now - start < MIN_SESSION_MS) {
            p.edit { clear() }
            return null
        }
        val count = ((now - start + SLOT_MS - 1) / SLOT_MS).toInt().coerceAtLeast(1)
        val slots = (0 until count).map { p.getInt("s$it", -1) }
        val sessionMinutes = ((now - start) / 60_000).toInt()
        val segMinutes = (p.getLong("segMs", 0L) / 60_000).toInt()
        val sounds = (0 until count).filter { p.getBoolean("snd$it", false) }
        val session = SleepSession(
            id = start,
            startedAt = start,
            endedAt = now,
            slots = slots.joinToString(","),
            sleepMinutes = SleepSummary.sleepMinutes(slots, sessionMinutes, segMinutes),
        )
        p.edit { clear() }
        DirectBoot.prefs(context, PENDING).edit {
            putString("$start", listOf(session.startedAt, session.endedAt, session.sleepMinutes, session.slots, sounds.joinToString(".")).joinToString("|"))
        }
        CoroutineScope(Dispatchers.IO).launch { runCatching { flush(context) } }
        return start
    }

    /** Finished nights → Room, once the phone has been unlocked. */
    suspend fun flush(context: Context) {
        if (context.getSystemService(UserManager::class.java)?.isUserUnlocked == false) return
        val pending = DirectBoot.prefs(context, PENDING)
        val dao = AlarmDatabase.get(context).sleepDao()
        for ((key, value) in pending.all) {
            val f = (value as? String)?.split("|") ?: continue
            runCatching {
                if (dao.get(f[0].toLong()) == null) {
                    dao.insert(SleepSession(id = f[0].toLong(), startedAt = f[0].toLong(), endedAt = f[1].toLong(), sleepMinutes = f[2].toInt(), slots = f[3]))
                }
                SoundSlots.save(context, f[0].toLong(), f.getOrNull(4).orEmpty())
            }
            pending.edit { remove(key) }
        }
    }

    private fun prefs(context: Context) = DirectBoot.prefs(context, PREFS)
}

/** Which 5-minute slots of a night had a sound (for the ripple bubbles). Device-protected. */
object SoundSlots {
    private const val PREFS = "sleep_sound_slots"

    fun save(context: Context, sessionId: Long, slots: String) {
        if (slots.isNotEmpty()) DirectBoot.prefs(context, PREFS).edit { putString("$sessionId", slots) }
    }

    fun forSession(context: Context, sessionId: Long): Set<Int> =
        DirectBoot.prefs(context, PREFS).getString("$sessionId", null).orEmpty().split(".").mapNotNull { it.toIntOrNull() }.toSet()
}
