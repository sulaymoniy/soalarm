package com.sulaymoniy.soalarm.sleep

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.content.Context
import com.sulaymoniy.soalarm.data.AlarmDatabase
import kotlin.math.roundToInt

/**
 * One honest insight linking sleep length to how fast the morning challenge gets done.
 * Shown only with enough data (≥ [MIN_NIGHTS] nights, ≥ [MIN_PER_GROUP] in each group) and a
 * meaningful difference (≥ [MIN_DIFFERENCE]). Otherwise nothing. Pure logic, unit tested.
 */
object SleepInsight {
    const val LONG_SLEEP_MINUTES = 7 * 60
    const val MIN_NIGHTS = 7
    const val MIN_PER_GROUP = 3
    const val MIN_DIFFERENCE = 0.15

    /** [nights] = (minutes asleep, seconds to finish the challenge) per night. */
    fun insight(nights: List<Pair<Int, Int>>): String? {
        val usable = nights.filter { it.second > 0 }
        if (usable.size < MIN_NIGHTS) return null
        val long = usable.filter { it.first >= LONG_SLEEP_MINUTES }.map { it.second }
        val short = usable.filter { it.first < LONG_SLEEP_MINUTES }.map { it.second }
        if (long.size < MIN_PER_GROUP || short.size < MIN_PER_GROUP) return null
        val l = long.average()
        val s = short.average()
        return when {
            l < s && (s - l) / s >= MIN_DIFFERENCE ->
                str(R.string.after_7_hours_of_sleep_you, ((s - l) / s * 100).roundToInt())
            s < l && (l - s) / l >= MIN_DIFFERENCE ->
                str(R.string.after_less_than_7_hours_of, ((l - s) / l * 100).roundToInt())
            else -> null
        }
    }

    /** Reads the linked nights from the database (call off the main thread). */
    suspend fun load(context: Context): String? {
        val db = AlarmDatabase.get(context)
        val sessions = db.sleepDao().getAll().associateBy { it.id }
        val pairs = db.wakeLogDao().getAll()
            .filter { it.completed && it.sleepSessionId != null }
            .groupBy { it.sleepSessionId }
            .mapNotNull { (id, logs) ->
                val first = logs.minBy { it.ringAt }
                sessions[id]?.let { it.sleepMinutes to first.challengeSeconds }
            }
        return insight(pairs)
    }
}
