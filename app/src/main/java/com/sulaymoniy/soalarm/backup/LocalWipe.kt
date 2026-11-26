package com.sulaymoniy.soalarm.backup

import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.work.WorkManager
import com.sulaymoniy.soalarm.MainActivity
import com.sulaymoniy.soalarm.account.Account
import com.sulaymoniy.soalarm.alarm.AlarmScheduler
import com.sulaymoniy.soalarm.alarm.AlarmService
import com.sulaymoniy.soalarm.alarm.PromiseReminder
import com.sulaymoniy.soalarm.alarm.RingSession
import com.sulaymoniy.soalarm.alarm.WakeCheck
import com.sulaymoniy.soalarm.buddy.Buddy
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.run.RunService
import com.sulaymoniy.soalarm.settings.Protection
import com.sulaymoniy.soalarm.sleep.SleepService
import com.sulaymoniy.soalarm.sleep.WindDown
import com.sulaymoniy.soalarm.widget.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/**
 * "Erase all data on this phone": everything SoAlarm keeps here is removed, only the chosen
 * app language stays. Afterwards the app restarts at onboarding. The cloud backup (if any) is
 * not touched, but the phone is signed out.
 */
object LocalWipe {
    /** SharedPreferences files that survive: only the app language. */
    private val KEEP = setOf("language")

    suspend fun everything(context: Context) {
        val app = context.applicationContext
        // Stop anything that could still write (a run, a sleep session, a ring) first.
        withContext(Dispatchers.Main) {
            app.stopService(Intent(app, RunService::class.java))
            app.stopService(Intent(app, SleepService::class.java))
            app.stopService(Intent(app, AlarmService::class.java))
        }
        // Their onDestroy (which saves state) runs on the main thread: let it finish before erasing.
        delay(500)
        withContext(Dispatchers.IO) {
            val db = AlarmDatabase.get(app)
            db.alarmDao().getAll().forEach {
                AlarmScheduler.cancel(app, it.id)
                RingSession.cancelSnooze(app, it.id)
            }
            WakeCheck.cancel(app)
            runCatching { WorkManager.getInstance(app).cancelAllWork() }
            runCatching { Account.signOut(app) }
            Protection.removeAdmin(app)
            db.clearAllTables()

            val stores = listOf(app, app.createDeviceProtectedStorageContext())
            // Empty every prefs file (also the copies held in memory), then plan the reminders
            // again so they see "off" and cancel themselves, then delete the files.
            stores.forEach { ctx -> prefNames(ctx).forEach { ctx.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() } }
            runCatching { PromiseReminder.schedule(app) }
            runCatching { Buddy.scheduleHonesty(app) }
            runCatching { WindDown.plan(app) }
            stores.forEach { ctx -> prefNames(ctx).forEach { ctx.deleteSharedPreferences(it) } }

            // Night-sound clips, the run in progress, share images, gallery wallpapers, caches.
            stores.forEach { ctx ->
                ctx.filesDir.listFiles()?.forEach { it.deleteRecursively() }
                ctx.noBackupFilesDir.listFiles()?.forEach { it.deleteRecursively() }
                ctx.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            }
            app.getExternalFilesDir(null)?.listFiles()?.forEach { it.deleteRecursively() }
            NotificationManagerCompat.from(app).cancelAll()
        }
        Widgets.refreshNow(app)
        restart(app)
    }

    private fun prefNames(ctx: Context): List<String> =
        File(ctx.dataDir, "shared_prefs").listFiles()
            ?.filter { it.name.endsWith(".xml") }
            ?.map { it.name.removeSuffix(".xml") }
            ?.filter { it !in KEEP }
            .orEmpty()

    /** A fresh process, so nothing erased is still held in memory; the app opens at onboarding. */
    private fun restart(app: Context) {
        app.startActivity(
            Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
        android.os.Process.killProcess(android.os.Process.myPid())
    }
}
