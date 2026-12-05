package com.sulaymoniy.soalarm.account

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.UserManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.sulaymoniy.soalarm.settings.Prefs

/**
 * Starts Firebase by hand (the automatic init provider is removed in the manifest), and only
 * once the phone has been unlocked. An alarm that rings right after a reboot runs before
 * unlock and never touches Firebase; nothing on the alarm path waits for it either. If
 * Firebase fails to start, the app simply works without an account and crash reports.
 */
object FirebaseBoot {
    @Volatile
    var ready = false
        private set

    fun start(app: Application) {
        if (app.getSystemService(UserManager::class.java)?.isUserUnlocked == false) {
            ContextCompat.registerReceiver(
                app,
                object : BroadcastReceiver() {
                    override fun onReceive(context: Context, intent: Intent) {
                        runCatching { app.unregisterReceiver(this) }
                        init(app)
                    }
                },
                IntentFilter(Intent.ACTION_USER_UNLOCKED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            return
        }
        init(app)
    }

    /**
     * Firebase starts on a background thread, so it never delays the first screen or an alarm
     * waking the app. Work waiting for it then runs on the main thread.
     */
    private fun init(app: Application) {
        Thread({
            runCatching {
                if (FirebaseApp.getApps(app).isEmpty()) FirebaseApp.initializeApp(app)
                // Crash reports only (no analytics), on unless the user turned them off.
                FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = Prefs.get(app).sendCrashReports
            }.onSuccess {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    ready = true
                    val pending = synchronized(onReady) { onReady.toList().also { onReady.clear() } }
                    pending.forEach { it(app) }
                    // Signed in: keep the background backup going (signed out: does nothing).
                    runCatching { CloudSync.start(app) }
                }
            }.onFailure { Log.w("FirebaseBoot", "Firebase unavailable; continuing without it", it) }
        }, "firebase-boot").start()
    }

    /** Waits up to [timeoutMs] for Firebase to start (it starts on its own thread); true when it did. */
    suspend fun awaitReady(timeoutMs: Long = 30_000): Boolean =
        ready || kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
            while (!ready) kotlinx.coroutines.delay(200)
            true
        } == true

    /** Work that needs Firebase, run once it has started (e.g. scheduling cloud backup). */
    private val onReady = mutableListOf<(Context) -> Unit>()

    fun whenReady(context: Context, block: (Context) -> Unit) {
        if (ready) block(context) else synchronized(onReady) { onReady += block }
    }

    /** Applies the "Send crash reports" switch. */
    fun setCrashReports(enabled: Boolean) {
        if (ready) runCatching { FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = enabled }
    }
}
