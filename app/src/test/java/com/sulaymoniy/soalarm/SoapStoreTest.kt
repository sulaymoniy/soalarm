package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.alarm.SoapStore
import org.junit.Assert.assertEquals
import org.junit.Test

class SoapStoreTest {
    @Test
    fun wearsDownOverThirtyUses() {
        assertEquals(0f, SoapStore.wear(0), 1e-6f)
        assertEquals(0.5f, SoapStore.wear(15), 1e-6f)
        assertEquals(29f / 30f, SoapStore.wear(29), 1e-6f)
        assertEquals(0f, SoapStore.wear(30), 1e-6f) // fresh bar
    }

    @Test
    fun everyThirtyUnlocksTheNextSoap() {
        assertEquals("Ocean Mint", SoapStore.current(29).name)
        assertEquals("Lavender Discipline", SoapStore.current(30).name)
        assertEquals("Citrus Monk Mode", SoapStore.current(60).name)
        assertEquals(1, SoapStore.unlockedCount(0))
        assertEquals(3, SoapStore.unlockedCount(61))
    }

    @Test
    fun catalogueRepeatsAfterTheLastSoap() {
        val all = SoapStore.CATALOG.size * SoapStore.USES_PER_SOAP
        assertEquals(SoapStore.CATALOG.first(), SoapStore.current(all))
        assertEquals(SoapStore.CATALOG.size, SoapStore.unlockedCount(all * 3))
    }
}
