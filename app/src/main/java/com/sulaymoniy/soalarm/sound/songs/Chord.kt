package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Score

/** Chord names to MIDI notes: "C", "Am", "Em7", "Fmaj7", "D9", "E7", "Gsus4", "Bb". */
internal object Chord {
    private val QUALITY = mapOf(
        "" to intArrayOf(0, 4, 7),
        "m" to intArrayOf(0, 3, 7),
        "7" to intArrayOf(0, 4, 7, 10),
        "m7" to intArrayOf(0, 3, 7, 10),
        "maj7" to intArrayOf(0, 4, 7, 11),
        "sus4" to intArrayOf(0, 5, 7),
        "9" to intArrayOf(0, 4, 10, 14),
        "6" to intArrayOf(0, 4, 7, 9),
    )

    /** The chord's root in [octave] and its other notes above it. */
    fun tones(name: String, octave: Int = 3): IntArray {
        val acc = name.length > 1 && (name[1] == '#' || name[1] == 'b')
        val rootName = name.substring(0, if (acc) 2 else 1)
        val quality = name.substring(rootName.length)
        val root = Score.midi(rootName.lowercase() + octave)
        return (QUALITY[quality] ?: error("Unknown chord $name")).map { root + it }.toIntArray()
    }

    fun root(name: String, octave: Int = 2): Int = tones(name, octave)[0]
}
