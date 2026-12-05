package com.sulaymoniy.soalarm.account

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.room.InvalidationTracker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sulaymoniy.soalarm.backup.LocalBackup
import com.sulaymoniy.soalarm.data.AlarmDatabase
import java.util.concurrent.TimeUnit

/**
 * When the cloud backup runs: a couple of minutes after something changes (debounced), once a
 * day, and on "Back up now" — always in the background and only with a network. Nothing here
 * runs for signed-out users, and the alarm never waits for it.
 */
object CloudSync {
    private const val NOW = "cloud_backup_now"
    private const val DAILY = "cloud_backup_daily"
    private const val DEBOUNCE_MIN = 2L

    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    private var watching = false

    // Strong reference: SharedPreferences only keeps weak ones.
    private var prefsListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    /** Called once Firebase is up: keeps the daily backup scheduled and watches for changes. */
    fun start(context: Context) {
        val app = context.applicationContext
        Account.listen()
        CloudBackup.refresh(app)
        if (!canBackUp(app)) return
        WorkManager.getInstance(app).enqueueUniquePeriodicWork(
            DAILY, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<BackupWorker>(1, TimeUnit.DAYS).setConstraints(online).build(),
        )
        if (watching) return
        watching = true
        runCatching {
            AlarmDatabase.get(app).invalidationTracker.addObserver(object : InvalidationTracker.Observer(LocalBackup.TABLES.keys.toTypedArray()) {
                override fun onInvalidated(tables: Set<String>) = changed(app)
            })
        }.onFailure { Log.w("CloudSync", "Can't watch the database", it) }
        prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> changed(app) }
        app.getSharedPreferences(LocalBackup.SETTINGS, Context.MODE_PRIVATE).registerOnSharedPreferenceChangeListener(prefsListener)
    }

    /** Signed in and the restore question answered. */
    private fun canBackUp(context: Context): Boolean {
        val uid = Account.current()?.uid ?: return false
        return CloudBackup.isDecided(context, uid)
    }

    /** Something changed: back up in a couple of minutes (each change restarts the wait). */
    fun changed(context: Context) {
        runCatching {
            if (!canBackUp(context)) return
            WorkManager.getInstance(context).enqueueUniqueWork(
                NOW, ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<BackupWorker>().setConstraints(online).setInitialDelay(DEBOUNCE_MIN, TimeUnit.MINUTES).build(),
            )
        }
    }

    /** "Back up now": as soon as there's a network. */
    fun now(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<BackupWorker>().setConstraints(online).build(),
        )
    }

    /** Signed out / account deleted: no more backups. */
    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(NOW)
        WorkManager.getInstance(context).cancelUniqueWork(DAILY)
        CloudBackup.forget(context)
    }

    class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            // A background run usually starts the app just for this, and Firebase starts on its
            // own thread: wait for it (or try again later) instead of skipping the backup.
            if (!FirebaseBoot.awaitReady()) return Result.retry()
            if (Account.current() == null) return Result.success()
            return runCatching { CloudBackup.backup(applicationContext) }
                .fold({ Result.success() }, { Log.w("CloudSync", "Backup failed", it); if (runAttemptCount < 5) Result.retry() else Result.failure() })
        }
    }
}
