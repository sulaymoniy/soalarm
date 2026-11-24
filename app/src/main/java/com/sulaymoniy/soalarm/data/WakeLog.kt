package com.sulaymoniy.soalarm.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * One real alarm dismissal (never written for previews). [date] is the local day of the
 * ring, "yyyy-MM-dd". Times are epoch milliseconds.
 */
@Entity(tableName = "wake_log", indices = [Index("date")])
data class WakeLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val alarmId: Long,
    val ringAt: Long,
    val dismissedAt: Long,
    val snoozesUsed: Int,
    val challengeSeconds: Int,
    /** The alarm's challenge (Challenge.*). */
    @ColumnInfo(defaultValue = "WASH_HANDS") val challengeType: String = Challenge.WASH,
    /** False when the ring ended without the challenge being done (e.g. phone died mid-snooze). */
    @ColumnInfo(defaultValue = "1") val completed: Boolean = true,
    /** The night's sleep session, if "Good night" was used. */
    val sleepSessionId: Long? = null,
    /** Every challenge done in this wake-up, "TYPE:amount,…" (see ChallengeSteps). */
    @ColumnInfo(defaultValue = "") val challenges: String = "",
)

@Dao
interface WakeLogDao {
    @Insert
    suspend fun insert(log: WakeLog): Long

    @Query("SELECT * FROM wake_log ORDER BY date")
    fun observeAll(): Flow<List<WakeLog>>

    @Query("SELECT * FROM wake_log ORDER BY date")
    suspend fun getAll(): List<WakeLog>
}

/** The morning promise written the evening before, for [date] ("yyyy-MM-dd"). */
@Entity(tableName = "promises")
data class Promise(
    @PrimaryKey val date: String,
    val text: String,
)

@Dao
interface PromiseDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(promise: Promise)

    @Query("SELECT * FROM promises WHERE date = :date")
    suspend fun get(date: String): Promise?
}
