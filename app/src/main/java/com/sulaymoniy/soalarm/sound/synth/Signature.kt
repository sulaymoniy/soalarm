package com.sulaymoniy.soalarm.sound.synth

/**
 * SoAlarm's signature, "Bu-bo, wake up!": four notes, up a fourth, up a third, back one step,
 * the last one held (short-short-short-long). Many sounds quote it, in their own key, rhythm
 * and instrument, so the sounds feel like one family.
 */
object Bubo {
    /** Semitones from the key's tonic: sol, do, mi, re. */
    val STEPS = intArrayOf(-5, 0, 4, 2)

    /** Lengths in units: three short, one long. */
    val LENGTHS = doubleArrayOf(1.0, 1.0, 1.0, 3.0)

    /** Beats the motif takes with [unit]. */
    fun length(unit: Double) = LENGTHS.sum() * unit
}

/**
 * Plays the Bubo motif from [start] with [tonic] (a MIDI note) as "do". [unit] is the length of
 * one short note in beats. [steps] lets a sound bend it (minor third, octave jump) while keeping
 * the rhythm. Returns where it ended.
 */
fun Score.bubo(
    inst: Instrument,
    start: Double,
    tonic: Int,
    unit: Double = 0.5,
    vel: Float = 0.8f,
    pan: Float = 0f,
    steps: IntArray = Bubo.STEPS,
    legato: Double = 0.95,
): Double {
    var t = start
    for (i in steps.indices) {
        val len = Bubo.LENGTHS[i] * unit
        note(inst, t, tonic + steps[i], len * legato, if (i == 3) (vel * 1.1f).coerceAtMost(1f) else vel, pan)
        t += len
    }
    return t
}
