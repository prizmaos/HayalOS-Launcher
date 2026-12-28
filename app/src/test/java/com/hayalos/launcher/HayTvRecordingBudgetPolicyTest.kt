package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HayTvRecordingBudgetPolicyTest {

    private val mib = 1024L * 1024L

    @Test
    fun computesSafeRecordableBytesRespectingReserveAndCap() {
        val settings = HayTvRecordingBudgetPolicy.Settings(reserveMiB = 256, capMiB = 1024)
        assertEquals(0L, HayTvRecordingBudgetPolicy.safeRecordableBytes(settings, 200L * mib))
        assertEquals(300L * mib, HayTvRecordingBudgetPolicy.safeRecordableBytes(settings, 556L * mib))
        assertEquals(1024L * mib, HayTvRecordingBudgetPolicy.safeRecordableBytes(settings, 5000L * mib))
    }

    @Test
    fun flagsLowHeadroomBeforeStorageReachesReserve() {
        val settings = HayTvRecordingBudgetPolicy.Settings(reserveMiB = 256, capMiB = 2048)
        assertTrue(HayTvRecordingBudgetPolicy.isLowHeadroom(settings, 512L * mib)) // 256 MiB left
        assertFalse(HayTvRecordingBudgetPolicy.isLowHeadroom(settings, 2000L * mib))
        assertFalse(HayTvRecordingBudgetPolicy.isLowHeadroom(settings, 100L * mib)) // already exhausted, not merely low
    }

    @Test
    fun estimatesNominalRecordingMinutes() {
        val bytes = 1_200_000_000L // 1.2 GB decimal
        // 4 Mbps = 0.5 MB/s = 30 MB/min -> 40 min
        assertEquals(40, HayTvRecordingBudgetPolicy.estimatedMinutes(bytes, 4))
        // 8 Mbps -> 20 min
        assertEquals(20, HayTvRecordingBudgetPolicy.estimatedMinutes(bytes, 8))
        assertEquals(0, HayTvRecordingBudgetPolicy.estimatedMinutes(0L, 4))
    }
}
