package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.sound.songs.Catalog
import com.sulaymoniy.soalarm.sound.synth.Master
import com.sulaymoniy.soalarm.sound.synth.Section
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10

class SoundsTest {
    private val sr = 22050

    @Test
    fun everySoundIsALoudnessMatchedSeamlessLoopWithoutClipping() {
        val rms = HashMap<Section, MutableList<Double>>()
        for (song in Catalog.ALARMS) {
            val r = song.render(sr, stereo = false)
            val c = r.channels[0]
            assertTrue("${song.id} is ${r.seconds} s", r.seconds in 20.0..40.0)
            assertTrue("${song.id} has NaN", c.none { it.isNaN() })
            val peak = c.maxOf { abs(it) }
            assertTrue("${song.id} peak ${20 * log10(peak)} dBFS", peak <= Master.PEAK + 1e-4f)
            // The jump from the last sample back to the first is no bigger than the sound's own steps.
            var maxStep = 0f
            for (i in 1 until c.size) maxStep = maxOf(maxStep, abs(c[i] - c[i - 1]))
            assertTrue("${song.id} clicks at the loop point", abs(c[0] - c[c.size - 1]) <= maxStep)
            rms.getOrPut(song.section) { mutableListOf() } += Master.rms(c)
        }
        assertTrue("Calm must be quieter than Loud", rms[Section.CALM]!!.max() < rms[Section.LOUD]!!.min())
        // Loud really is the loudest: every Loud sound beats every sound of every other section.
        val others = rms.filterKeys { it != Section.LOUD }.values.flatten()
        assertTrue("Loud must be the loudest", others.max() < rms[Section.LOUD]!!.min())
    }

    @Test
    fun eightSoundsInEverySection() {
        for (s in Section.entries) assertEquals("$s", 8, Catalog.ALARMS.count { it.section == s })
        assertEquals(Catalog.ALARMS.size, Catalog.ALARMS.map { it.id }.toSet().size)
    }

    @Test
    fun everySoundHasItsOwnMelodyAndRhythm() {
        // A sound's fingerprint: when its notes start (in 1/8 s) and how high they are against its
        // middle note. Two sounds sharing most of it would sound like the same tune.
        val prints = Catalog.ALARMS.associateWith { song ->
            val notes = song.notes()
            assertTrue("${song.id} plays no notes", notes.isNotEmpty())
            val mid = notes.map { it.second }.sorted()[notes.size / 2]
            notes.map { (beat, midi, _) -> Math.round(beat * 60.0 / song.bpm * 8) to midi - mid }.toSet()
        }
        val songs = prints.keys.toList()
        for (i in songs.indices) for (j in i + 1 until songs.size) {
            val a = prints.getValue(songs[i])
            val b = prints.getValue(songs[j])
            val same = a.intersect(b).size.toDouble() / a.union(b).size
            assertTrue("${songs[i].id} and ${songs[j].id} are ${(same * 100).toInt()}% the same", same < 0.5)
        }
    }

    @Test
    fun buboMotifRunsThroughTheSounds() {
        // Up a fourth, up a third (major or minor), down a step, on one instrument.
        fun quotes(song: com.sulaymoniy.soalarm.sound.synth.Song) = song.notes().groupBy { it.third }.values.any { line ->
            val n = line.map { it.second }
            n.indices.any { i -> i + 3 < n.size && n[i + 1] - n[i] == 5 && n[i + 2] - n[i + 1] in 3..4 && n[i + 3] - n[i + 2] in -2..-1 }
        }
        val count = Catalog.ALARMS.count { quotes(it) }
        assertTrue("only $count sounds quote Bubo's motif", count >= Catalog.ALARMS.size / 2)
        for (s in Section.entries) {
            val inSection = Catalog.ALARMS.filter { it.section == s }.count { quotes(it) }
            assertTrue("$s: only $inSection quote Bubo's motif", inSection >= 2)
        }
    }

    @Test
    fun soundsAreDeterministic() {
        val a = Catalog.DEFAULT.render(sr, stereo = false).pcm16()
        val b = Catalog.DEFAULT.render(sr, stereo = false).pcm16()
        assertArrayEquals(a, b)
    }

    @Test
    fun jingleIsAboutTwoSeconds() {
        val r = Catalog.JINGLE.render(sr, stereo = false)
        assertTrue("${r.seconds} s", r.seconds in 1.8..2.6)
    }

    /** ./gradlew testFullDebugUnitTest -PrenderSounds=<dir> writes 44.1 kHz stereo WAVs to listen to. */
    @Test
    fun renderForListening() {
        val dir = System.getProperty("renderSounds")?.takeIf { it.isNotBlank() } ?: return
        File(dir).mkdirs()
        for ((i, song) in Catalog.ALL.withIndex()) {
            val r = song.render(44100, stereo = true)
            val pcm = r.pcm16()
            val name = "%02d_%s_%s.wav".format(i + 1, song.section.name.lowercase(), song.id)
            val data = pcm.size * 2
            val b = ByteBuffer.allocate(44 + data).order(ByteOrder.LITTLE_ENDIAN)
            b.put("RIFF".toByteArray()).putInt(36 + data).put("WAVE".toByteArray())
            b.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(2).putInt(44100).putInt(44100 * 4).putShort(4).putShort(16)
            b.put("data".toByteArray()).putInt(data)
            for (s in pcm) b.putShort(s)
            File(dir, name).writeBytes(b.array())
        }
    }
}
