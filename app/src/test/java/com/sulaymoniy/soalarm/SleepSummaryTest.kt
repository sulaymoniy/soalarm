package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.sleep.SleepSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepSummaryTest {
    @Test
    fun sentence() {
        val calm = List(80) { 10 }
        assertEquals("You slept 6 h 48 min. Calm most of the night.", SleepSummary.sentence(408, calm))
        val restless = List(40) { if (it % 2 == 0) 80 else 10 }
        assertEquals("You slept 3 h 20 min. Restless for a good part of the night.", SleepSummary.sentence(200, restless))
        assertEquals("You slept 7 h 0 min.", SleepSummary.sentence(420, List(10) { -1 }))
    }

    @Test
    fun neverMentionsStagesOrMedicalTerms() {
        val text = (SleepSummary.sentence(300, List(60) { 30 }) + SleepSummary.EXPLANATION).lowercase()
        assertFalse("apnea" in text)
        assertFalse("diagnos" in text && "not to diagnose" !in text)
    }

    @Test
    fun sleepMinutesFromSegmentsOrMovement() {
        assertEquals(400, SleepSummary.sleepMinutes(List(90) { 10 }, 450, 400))
        // 4 restless slots (20 min) before falling asleep.
        val slots = listOf(80, 70, 60, 90) + List(86) { 10 }
        assertEquals(430, SleepSummary.sleepMinutes(slots, 450, 0))
    }

    @Test
    fun chunksAndSounds() {
        val slots = List(6) { 0 } + List(6) { 100 }
        val c = SleepSummary.chunks(slots, soundSlots = setOf(8))
        assertEquals(2, c.size)
        assertEquals(1f, c[0].calm, 1e-6f)
        assertEquals(0f, c[1].calm, 1e-6f)
        assertFalse(c[0].sound)
        assertTrue(c[1].sound)
    }

    @Test
    fun restlessPeriods() {
        val slots = listOf(10, 60, 70, 10, 10, 80, 90)
        assertEquals(listOf(1 until 3, 5 until 7), SleepSummary.restlessPeriods(slots))
    }
}
