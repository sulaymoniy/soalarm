package com.sulaymoniy.soalarm.alarm

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str
import android.content.Context
import android.text.format.DateFormat
import com.sulaymoniy.soalarm.data.Alarm
import com.sulaymoniy.soalarm.data.Days
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Time math and human-friendly text for alarms. */
object AlarmTime {

    /**
     * The next moment strictly after [from] when [alarm] should ring. An occurrence skipped
     * with "Skip once" (at or before [Alarm.skipNextUntil]) is passed over.
     */
    fun nextTrigger(alarm: Alarm, from: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime {
        val next = nextOccurrence(alarm, from)
        return if (alarm.skipNextUntil > 0 && next.toInstant().toEpochMilli() <= alarm.skipNextUntil) {
            nextOccurrence(alarm, next)
        } else {
            next
        }
    }

    /** True while the alarm's next occurrence is being skipped. */
    fun isSkipping(alarm: Alarm, now: ZonedDateTime = ZonedDateTime.now()): Boolean =
        alarm.skipNextUntil > now.toInstant().toEpochMilli()

    /** "Tue 07:00": the occurrence that "Skip once" passes over. */
    fun skippedText(context: Context, alarm: Alarm): String {
        val at = java.time.Instant.ofEpochMilli(alarm.skipNextUntil).atZone(java.time.ZoneId.systemDefault())
        return at.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " " +
            formatTime(context, at.hour, at.minute)
    }

    private fun nextOccurrence(alarm: Alarm, from: ZonedDateTime): ZonedDateTime {
        val time = LocalTime.of(alarm.hour, alarm.minute)
        for (offset in 0L..7L) {
            val date = from.toLocalDate().plusDays(offset)
            val candidate = ZonedDateTime.of(date, time, from.zone)
            if (!candidate.isAfter(from)) continue
            if (!alarm.repeats || Days.has(alarm.days, candidate.dayOfWeek)) return candidate
        }
        // Unreachable: within 8 days every weekday appears.
        return from.plusDays(1)
    }

    /** Minutes until [trigger], rounded up so 7 h 29 min 30 s reads as 7 h 30 min. */
    private fun minutesUntil(trigger: ZonedDateTime, now: ZonedDateTime): Long =
        Duration.between(now, trigger).toMinutes().let { if (Duration.between(now, trigger).seconds % 60 > 0) it + 1 else it }

    /** "Rings in 7 h 30 min" */
    fun ringsInText(trigger: ZonedDateTime, now: ZonedDateTime = ZonedDateTime.now()): String =
        if (minutesUntil(trigger, now) < 1) str(R.string.rings_in_less_than_a_minute) else str(R.string.rings_in) + untilText(trigger, now)

    /** "7 h 30 min" (compact, for the water glass). */
    fun untilText(trigger: ZonedDateTime, now: ZonedDateTime = ZonedDateTime.now()): String {
        val totalMinutes = minutesUntil(trigger, now)
        if (totalMinutes < 1) return str(R.string.t_1_min)
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes / 60) % 24
        val minutes = totalMinutes % 60
        val parts = buildList {
            if (days > 0) add(str(R.string.unit_d, days))
            if (hours > 0 || days > 0) add(str(R.string.unit_h, hours))
            add(str(R.string.x_min, minutes))
        }
        return parts.joinToString(" ")
    }

    /** "7 hours 30 minutes" for TalkBack. */
    fun untilSpoken(trigger: ZonedDateTime, now: ZonedDateTime = ZonedDateTime.now()): String {
        val totalMinutes = minutesUntil(trigger, now)
        if (totalMinutes < 1) return str(R.string.less_than_a_minute)
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes / 60) % 24
        val minutes = totalMinutes % 60
        return buildList {
            if (days > 0) add(plural(R.plurals.pl_days, days.toInt(), days))
            if (hours > 0) add(plural(R.plurals.pl_hours, hours.toInt(), hours))
            if (minutes > 0) add(plural(R.plurals.pl_minutes, minutes.toInt(), minutes))
        }.joinToString(" ")
    }

    fun formatTime(context: Context, hour: Int, minute: Int): String {
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
        return LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
    }

    fun daysText(mask: Int): String = when (mask) {
        0 -> str(R.string.once)
        Days.EVERY_DAY -> str(R.string.every_day)
        Days.WEEKDAYS -> str(R.string.weekdays)
        Days.WEEKEND -> str(R.string.weekends)
        else -> Days.ORDER.filter { Days.has(mask, it) }
            .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
    }
}
