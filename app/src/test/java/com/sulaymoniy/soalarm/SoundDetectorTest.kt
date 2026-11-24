package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.sleep.SoundDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SoundDetectorTest {
    /** Feeds frames; returns the events that finished. */
    private fun SoundDetector.feed(db: List<Double>): List<SoundDetector.Event> =
        db.mapNotNull { onFrame(it); finished }

    private fun quiet(n: Int, level: Double = -60.0) = List(n) { level + (it % 3) * 0.5 }

    @Test
    fun aQuietRoomRecordsNothing() {
        val d = SoundDetector()
        assertEquals(emptyList<SoundDetector.Event>(), d.feed(quiet(600)))
    }

    @Test
    fun aShortKnockIsShort() {
        val d = SoundDetector()
        val events = d.feed(quiet(300) + List(3) { -40.0 } + quiet(40))
        assertEquals(1, events.size)
        assertEquals("short", events[0].label)
    }

    @Test
    fun aLoudBangIsLoud() {
        val d = SoundDetector()
        val events = d.feed(quiet(300) + List(4) { -20.0 } + quiet(40))
        assertEquals("loud", events.single().label)
    }

    @Test
    fun aLongSoundIsOngoing() {
        val d = SoundDetector()
        val events = d.feed(quiet(300) + List(40) { -40.0 } + quiet(40))
        assertEquals("ongoing", events.first().label)
    }

    @Test
    fun aNoisyRoomRaisesTheBaseline() {
        // A fan at -35 dB: the same -30 dB sound doesn't stand out any more.
        val d = SoundDetector()
        val events = d.feed(quiet(800, -35.0) + List(5) { -30.0 } + quiet(40, -35.0))
        assertEquals(emptyList<SoundDetector.Event>(), events)
        assertNull(d.finished)
    }
}
