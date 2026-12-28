package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookReadingPaceSessionTest {
    @Test fun scopeIsOpaqueAndProfileSpecific() {
        val main = HayBookReadingPacePolicy.bookKey("MAIN", "my-secret-title")!!
        val child = HayBookReadingPacePolicy.bookKey("CHILD", "my-secret-title")!!
        assertNotEquals(main, child)
        assertFalse(main.contains("my-secret-title"))
        assertNull(HayBookReadingPacePolicy.bookKey("GUEST", "book"))
        assertNull(HayBookReadingPacePolicy.bookKey("MAIN", ""))
    }

    @Test fun onlyAdjacentForwardVisiblePageWithMeasuredTimeCounts() {
        val k = HayBookReadingPacePolicy.bookKey("MAIN", "book")!!
        val other = HayBookReadingPacePolicy.bookKey("CHILD", "book")!!
        val visit = HayBookReadingPacePolicy.start(k, 4, 1000, true)!!
        assertEquals(25L, HayBookReadingPacePolicy.sample(visit, k, 4, 5, 26000, true))
        assertNull(HayBookReadingPacePolicy.sample(visit, k, 4, 6, 26000, true))
        assertNull(HayBookReadingPacePolicy.sample(visit, k, 4, 3, 26000, true))
        assertNull(HayBookReadingPacePolicy.sample(visit, other, 4, 5, 26000, true))
        assertNull(HayBookReadingPacePolicy.sample(visit, k, 4, 5, 26000, false))
        assertNull(HayBookReadingPacePolicy.sample(visit, k, 4, 5, 10999, true))
        assertNull(HayBookReadingPacePolicy.sample(visit, k, 4, 5, 601001, true))
        assertNull(HayBookReadingPacePolicy.sample(visit, k, 4, 5, 999, true))
        assertNull(HayBookReadingPacePolicy.start(k, 4, 1, false))
    }

    @Test fun sampleHistoryRejectsMalformedValuesAndKeepsBoundedRecentWindow() {
        assertEquals(emptyList<Long>(), HayBookReadingPacePolicy.decode(null))
        assertNull(HayBookReadingPacePolicy.decode("10,broken"))
        assertNull(HayBookReadingPacePolicy.decode("09"))
        assertNull(HayBookReadingPacePolicy.decode("601"))
        assertNull(HayBookReadingPacePolicy.decode("10,".repeat(80)))
        var samples = emptyList<Long>()
        for (n in 10L..50L) samples = HayBookReadingPacePolicy.append(samples, n)!!
        assertEquals((39L..50L).toList(), samples)
        assertEquals(samples, HayBookReadingPacePolicy.decode(samples.joinToString(",")))
        assertNull(HayBookReadingPacePolicy.append(samples, 1))
    }

    @Test fun estimateIsAbsentWithoutRealSamplesAndDoesNotOverflow() {
        assertNull(HayBookReadingPacePolicy.remainingMinutes(2, 10, listOf(60)))
        assertEquals(8, HayBookReadingPacePolicy.remainingMinutes(2, 10, listOf(60, 60)))
        assertEquals(Int.MAX_VALUE, HayBookReadingPacePolicy.remainingMinutes(0, Int.MAX_VALUE, listOf(600, 600)))
    }
}
