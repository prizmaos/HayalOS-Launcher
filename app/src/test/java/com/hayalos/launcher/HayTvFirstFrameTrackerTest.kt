package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvFirstFrameTrackerTest {
    @Test fun rejectsStaleMediaAndDuplicateSurfaceEvents() {
        val tracker = HayTvFirstFrameTracker()
        val old = tracker.begin(100L)
        val next = tracker.begin(200L)
        assertNull(tracker.accept(old, next, 230L, 240L))
        assertNull(tracker.accept(next, old, 230L, 240L))
        assertNull(tracker.accept(next, next, 199L, 240L))
        assertNull(tracker.accept(next, next, 250L, 240L))
        assertEquals(30L, tracker.accept(next, next, 230L, 240L))
        assertNull(tracker.accept(next, next, 250L, 260L))
        assertEquals(30L, tracker.elapsedMs)
        tracker.clear()
        assertNull(tracker.accept(next, next, 250L, 260L))
        assertNull(tracker.elapsedMs)
    }

    @Test fun validZeroLatencyIsNotConfusedWithNoMetricAndExtremeTimingRejected() {
        val tracker = HayTvFirstFrameTracker()
        val token = tracker.begin(1000L)
        assertNull(tracker.accept(token, token, 700_000L, 700_000L))
        assertEquals(0L, tracker.accept(token, token, 1000L, 1000L))
    }

    @Test fun localSampleExpiresAndRejectsMalformedOrFutureData() {
        val now = 1_800_000_000_000L
        val row = HayTvFrameSample(now, 510)
        assertEquals(row, HayTvFrameSample.decode(row.encode(), now))
        assertNull(HayTvFrameSample.decode("$now:-1", now))
        assertNull(HayTvFrameSample.decode("${now+1}:510", now))
        assertNull(HayTvFrameSample.decode("${now-31L*86_400_000}:510", now))
        assertNull(HayTvFrameSample.decode("$now:7:extra", now))
    }
}
