package com.sulaymoniy.soalarm.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.DayOfWeek

/**
 * One alarm as stored in the database.
 *
 * [days] is a bit mask of repeat days: bit 0 = Monday ... bit 6 = Sunday.
 * 0 means "ring once".
 */
@Entity(tableName = "alarms")
data class Alarm(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hour: Int,
    val minute: Int,
    val days: Int = 0,
    val label: String = "",
    val enabled: Boolean = true,
    /**
     * The sound this alarm plays, as a content/resource URI string.
     * null means SoAlarm's default sound, "Dawn" (synthesized on the phone; see SoAlarmSounds).
     */
    val soundUri: String? = null,
    /** How this alarm is stopped: [Challenge.WASH] (default), [Challenge.MATH] or [Challenge.SCAN]. */
    @ColumnInfo(defaultValue = Challenge.WASH) val challengeType: String = Challenge.WASH,
    /** Math level 0 (easy) .. 4 (holy moly); see MathLevel. */
    @ColumnInfo(defaultValue = "1") val mathLevel: Int = 1,
    /** Number of math problems to solve, 1..5. */
    @ColumnInfo(defaultValue = "3") val mathCount: Int = 3,
    /** Wallpaper realm behind the ring screen (see Wallpapers.Realm), "NONE" = plain theme. */
    @ColumnInfo(defaultValue = "NONE") val wallpaperType: String = "NONE",
    /** Which wallpaper inside the realm. */
    val wallpaperId: String? = null,
    /** Gallery wallpaper: file name of the copy in device-protected storage. */
    val wallpaperUri: String? = null,
    /** Quick alarm: rings once, then deletes itself. */
    @ColumnInfo(defaultValue = "0") val quick: Boolean = false,
    /** Shown next to the label on the ring screen. */
    @ColumnInfo(defaultValue = "") val emoji: String = "",
    /** Alarm volume, 0..100 percent of the alarm stream. */
    @ColumnInfo(defaultValue = "100") val volume: Int = 100,
    @ColumnInfo(defaultValue = "1") val vibrate: Boolean = true,
    /** Seconds for the volume to rise from low to [volume]; 0 = full volume at once. */
    @ColumnInfo(defaultValue = "60") val gentleWakeSeconds: Int = 60,
    /** Snooze length in minutes (1, 3, 5 or 10). */
    @ColumnInfo(defaultValue = "5") val snoozeMinutes: Int = 5,
    /** Snoozes allowed per ring, 0..5; 0 = snooze off. Upgraded alarms get 0 (as before). */
    @ColumnInfo(defaultValue = "0") val snoozeMaxCount: Int = 3,
    /** The barcode/QR value the user must scan when [challengeType] is SCAN. */
    val scanCodeValue: String? = null,
    /** "Skip once": occurrences at or before this epoch-millis time don't ring. 0 = none. */
    @ColumnInfo(defaultValue = "0") val skipNextUntil: Long = 0,
    /** Stairs challenge: steps to climb up (and then back down), 10..30. */
    @ColumnInfo(defaultValue = "15") val stairsSteps: Int = 15,
    /** Push-up challenge: number of push-ups, 5..20. */
    @ColumnInfo(defaultValue = "10") val pushupCount: Int = 10,
    /** Smart wake: may ring up to this many minutes early during light sleep (0 = off). */
    @ColumnInfo(defaultValue = "0") val smartWakeMinutes: Int = 0,
    /** Up to 5 challenges run in order, "TYPE:amount,…" (see ChallengeSteps). Empty = [challengeType]. */
    @ColumnInfo(defaultValue = "") val challenges: String = "",
    /** Wake-up check this many minutes after dismissal (0 = off). */
    @ColumnInfo(defaultValue = "0") val wakeCheckMinutes: Int = 0,
    /** Close the power menu while this alarm rings (needs the accessibility service). */
    @ColumnInfo(defaultValue = "0") val preventPowerOff: Boolean = false,
    /** Suggest a harder or easier level from how this user's mornings go (never changes it alone). */
    @ColumnInfo(defaultValue = "0") val adaptiveLevel: Boolean = false,
    /** "Surprise me": each morning one challenge picked from [challenges] (see Surprise). */
    @ColumnInfo(defaultValue = "0") val surpriseMe: Boolean = false,
) {
    val repeats: Boolean get() = days != 0
}

object Days {
    /** Monday first, the way most of the world reads a week. */
    val ORDER: List<DayOfWeek> = DayOfWeek.entries

    const val WEEKDAYS = 0b0011111
    const val WEEKEND = 0b1100000
    const val EVERY_DAY = 0b1111111

    fun bit(day: DayOfWeek): Int = 1 shl (day.value - 1)

    fun has(mask: Int, day: DayOfWeek): Boolean = mask and bit(day) != 0

    fun toggle(mask: Int, day: DayOfWeek): Int = mask xor bit(day)
}

object Challenge {
    const val WASH = "WASH_HANDS"
    const val MATH = "MATH"
    const val SCAN = "SCAN"
    const val STAIRS = "STAIRS"
    const val PUSHUPS = "PUSHUPS"
    const val SQUATS = "SQUATS"
    const val WATER = "WATER"
    const val PROMISE = "PROMISE"
    const val RUN_START = "RUN_START"
}
