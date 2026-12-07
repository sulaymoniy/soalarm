package com.sulaymoniy.soalarm.alarm

import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import com.sulaymoniy.soalarm.ui.DemoKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max

/** Where a ring is: ringing, a silent break while the user works, or the quiet no-more-breaks mode. */
enum class RingPhase { RINGING, GRACE, QUIET }

/**
 * The "Roger that" grace timer, as pure functions (unit tested).
 *
 * - "Roger that!" silences the alarm and starts the challenge with a [WINDOW_MS] inactivity timer.
 * - Real activity in the challenge resets the timer.
 * - The timer running out rings again at full volume (one timeout used).
 * - After [rounds] timeouts, "Roger that!" no longer silences: the alarm plays on at [QUIET_LEVEL],
 *   back to full after [WINDOW_MS] without activity, until every challenge is done.
 */
data class GraceState(
    val phase: RingPhase = RingPhase.RINGING,
    val timeouts: Int = 0,
    /** elapsedRealtime when the window ends (GRACE: rings again; QUIET: back to full). */
    val deadline: Long = 0L,
)

object Grace {
    const val WINDOW_MS = 30_000L
    const val QUIET_LEVEL = 0.35f

    /** Breaks allowed: the alarm's snooze count, at least 1 (so 1 when snooze is off). */
    fun rounds(snoozeMaxCount: Int): Int = max(1, snoozeMaxCount)

    fun noMoreBreaks(s: GraceState, rounds: Int): Boolean = s.timeouts >= rounds

    fun roger(s: GraceState, now: Long, rounds: Int): GraceState =
        if (noMoreBreaks(s, rounds)) s.copy(phase = RingPhase.QUIET, deadline = now + WINDOW_MS)
        else s.copy(phase = RingPhase.GRACE, deadline = now + WINDOW_MS)

    /** Real activity: the window starts again (in QUIET this also brings the volume back down). */
    fun activity(s: GraceState, now: Long): GraceState =
        if (s.phase == RingPhase.RINGING) s else s.copy(deadline = now + WINDOW_MS)

    /** The silent break ran out: ring again at full volume. */
    fun tick(s: GraceState, now: Long): GraceState =
        if (s.phase == RingPhase.GRACE && now >= s.deadline) GraceState(RingPhase.RINGING, s.timeouts + 1, 0L) else s

    /** 0..1 share of the alarm's set volume right now. */
    fun volume(s: GraceState, now: Long): Float = when (s.phase) {
        RingPhase.RINGING -> 1f
        RingPhase.GRACE -> 0f
        RingPhase.QUIET -> if (now >= s.deadline) 1f else QUIET_LEVEL
    }

    /** Vibrate while ringing, and in QUIET once it's back to full; never during a break. */
    fun vibrates(s: GraceState, now: Long): Boolean = when (s.phase) {
        RingPhase.RINGING -> true
        RingPhase.GRACE -> false
        RingPhase.QUIET -> now >= s.deadline
    }

    /** What counts as real activity for each challenge (each screen reports it with [RingFlow.activity]). */
    fun signalOf(kind: DemoKind): String = when (kind) {
        DemoKind.MATH -> "a keypad tap"
        DemoKind.WASH -> "a hand in the frame, or washing progress"
        DemoKind.PUSHUPS -> "a person in push-up pose, or a rep"
        DemoKind.SQUATS -> "a person in view, or a rep"
        DemoKind.STAIRS -> "a step"
        DemoKind.SCAN -> "a code-like pattern, or the phone moving"
        DemoKind.PROMISE -> "the light getting brighter, or speech"
        DemoKind.RUN_START -> "distance or steps increasing"
        DemoKind.WATER -> "the glass being touched or filled"
    }
}

/**
 * The grace timer of the ring in progress: in memory for the ring screen and the alarm service,
 * with the phase and timeouts saved (device-protected) so they survive the screen reopening or
 * the process being killed. A ring that comes back after process death rings first.
 */
object RingFlow {
    private const val PREFS = "ring_flow"
    private val _state = MutableStateFlow(GraceState())
    val state: StateFlow<GraceState> = _state.asStateFlow()

    @Volatile var rounds: Int = 1
        private set

    private fun now() = SystemClock.elapsedRealtime()
    private fun prefs(context: Context) = DirectBoot.prefs(context, PREFS)

    /** A ring starts (or comes back). A new ring starts fresh; a resumed one keeps its timeouts. */
    fun start(context: Context, snoozeMaxCount: Int, resumed: Boolean) {
        rounds = Grace.rounds(snoozeMaxCount)
        val p = prefs(context)
        if (!resumed) {
            p.edit { clear() }
            _state.value = GraceState()
            return
        }
        // Already running in this process (another start command for the same ring): keep it.
        if (_state.value != GraceState()) return
        val timeouts = p.getInt("timeouts", 0)
        val quiet = p.getString("phase", null) == RingPhase.QUIET.name
        // Back after process death: ring first (GRACE), or play full until activity (QUIET).
        _state.value = if (quiet) GraceState(RingPhase.QUIET, timeouts, now()) else GraceState(RingPhase.RINGING, timeouts, 0L)
    }

    fun roger(context: Context) = update(context) { Grace.roger(it, now(), rounds) }

    /** Called by challenge screens on real activity. Memory only (it can fire for every frame). */
    fun activity() {
        _state.value = Grace.activity(_state.value, now())
    }

    /** Called a few times a second by the alarm service. */
    fun tick(context: Context) = update(context) { Grace.tick(it, now()) }

    fun volume(): Float = Grace.volume(_state.value, now())
    fun vibrates(): Boolean = Grace.vibrates(_state.value, now())
    fun noMoreBreaks(): Boolean = Grace.noMoreBreaks(_state.value, rounds)

    /** 0..1 of the window left (for the countdown bar). */
    fun remaining(): Float {
        val s = _state.value
        if (s.phase == RingPhase.RINGING) return 0f
        return ((s.deadline - now()).toFloat() / Grace.WINDOW_MS).coerceIn(0f, 1f)
    }

    fun clear(context: Context) {
        _state.value = GraceState()
        prefs(context).edit { clear() }
    }

    private inline fun update(context: Context, f: (GraceState) -> GraceState) {
        val before = _state.value
        val after = f(before)
        if (after == before) return
        _state.value = after
        if (after.phase != before.phase || after.timeouts != before.timeouts) {
            prefs(context).edit { putString("phase", after.phase.name); putInt("timeouts", after.timeouts) }
        }
    }
}
