package com.sulaymoniy.soalarm.alarm

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.sulaymoniy.soalarm.ring.AlarmRingActivity

/**
 * Keeps the user on the ring screen while a real alarm rings (until every challenge is done).
 *
 * - Leaving it (Home, Recents, the notification shade, another app, locking the phone) is
 *   "away". After [BACK_AFTER_MS] away, the alarm plays at full volume again, even during a
 *   "Roger that" break, for every real alarm.
 * - With "Keep the alarm on screen" turned on (needs "Display over other apps"), the ring
 *   screen is also brought back about once a second while away.
 * - Never during a phone call (incoming, outgoing or emergency), never right after the
 *   emergency-call button, never in a preview or "Test it now" (those keep their exit), and
 *   nothing at all once the alarm is finished (the alarm service is gone by then).
 */
object RingLeash {
    private const val TAG = "RingLeash"

    /** Away this long before anything happens (a quick flicker of focus is not leaving). */
    const val BACK_AFTER_MS = 700L

    /** How often the ring screen is brought back while away. */
    const val RETRY_MS = 1_000L

    /** After the emergency-call button: no pulling back while the dialer is up. */
    const val EMERGENCY_MS = 3 * 60 * 1000L

    @Volatile private var here = false
    @Volatile private var seen = false
    @Volatile private var awaySince = 0L
    @Volatile private var allowUntil = 0L

    private fun now() = SystemClock.elapsedRealtime()

    /** A new ring (or the same ring coming back): nobody has seen the screen yet. */
    fun reset() {
        here = false
        seen = false
        awaySince = 0L
        allowUntil = 0L
    }

    /** The ring screen is in front with focus ([on]) or not. Main thread. */
    fun setHere(on: Boolean) {
        if (on == here) return
        here = on
        if (on) seen = true else awaySince = now()
    }

    /** The current screen needs to leave on purpose (the emergency dialer). */
    fun allowAway(ms: Long) {
        allowUntil = now() + ms
    }

    /** True while the user has left the ring screen of a real alarm (see [Leash.away]). */
    fun away(audio: AudioManager?): Boolean =
        Leash.away(seen, here, awaySince, now(), inCall(audio), allowUntil)

    /** Any call: ringing, in progress, VoIP. Calls always win over the alarm screen. */
    fun inCall(audio: AudioManager?): Boolean =
        audio != null && audio.mode != AudioManager.MODE_NORMAL && audio.mode != AudioManager.MODE_INVALID

    /** "Keep the alarm on screen" is on and Android still allows it. */
    fun enabled(context: Context): Boolean =
        runCatching { com.sulaymoniy.soalarm.settings.Prefs.get(context).keepOnScreen }.getOrDefault(false) &&
            Settings.canDrawOverlays(context)

    /** Brings the ring screen back to the front, and closes the notification shade if it's open. */
    fun pullBack(context: Context) {
        collapseShade(context)
        runCatching { context.startActivity(AlarmRingActivity.intent(context)) }
            .onFailure { Log.w(TAG, "Could not bring the ring screen back", it) }
    }

    /**
     * StatusBarManager.collapsePanels(): not public API, but allowed with EXPAND_STATUS_BAR (a
     * normal permission). If a phone refuses, the shade simply stays open.
     */
    @SuppressLint("WrongConstant")
    private fun collapseShade(context: Context) {
        runCatching {
            val sbm = context.getSystemService("statusbar") ?: return
            sbm.javaClass.getMethod("collapsePanels").invoke(sbm)
        }
    }

    /**
     * A 1-pixel invisible, untouchable window "over other apps". Android 15+ lets an app with
     * that permission open a screen from the background only while it shows such a window.
     */
    class Anchor(private val context: Context) {
        private var view: View? = null

        fun show() {
            if (view != null) return
            val wm = context.getSystemService(WindowManager::class.java) ?: return
            val v = View(context)
            val lp = WindowManager.LayoutParams(
                1, 1,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT,
            ).apply { gravity = Gravity.TOP or Gravity.START }
            runCatching { wm.addView(v, lp) }
                .onSuccess { view = v }
                .onFailure { Log.w(TAG, "Overlay not allowed", it) }
        }

        fun hide() {
            val v = view ?: return
            view = null
            runCatching { context.getSystemService(WindowManager::class.java)?.removeView(v) }
        }
    }
}

/** The leash's decision, as a pure function (unit tested). */
object Leash {
    /**
     * Away = the ring screen was shown at least once this ring ([seen]), isn't in front now,
     * and hasn't been for [RingLeash.BACK_AFTER_MS]; never during a call or the emergency allowance.
     */
    fun away(seen: Boolean, here: Boolean, awaySince: Long, now: Long, inCall: Boolean, allowUntil: Long): Boolean =
        seen && !here && !inCall && now >= allowUntil && now - awaySince >= RingLeash.BACK_AFTER_MS
}
