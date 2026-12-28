package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayPlayerRefreshRatePolicyTest {
    private fun mode(id:Int,hz:Float,w:Int=1920,h:Int=1080)=HayPlayerRefreshRatePolicy.Mode(id,w,h,hz)
    @Test fun matchesIntegerCadenceAndFractionalBroadcastRates() {
        assertTrue(HayPlayerRefreshRatePolicy.matches(23.976f,47.952f))
        assertTrue(HayPlayerRefreshRatePolicy.matches(25f,50f))
        assertFalse(HayPlayerRefreshRatePolicy.matches(24f,60f))
        assertFalse(HayPlayerRefreshRatePolicy.matches(-1f,60f))
        assertFalse(HayPlayerRefreshRatePolicy.matches(Float.NaN,60f))
    }
    @Test fun existingCompatibleModeWinsAndResolutionNeverChanges() {
        val current=mode(1,60f)
        assertEquals(current,HayPlayerRefreshRatePolicy.select(30f,current,listOf(mode(2,30f))))
        assertEquals(mode(3,48f),HayPlayerRefreshRatePolicy.select(24f,current,listOf(mode(2,48f,3840,2160),mode(3,48f),mode(4,24f))))
        assertNull(HayPlayerRefreshRatePolicy.select(24f,current,listOf(mode(2,48f,3840,2160))))
    }
    @Test fun unsupportedRatesDoNotRequestDisplayChange() {
        assertNull(HayPlayerRefreshRatePolicy.select(0f,mode(1,60f),listOf(mode(2,24f))))
        assertNull(HayPlayerRefreshRatePolicy.select(24f,mode(1,60f),listOf(mode(2,59.94f))))
    }
}
