package com.sulaymoniy.soalarm.alarm

import com.sulaymoniy.soalarm.data.ChallengeStep
import java.time.LocalDate
import kotlin.random.Random

/**
 * "Surprise me": one challenge each morning, picked from the alarm's chosen set, so mornings
 * don't become automatic. The pick is fixed for the day (screen, notification, a snooze and a
 * recreated screen all agree) and avoids repeating yesterday's. Pure Kotlin, unit tested.
 */
object Surprise {
    fun pick(steps: List<ChallengeStep>, alarmId: Long, day: LocalDate): List<ChallengeStep> {
        if (steps.size < 2) return steps
        val today = raw(steps.size, alarmId, day.toEpochDay())
        val yesterday = raw(steps.size, alarmId, day.toEpochDay() - 1)
        val i = if (today == yesterday) (today + 1) % steps.size else today
        return listOf(steps[i])
    }

    private fun raw(size: Int, alarmId: Long, epochDay: Long): Int = Random(alarmId * 1_000_003L + epochDay).nextInt(size)
}
