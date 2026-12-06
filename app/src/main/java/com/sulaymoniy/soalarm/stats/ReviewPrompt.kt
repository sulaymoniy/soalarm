package com.sulaymoniy.soalarm.stats

import android.app.Activity
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.content.edit
import com.sulaymoniy.soalarm.BuildConfig
import com.sulaymoniy.soalarm.alarm.DirectBoot

/**
 * Google Play's in-app review card, asked for only after a good moment: a 3- or 7-morning streak
 * finished cleanly (no fallback, no safe mode), no crash in the last two weeks, and at most once
 * every ~60 days. A good morning only marks it as due; the card is shown the next time the app is
 * opened normally, never on the ringing or lock screen. Inactive outside Google Play installs and
 * when the build switch is off (-PinAppReview=false).
 */
object ReviewPrompt {
    private const val PREFS = "review_prompt"
    private const val TAG = "ReviewPrompt"

    val STREAKS = setOf(3, 7)
    const val MIN_GAP_MS = 60L * 24 * 60 * 60 * 1000
    const val CRASH_QUIET_MS = 14L * 24 * 60 * 60 * 1000

    /** The rule (pure, unit tested). */
    fun qualifies(streak: Int, clean: Boolean, lastCrashAt: Long, lastAskedAt: Long, now: Long): Boolean =
        clean && streak in STREAKS &&
            (lastCrashAt == 0L || now - lastCrashAt > CRASH_QUIET_MS) &&
            (lastAskedAt == 0L || now - lastAskedAt > MIN_GAP_MS)

    /** End of a real alarm. [clean]: every challenge passed itself, without fallback or safe mode. */
    fun noteMorning(context: Context, streak: Int, clean: Boolean, now: Long = System.currentTimeMillis()) {
        if (!enabledInBuild()) return
        val p = DirectBoot.prefs(context, PREFS)
        if (qualifies(streak, clean, p.getLong("crash_at", 0L), p.getLong("asked_at", 0L), now)) {
            p.edit { putBoolean("due", true) }
        }
    }

    /** From the crash handler: no review prompt for a while after a crash. */
    fun noteCrash(context: Context) {
        DirectBoot.prefs(context, PREFS).edit(commit = true) {
            putLong("crash_at", System.currentTimeMillis())
            putBoolean("due", false)
        }
    }

    /** MainActivity, when it comes to the front: shows Google Play's card if one is due. */
    fun maybeShow(activity: Activity) {
        if (!enabledInBuild() || !installedFromPlay(activity)) return
        val p = DirectBoot.prefs(activity, PREFS)
        if (!p.getBoolean("due", false)) return
        // Counted as asked even if Play decides not to show it (it has its own quota).
        p.edit { putBoolean("due", false); putLong("asked_at", System.currentTimeMillis()) }
        runCatching {
            val manager = com.google.android.play.core.review.ReviewManagerFactory.create(activity)
            manager.requestReviewFlow().addOnCompleteListener { request ->
                if (request.isSuccessful && !activity.isFinishing) {
                    manager.launchReviewFlow(activity, request.result)
                }
            }
        }.onFailure { Log.w(TAG, "In-app review unavailable", it) }
    }

    private fun enabledInBuild(): Boolean = BuildConfig.IN_APP_REVIEW

    private fun installedFromPlay(context: Context): Boolean = runCatching {
        val pm = context.packageManager
        val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(context.packageName)
        }
        installer == "com.android.vending"
    }.getOrDefault(false)
}
