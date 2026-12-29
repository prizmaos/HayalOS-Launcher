package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageOverviewPolicyTest {

    @Test
    fun summarizesTotalsLargestCategoryAndExactReclaimableCache() {
        val report = StorageOverview.Report(
            internalTotal = 1000L,
            internalFree = 250L,
            rows = listOf(
                StorageOverview.Category("books", "HayBook", 400L, 4, 200L, partial = false),
                StorageOverview.Category("images", "Önbellek", 100L, 20, 10L, partial = false),
                StorageOverview.Category("recordings", "Kayıtlar", 0L, 0, 0L, partial = false)
            )
        )
        val summary = StorageOverviewPolicy.summarize(report)
        assertEquals(500L, summary.totalMeasuredBytes)
        assertFalse(summary.anyPartial)
        assertEquals("HayBook", summary.largestCategoryTitle)
        assertEquals(400L, summary.largestCategoryBytes)
        assertEquals(100L, summary.reclaimableCacheBytes)
        assertTrue(summary.reclaimableExact)
        assertEquals(25, summary.freeDiskRatioPercent)
        assertEquals(80, StorageOverviewPolicy.sharePercent(400L, 500L))
    }

    @Test
    fun suppressesReclaimableEstimateWhenImageScanIsPartial() {
        val report = StorageOverview.Report(
            internalTotal = null,
            internalFree = null,
            rows = listOf(
                StorageOverview.Category("images", "Önbellek", 500L, 10, 50L, partial = true)
            )
        )
        val summary = StorageOverviewPolicy.summarize(report)
        assertTrue(summary.anyPartial)
        assertFalse(summary.reclaimableExact)
        assertEquals(0L, summary.reclaimableCacheBytes)
    }

    @Test
    fun handlesLongOverflowSafely() {
        assertEquals(Long.MAX_VALUE, StorageOverviewPolicy.safeAdd(Long.MAX_VALUE - 5L, 100L))
    }
    @Test
    fun warningRecognizesPartialLowerBoundAndRejectsInvalidSettings() {
        val one=1024L*1024L*1024L
        assertTrue(StorageOverviewPolicy.warningCategory("recordings"))
        assertFalse(StorageOverviewPolicy.warningCategory("images"))
        assertFalse(StorageOverviewPolicy.validWarning(3))
        assertEquals(StorageOverviewPolicy.WarningStatus.OFF,StorageOverviewPolicy.warningStatus(one,false,0))
        assertEquals(StorageOverviewPolicy.WarningStatus.OFF,StorageOverviewPolicy.warningStatus(one,false,3))
        assertEquals(StorageOverviewPolicy.WarningStatus.BELOW_LIMIT,StorageOverviewPolicy.warningStatus(one-1,false,1))
        assertEquals(StorageOverviewPolicy.WarningStatus.PARTIAL_UNKNOWN,StorageOverviewPolicy.warningStatus(one-1,true,1))
        assertEquals(StorageOverviewPolicy.WarningStatus.LIMIT_REACHED,StorageOverviewPolicy.warningStatus(one,true,1))
        assertEquals(StorageOverviewPolicy.WarningStatus.LIMIT_REACHED,StorageOverviewPolicy.warningStatus(Long.MAX_VALUE,false,50))
    }
}
