package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.ring.PromiseMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromiseMatchTest {
    private val promise = "Run 5 km before work, then call Mom!"

    @Test
    fun ignoresCaseAndPunctuation() {
        assertEquals(1.0, PromiseMatch.similarity(promise, "run 5 km before work then call mom"), 1e-9)
    }

    @Test
    fun smallRecognitionSlipsStillMatch() {
        // 1 wrong word out of 8 → 87.5 %
        assertTrue(PromiseMatch.matches(promise, listOf("run 5 km before work then call mum")))
    }

    @Test
    fun differentSentenceDoesNotMatch() {
        assertFalse(PromiseMatch.matches(promise, listOf("I want to sleep five more minutes")))
    }

    @Test
    fun halfTheSentenceIsNotEnough() {
        assertFalse(PromiseMatch.matches(promise, listOf("run 5 km")))
    }

    @Test
    fun anyGuessCanMatch() {
        assertTrue(PromiseMatch.matches(promise, listOf("fun five km", "run 5 km before work then call mom")))
    }

    @Test
    fun apostrophesAreDropped() {
        assertEquals(1.0, PromiseMatch.similarity("I'm getting up", "im getting up"), 1e-9)
    }

    @Test
    fun phraseFallbacks() {
        assertEquals("Read 10 pages", PromiseMatch.phrase("Read 10 pages", "Work"))
        assertEquals("Gym day today", PromiseMatch.phrase(null, "Gym day today"))
        assertEquals(PromiseMatch.DEFAULT_PROMISE, PromiseMatch.phrase(" ", "Work"))
    }
}
