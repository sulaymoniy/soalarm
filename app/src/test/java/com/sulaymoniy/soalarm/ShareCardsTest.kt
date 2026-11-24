package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.data.Run
import com.sulaymoniy.soalarm.run.Geo
import com.sulaymoniy.soalarm.share.ShareCards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ShareCardsTest {
    private val lat0 = 41.3
    private val lon0 = 69.28
    private val mPerDeg = 111_195.0

    private fun run(metres: Int) = Run(
        startedAt = 0, endedAt = 0, distanceM = metres.toDouble(), movingMs = 0, indoor = false, goalKm = 0.0, calories = 0, splits = "",
        route = (0..metres step 10).joinToString(";") { String.format(Locale.US, "%.6f,%.6f,3.00", lat0 + it / mPerDeg, lon0) },
    )

    @Test
    fun routeLosesItsFirstAndLast200Metres() {
        val pts = ShareCards.trimmedRoute(run(1000))
        val start = Geo.distanceM(lat0, lon0, pts.first().first, pts.first().second)
        val end = Geo.distanceM(lat0, lon0, pts.last().first, pts.last().second)
        assertTrue("starts at $start", start >= 199)
        assertTrue("ends at $end", end <= 801)
        assertEquals(600.0, end - start, 15.0)
    }

    @Test
    fun shortRoutesAreNotShown() {
        assertTrue(ShareCards.trimmedRoute(run(450)).isEmpty())
    }
}
