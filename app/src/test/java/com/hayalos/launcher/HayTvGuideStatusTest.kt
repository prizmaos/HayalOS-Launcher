package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvGuideStatusTest {
    @Test fun boundariesDoNotOverlap() {
        val now = 200L
        val ranges = listOf(100L to 200L, 200L to 300L, 201L to 300L)
        val expected = listOf(HayTvGuideStatus.PAST, HayTvGuideStatus.LIVE, HayTvGuideStatus.UPCOMING)
        ranges.zip(expected).forEach { (range, status) ->
            assertEquals(listOf(status), HayTvGuideStatus.values().filter {
                it != HayTvGuideStatus.ALL && HayTvGuidePolicy.matchesStatus(range.first, range.second, now, it)
            })
            assertTrue(HayTvGuidePolicy.matchesStatus(range.first, range.second, now, HayTvGuideStatus.ALL))
        }
    }

    @Test fun invalidIntervalsNeverMatch() {
        HayTvGuideStatus.values().forEach {
            assertFalse(HayTvGuidePolicy.matchesStatus(200L, 200L, 200L, it))
            assertFalse(HayTvGuidePolicy.matchesStatus(300L, 200L, 200L, it))
        }
    }
    @Test fun programMovesBetweenStatesAsClockAdvances() {
        assertTrue(HayTvGuidePolicy.matchesStatus(100L, 200L, 99L, HayTvGuideStatus.UPCOMING))
        assertTrue(HayTvGuidePolicy.matchesStatus(100L, 200L, 150L, HayTvGuideStatus.LIVE))
        assertTrue(HayTvGuidePolicy.matchesStatus(100L, 200L, 200L, HayTvGuideStatus.PAST))
    }
}
