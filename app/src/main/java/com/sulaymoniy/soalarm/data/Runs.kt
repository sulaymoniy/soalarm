package com.sulaymoniy.soalarm.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * One finished run. Routes stay on the phone only. [route] is "lat,lon,speed;…" and
 * [splits] the moving time (ms) at each full kilometre, "ms,ms,…".
 */
@Entity(tableName = "runs")
data class Run(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endedAt: Long,
    val distanceM: Double,
    val movingMs: Long,
    val indoor: Boolean,
    val goalKm: Double,
    /** Rough estimate only (shown as "estimate"). */
    val calories: Int,
    val splits: String,
    val route: String,
    /** The user's own note after the run. */
    @ColumnInfo(defaultValue = "") val note: String = "",
    /** "How did it feel": 1..5, 0 = not answered. */
    @ColumnInfo(defaultValue = "0") val feel: Int = 0,
    /** Shoe used, if the user tracks shoes. */
    val shoeId: Long? = null,
    /** Total climb in metres (GPS altitude, when available). */
    @ColumnInfo(defaultValue = "0") val elevationGainM: Double = 0.0,
    /** FREE, DISTANCE, TIME, PACE or INTERVALS. */
    @ColumnInfo(defaultValue = "FREE") val mode: String = "FREE",
    /** The user's own name for the run; empty = generated ("Monday Evening Run"). */
    @ColumnInfo(defaultValue = "") val name: String = "",
) {
    fun splitList(): List<Long> = splits.split(",").mapNotNull { it.toLongOrNull() }

    /** Time for each km (difference between consecutive splits). */
    fun kmTimes(): List<Long> = splitList().let { s -> s.mapIndexed { i, v -> v - (if (i == 0) 0 else s[i - 1]) } }

    fun routePoints(): List<Triple<Double, Double, Double>> = route.split(";").mapNotNull { p ->
        val f = p.split(",")
        if (f.size < 3) null else Triple(f[0].toDoubleOrNull() ?: return@mapNotNull null, f[1].toDoubleOrNull() ?: return@mapNotNull null, f[2].toDoubleOrNull() ?: 0.0)
    }

    /** GPS altitude per route point, where known. */
    fun altitudes(): List<Double> = route.split(";").mapNotNull { it.split(",").getOrNull(3)?.toDoubleOrNull() }

    val averagePaceSecPerKm: Double? get() = if (distanceM < 50) null else movingMs / 1000.0 / (distanceM / 1000.0)
}

@Dao
interface RunDao {
    @Insert
    suspend fun insert(run: Run): Long

    @Query("SELECT * FROM runs ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<Run>>

    @Query("SELECT * FROM runs ORDER BY startedAt DESC")
    suspend fun getAll(): List<Run>

    @Query("SELECT * FROM runs WHERE id = :id")
    suspend fun get(id: Long): Run?

    @Query("DELETE FROM runs WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE runs SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("UPDATE runs SET note = :note, feel = :feel, shoeId = :shoeId WHERE id = :id")
    suspend fun updateNote(id: Long, note: String, feel: Int, shoeId: Long?)

    @Insert
    suspend fun insertShoe(shoe: Shoe): Long

    @Query("SELECT * FROM shoes ORDER BY retired, addedAt DESC")
    fun observeShoes(): Flow<List<Shoe>>

    @Query("SELECT * FROM custom_challenges ORDER BY createdAt DESC")
    fun observeCustomChallenges(): Flow<List<CustomChallenge>>

    @Insert
    suspend fun insertChallenge(c: CustomChallenge): Long

    @Query("DELETE FROM custom_challenges WHERE id = :id")
    suspend fun deleteChallenge(id: Long)

    @Query("SELECT * FROM shoes ORDER BY retired, addedAt DESC")
    suspend fun shoes(): List<Shoe>

    @Query("UPDATE shoes SET retired = :retired WHERE id = :id")
    suspend fun retireShoe(id: Long, retired: Boolean)
}

/** Running shoes, to track their kilometres (reminder at 600 km). */
@Entity(tableName = "shoes")
data class Shoe(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val addedAt: Long,
    @ColumnInfo(defaultValue = "0") val retired: Boolean = false,
)

/**
 * One night. [slots] holds a restlessness value 0..100 for every 5 minutes, comma separated
 * (-1 = no data). [sleepMinutes] is the time asleep (from the Sleep API when available,
 * otherwise the session length minus the first restless stretch).
 */
@Entity(tableName = "sleep_sessions")
data class SleepSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endedAt: Long,
    val slots: String,
    val sleepMinutes: Int,
) {
    fun slotValues(): List<Int> = slots.split(",").mapNotNull { it.trim().toIntOrNull() }
}

/** A loud moment during a night, with a short clip kept on the phone for 7 days. */
@Entity(tableName = "sound_events")
data class SoundEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val at: Long,
    /** "loud", "ongoing" or "short". */
    val label: String,
    /** File name in the app's private clips folder. */
    val file: String,
    val peakDb: Double,
)

@Dao
interface SleepDao {
    @Insert
    suspend fun insert(session: SleepSession): Long

    @Query("SELECT * FROM sleep_sessions ORDER BY startedAt DESC LIMIT 1")
    suspend fun latest(): SleepSession?

    @Query("SELECT * FROM sleep_sessions WHERE id = :id")
    suspend fun get(id: Long): SleepSession?

    @Query("SELECT * FROM sleep_sessions ORDER BY startedAt DESC")
    suspend fun getAll(): List<SleepSession>

    @Insert
    suspend fun insertSound(event: SoundEvent): Long

    @Query("SELECT * FROM sound_events WHERE sessionId = :sessionId ORDER BY at")
    suspend fun soundsFor(sessionId: Long): List<SoundEvent>

    @Query("SELECT * FROM sound_events WHERE at < :before")
    suspend fun soundsBefore(before: Long): List<SoundEvent>

    @Query("SELECT * FROM sound_events")
    suspend fun allSounds(): List<SoundEvent>

    @Query("DELETE FROM sound_events WHERE id = :id")
    suspend fun deleteSound(id: Long)
}
