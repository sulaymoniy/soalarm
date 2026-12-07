package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.ring.PushupCounter
import org.junit.Assert.assertEquals
import org.junit.Test

class PushupCounterTest {

    private fun PushupCounter.rep(start: Long, msPerRep: Long = 1500) {
        onAngle(170.0, start)
        onAngle(120.0, start + msPerRep / 4)
        onAngle(80.0, start + msPerRep / 2)
        onAngle(120.0, start + msPerRep * 3 / 4)
        onAngle(170.0, start + msPerRep)
    }

    @Test
    fun countsFullReps() {
        val c = PushupCounter()
        repeat(5) { c.rep(it * 1600L) }
        assertEquals(5, c.count)
    }

    @Test
    fun squatsCountKneeBendsPast110() {
        val c = PushupCounter(straightDeg = PushupCounter.SQUAT_STRAIGHT_DEG, bentDeg = PushupCounter.SQUAT_BENT_DEG)
        c.onAngle(172.0, 0)
        c.onAngle(125.0, 500) // a shallow dip is not a squat
        c.onAngle(170.0, 1000)
        assertEquals(0, c.count)
        c.onAngle(100.0, 1600)
        c.onAngle(165.0, 2200)
        assertEquals(1, c.count)
    }

    @Test
    fun halfRepsDontCount() {
        val c = PushupCounter()
        c.onAngle(170.0, 0)
        c.onAngle(110.0, 500) // never below 90
        c.onAngle(170.0, 1000)
        assertEquals(0, c.count)
    }

    @Test
    fun tooFastRepsAreIgnored() {
        val c = PushupCounter()
        c.rep(0, msPerRep = 1000)
        c.rep(1100, msPerRep = 300) // ends 400 ms after the last rep
        assertEquals(1, c.count)
        c.rep(2400, msPerRep = 1000)
        assertEquals(2, c.count)
    }

    @Test
    fun framesWithoutAPoseAreIgnored() {
        val c = PushupCounter()
        c.onAngle(170.0, 0)
        c.onAngle(null, 300)
        c.onAngle(80.0, 600)
        c.onAngle(null, 900)
        c.onAngle(170.0, 1200)
        assertEquals(1, c.count)
    }

    @Test
    fun mustStartStraight() {
        val c = PushupCounter()
        c.onAngle(80.0, 0)
        c.onAngle(170.0, 1000)
        assertEquals(0, c.count)
    }

    @Test
    fun angleMath() {
        assertEquals(90.0, PushupCounter.angle(0f, 1f, 0f, 0f, 1f, 0f), 0.001)
        assertEquals(180.0, PushupCounter.angle(-1f, 0f, 0f, 0f, 1f, 0f), 0.001)
        assertEquals(45.0, PushupCounter.angle(1f, 1f, 0f, 0f, 1f, 0f), 0.001)
    }
}
