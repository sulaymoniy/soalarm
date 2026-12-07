package com.sulaymoniy.soalarm.alarm

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.data.ChallengeStep
import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ring.MathLevel
import com.sulaymoniy.soalarm.ring.WashConfig
import com.sulaymoniy.soalarm.ui.DemoKind

/**
 * The ringing notification's line: the first challenge still to do, with its settings
 * ("Do 10 push-ups"), plus "· 1 of 3" when the alarm has several. Pure Kotlin, unit tested.
 */
object ChallengeText {
    /** One short line per challenge type (the `when` is exhaustive over every type). */
    fun line(step: ChallengeStep, mathCount: Int): String = when (DemoKind.of(step.type)) {
        DemoKind.WASH -> str(R.string.notif_wash, WashConfig.WASH_SECONDS_REQUIRED.toInt())
        DemoKind.MATH -> plural(R.plurals.pl_notif_math, mathCount, mathCount, MathLevel.of(step.amount).title)
        DemoKind.SCAN -> str(R.string.notif_scan)
        DemoKind.WATER -> str(R.string.notif_water)
        DemoKind.PUSHUPS -> plural(R.plurals.pl_notif_pushups, step.amount, step.amount)
        DemoKind.SQUATS -> str(R.string.notif_squats, step.amount)
        DemoKind.STAIRS -> plural(R.plurals.pl_notif_stairs, step.amount, step.amount)
        DemoKind.PROMISE -> str(R.string.notif_promise)
        DemoKind.RUN_START -> str(R.string.notif_run_start)
        null -> str(R.string.notif_any)
    }

    /** [index] = the challenge being done now (0-based). */
    fun notification(steps: List<ChallengeStep>, index: Int, mathCount: Int): String {
        if (steps.isEmpty()) return str(R.string.notif_any)
        val i = index.coerceIn(0, steps.size - 1)
        val text = line(steps[i], mathCount)
        return if (steps.size > 1) text + str(R.string.notif_step_x_of_y, i + 1, steps.size) else text
    }
}
