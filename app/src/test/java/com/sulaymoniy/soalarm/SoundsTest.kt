package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.sound.songs.Catalog
import com.sulaymoniy.soalarm.sound.synth.Master
import com.sulaymoniy.soalarm.sound.synth.Section
import org.junit.Assert.assertArrayEquals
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
