package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.ui.activeSection
import org.junit.Assert.assertEquals
import org.junit.Test

class SectionedPickerTest {
    private val headers = listOf(0, 9, 18, 30)

    @Test
    fun chipFollowsTheScroll() {
        assertEquals(0, activeSection(0, headers))
        assertEquals(0, activeSection(8, headers))
        assertEquals(1, activeSection(9, headers))
        assertEquals(2, activeSection(29, headers))
        assertEquals(3, activeSection(99, headers))
    }

    @Test
    fun emptySectionsStillPickTheLastReachedHeader() {
        // Two headers in a row (an empty section): the lower one wins once it's reached.
        assertEquals(0, activeSection(3, listOf(0, 4, 4)))
        assertEquals(2, activeSection(4, listOf(0, 4, 4)))
    }
}
