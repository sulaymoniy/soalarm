package com.sulaymoniy.soalarm.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Alarm::class, WakeLog::class, Promise::class, Run::class, SleepSession::class, SoundEvent::class, Shoe::class, CustomChallenge::class],
    version = 11,
    exportSchema = false,
)
abstract class AlarmDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun wakeLogDao(): WakeLogDao
    abstract fun promiseDao(): PromiseDao
    abstract fun runDao(): RunDao
    abstract fun sleepDao(): SleepDao

    companion object {
        /**
         * v1 -> v2: adds the per-alarm sound column. A real migration (not a destructive
         * fallback) so people keep the alarms they already set when they update the app.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE alarms ADD COLUMN soundUri TEXT")
            }
        }

        /** v2 -> v3: challenge type + math settings, ring-screen wallpaper, quick alarms. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE alarms ADD COLUMN challengeType TEXT NOT NULL DEFAULT 'WASH'")
                db.execSQL("ALTER TABLE alarms ADD COLUMN mathLevel INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE alarms ADD COLUMN mathCount INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE alarms ADD COLUMN wallpaperType TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE alarms ADD COLUMN wallpaperId TEXT")
                db.execSQL("ALTER TABLE alarms ADD COLUMN wallpaperUri TEXT")
                db.execSQL("ALTER TABLE alarms ADD COLUMN quick INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * v3 -> v4: emoji, volume, vibration, gentle wake-up, snooze, scan code and "skip once"
         * on alarms, plus the wake_log and promises tables. The alarms table is rebuilt, copying
         * every row, so the challenge value "WASH" can become "WASH_HANDS" together with its
         * column default. Upgraded alarms keep their old behaviour: full volume, vibration,
         * 60-second fade-in and no snooze.
         */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE alarms_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        hour INTEGER NOT NULL,
                        minute INTEGER NOT NULL,
                        days INTEGER NOT NULL,
                        label TEXT NOT NULL,
                        enabled INTEGER NOT NULL,
                        soundUri TEXT,
                        challengeType TEXT NOT NULL DEFAULT 'WASH_HANDS',
                        mathLevel INTEGER NOT NULL DEFAULT 1,
                        mathCount INTEGER NOT NULL DEFAULT 3,
                        wallpaperType TEXT NOT NULL DEFAULT 'NONE',
                        wallpaperId TEXT,
                        wallpaperUri TEXT,
                        quick INTEGER NOT NULL DEFAULT 0,
                        emoji TEXT NOT NULL DEFAULT '',
                        volume INTEGER NOT NULL DEFAULT 100,
                        vibrate INTEGER NOT NULL DEFAULT 1,
                        gentleWakeSeconds INTEGER NOT NULL DEFAULT 60,
                        snoozeMinutes INTEGER NOT NULL DEFAULT 5,
                        snoozeMaxCount INTEGER NOT NULL DEFAULT 0,
                        scanCodeValue TEXT,
                        skipNextUntil INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO alarms_new (id, hour, minute, days, label, enabled, soundUri, challengeType,
                        mathLevel, mathCount, wallpaperType, wallpaperId, wallpaperUri, quick)
                    SELECT id, hour, minute, days, label, enabled, soundUri,
                        CASE challengeType WHEN 'WASH' THEN 'WASH_HANDS' ELSE challengeType END,
                        mathLevel, mathCount, wallpaperType, wallpaperId, wallpaperUri, quick
                    FROM alarms
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE alarms")
                db.execSQL("ALTER TABLE alarms_new RENAME TO alarms")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS wake_log (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        date TEXT NOT NULL,
                        alarmId INTEGER NOT NULL,
                        ringAt INTEGER NOT NULL,
                        dismissedAt INTEGER NOT NULL,
                        snoozesUsed INTEGER NOT NULL,
                        challengeSeconds INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_wake_log_date ON wake_log (date)")
                db.execSQL("CREATE TABLE IF NOT EXISTS promises (date TEXT PRIMARY KEY NOT NULL, text TEXT NOT NULL)")
            }
        }

        /**
         * v4 -> v5: amounts for the stairs and push-up challenges, challenge type and
         * completion on the wake log, and the Quotes wallpaper realm removed (those alarms
         * move to the default Space image). Only ADD COLUMN and UPDATE: no rows are lost.
         * wake_log and promises already exist since v4.
         */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE alarms ADD COLUMN stairsSteps INTEGER NOT NULL DEFAULT 15")
                db.execSQL("ALTER TABLE alarms ADD COLUMN pushupCount INTEGER NOT NULL DEFAULT 10")
                db.execSQL(
                    "UPDATE alarms SET wallpaperType = 'SPACE', wallpaperId = 'space_andromeda', wallpaperUri = NULL " +
                        "WHERE wallpaperType = 'QUOTE'",
                )
                db.execSQL("ALTER TABLE wake_log ADD COLUMN challengeType TEXT NOT NULL DEFAULT 'WASH_HANDS'")
                db.execSQL("ALTER TABLE wake_log ADD COLUMN completed INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE TABLE IF NOT EXISTS promises (date TEXT PRIMARY KEY NOT NULL, text TEXT NOT NULL)")
            }
        }

        /**
         * v5 -> v6: runs, sleep sessions and night sounds (new tables), the smart-wake window on
         * alarms, and a link from the wake log to the night's sleep session. Only CREATE TABLE
         * and ADD COLUMN: existing rows are untouched.
         */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS runs (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "startedAt INTEGER NOT NULL, endedAt INTEGER NOT NULL, distanceM REAL NOT NULL, movingMs INTEGER NOT NULL, " +
                        "indoor INTEGER NOT NULL, goalKm REAL NOT NULL, calories INTEGER NOT NULL, splits TEXT NOT NULL, route TEXT NOT NULL)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS sleep_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "startedAt INTEGER NOT NULL, endedAt INTEGER NOT NULL, slots TEXT NOT NULL, sleepMinutes INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS sound_events (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "sessionId INTEGER NOT NULL, at INTEGER NOT NULL, label TEXT NOT NULL, file TEXT NOT NULL, peakDb REAL NOT NULL)",
                )
                db.execSQL("ALTER TABLE alarms ADD COLUMN smartWakeMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE wake_log ADD COLUMN sleepSessionId INTEGER")
            }
        }

        /**
         * v6 -> v7: several challenges per alarm, the wake-up check and per-alarm "prevent
         * power-off"; run notes, feel, shoes, elevation and goal mode; a shoes table. Only
         * ADD COLUMN and CREATE TABLE: no data is lost.
         */
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE alarms ADD COLUMN challenges TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE alarms ADD COLUMN wakeCheckMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE alarms ADD COLUMN preventPowerOff INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE runs ADD COLUMN note TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE runs ADD COLUMN feel INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE runs ADD COLUMN shoeId INTEGER")
                db.execSQL("ALTER TABLE runs ADD COLUMN elevationGainM REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE runs ADD COLUMN mode TEXT NOT NULL DEFAULT 'FREE'")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS shoes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT NOT NULL, addedAt INTEGER NOT NULL, retired INTEGER NOT NULL DEFAULT 0)",
                )
            }
        }

        /**
         * v7 -> v8: a name for each run (rename), and the full challenge list on each wake-up
         * (for achievements). ADD COLUMN only: nothing is lost.
         */
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE runs ADD COLUMN name TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE wake_log ADD COLUMN challenges TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v8 -> v9: the user's own run challenges (a new table only: nothing is lost). */
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `custom_challenges` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `metric` TEXT NOT NULL, `target` REAL NOT NULL, `startDate` TEXT NOT NULL, " +
                        "`endDate` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
                )
            }
        }

        /** v9 -> v10: adaptive difficulty and "Surprise me", both off for every alarm (nothing is lost). */
        /**
         * v10 -> v11: new wallpaper realms. Nature images move to Space/Landscape, Colors become
         * Simple, and alarms on the removed Success and Legends realms switch to the default
         * Space image. Only UPDATE: no rows are lost.
         */
        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE alarms SET wallpaperType = 'SPACE' WHERE wallpaperType = 'NATURE' AND wallpaperId IN ('nature_bahamas', 'nature_everest')")
                db.execSQL("UPDATE alarms SET wallpaperType = 'LANDSCAPE' WHERE wallpaperType = 'NATURE' AND wallpaperId IN ('nature_glacier', 'nature_paine')")
                db.execSQL("UPDATE alarms SET wallpaperType = 'SIMPLE' WHERE wallpaperType = 'COLOR'")
                db.execSQL(
                    "UPDATE alarms SET wallpaperType = 'SPACE', wallpaperId = 'space_andromeda', wallpaperUri = NULL " +
                        "WHERE wallpaperType IN ('SUCCESS', 'LEGENDS', 'NATURE', 'QUOTE')",
                )
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE alarms ADD COLUMN adaptiveLevel INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE alarms ADD COLUMN surpriseMe INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var instance: AlarmDatabase? = null

        fun get(context: Context): AlarmDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AlarmDatabase::class.java,
                    "soalarm.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11).build().also { instance = it }
            }
    }
}
