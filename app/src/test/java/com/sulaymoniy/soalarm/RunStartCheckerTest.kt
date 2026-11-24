package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.run.Geo
import com.sulaymoniy.soalarm.run.RunStartChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunStartCheckerTest {
    private val lat = 41.3111
    private val lon = 69.2797

    /** About [m] metres north of the start. */
    private fun north(m: Double) = lat + m / 111_195.0

    @Test
    fun haversineIsAccurateForShortDistances() {
        assertEquals(100.0, Geo.distanceM(lat, lon, north(100.0), lon), 0.5)
    }

    @Test
    fun waitsForAnAccurateStart() {
        val c = RunStartChecker()
        c.onFix(lat, lon, 45f)
        assertNull(c.start)
        c.onFix(lat, lon, 12f)
        assertEquals(lat, c.start!!.first, 1e-9)
    }

    @Test
    fun needsTwoGoodReadingsInARow() {
        val c = RunStartChecker()
        c.onFix(lat, lon, 8f)
        c.onFix(north(55.0), lon, 10f)
        assertFalse(c.done)
        c.onFix(north(58.0), lon, 10f)
        assertTrue(c.done)
    }

    @Test
    fun aSingleGpsJumpDoesNotCount() {
        val c = RunStartChecker()
        c.onFix(lat, lon, 8f)
        c.onFix(north(80.0), lon, 15f) // jump
        c.onFix(north(10.0), lon, 8f) // back near the start
        c.onFix(north(70.0), lon, 15f) // another jump
        assertFalse(c.done)
    }

    @Test
    fun inaccurateFarReadingsDoNotCount() {
        val c = RunStartChecker()
        c.onFix(lat, lon, 8f)
        c.onFix(north(60.0), lon, 30f)
        c.onFix(north(62.0), lon, 35f)
        assertFalse(c.done)
    }
}
