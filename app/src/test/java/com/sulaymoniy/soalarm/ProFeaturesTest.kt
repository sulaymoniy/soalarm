package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.data.ChallengeStep
import com.sulaymoniy.soalarm.pro.ProFeatures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProFeaturesTest {
    private val wash = ChallengeStep(Challenge.WASH, 0)
    private val pushups = ChallengeStep(Challenge.PUSHUPS, 10)
    private val stairs = ChallengeStep(Challenge.STAIRS, 15)
    private val math = ChallengeStep(Challenge.MATH, 2)

    @Test
    fun proKeepsEverything() {
        val steps = listOf(pushups, wash, math)
        assertEquals(steps, ProFeatures.allowedSteps(steps, pro = true))
        assertEquals("soalarm:sound/wake_siren", ProFeatures.soundFor("soalarm:sound/wake_siren", pro = true))
    }

    @Test
    fun freeAlarmRingsWithItsFirstFreeChallenge() {
        assertEquals(listOf(wash), ProFeatures.allowedSteps(listOf(pushups, wash, math), pro = false))
        assertEquals(listOf(math), ProFeatures.allowedSteps(listOf(math, wash), pro = false))
    }

    @Test
    fun onlyProChallengesFallBackToMath() {
        val steps = ProFeatures.allowedSteps(listOf(pushups, stairs), pro = false)
        assertEquals(1, steps.size)
        assertEquals(Challenge.MATH, steps[0].type)
    }

    @Test
    fun proSoundsBecomeDawnButOwnSongsStay() {
        assertNull(ProFeatures.soundFor("soalarm:sound/wake_siren", pro = false))
        assertNull(ProFeatures.soundFor("soalarm:random/FUN", pro = false))
        assertEquals("soalarm:sound/ripple", ProFeatures.soundFor("soalarm:sound/ripple", pro = false))
        assertEquals("soalarm:random/CALM", ProFeatures.soundFor("soalarm:random/CALM", pro = false))
        assertEquals("soalarm:user/abc", ProFeatures.soundFor("soalarm:user/abc", pro = false))
        assertEquals("content://media/x", ProFeatures.soundFor("content://media/x", pro = false))
    }

    @Test
    fun locksAndNotes() {
        assertTrue(ProFeatures.challengeLocked(Challenge.PUSHUPS, pro = false))
        assertTrue(ProFeatures.challengeLocked(Challenge.SQUATS, pro = false))
        assertFalse(ProFeatures.challengeLocked(Challenge.WASH, pro = false))
        assertFalse(ProFeatures.realmLocked("SPACE", pro = false))
        assertTrue(ProFeatures.realmLocked("LEGENDS", pro = false))
        assertEquals("NONE", ProFeatures.wallpaperFor("NATURE", pro = false))
        assertEquals(0, ProFeatures.minutesFor(10, pro = false))
        assertTrue(ProFeatures.usesPro(listOf(wash, math), 0, 0, null))
        assertFalse(ProFeatures.usesPro(listOf(wash), 0, 0, null))
        assertTrue(ProFeatures.usesPro(listOf(wash), 5, 0, null))
    }
}
