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
     * null means the bundled "Orkney" song (R.raw.orkney).
     */
    val soundUri: String? = null,
    /** How this alarm is stopped: [Challenge.WASH] (default) or [Challenge.MATH]. */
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
    const val WASH = "WASH"
    const val MATH = "MATH"
}
