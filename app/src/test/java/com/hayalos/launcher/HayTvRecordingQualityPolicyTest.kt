package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvRecordingQualityPolicyTest {
    private val variants=listOf(
        HayTvRecordingQualityPolicy.Variant(0,0,500_000),
        HayTvRecordingQualityPolicy.Variant(1,720,2_000_000),
        HayTvRecordingQualityPolicy.Variant(2,1080,4_000_000),
        HayTvRecordingQualityPolicy.Variant(3,2160,10_000_000))
    @Test fun selectsActualMasterVariantOnly(){
        assertEquals(3,HayTvRecordingQualityPolicy.select(HayTvRecordingQualityPolicy.Quality.BEST,variants)?.index)
        assertEquals(2,HayTvRecordingQualityPolicy.select(HayTvRecordingQualityPolicy.Quality.FULL_HD,variants)?.index)
        assertEquals(1,HayTvRecordingQualityPolicy.select(HayTvRecordingQualityPolicy.Quality.HD,variants)?.index)
        assertEquals(0,HayTvRecordingQualityPolicy.select(HayTvRecordingQualityPolicy.Quality.ECONOMY,variants)?.index)
    }
    @Test fun unknownResolutionNeverSatisfiesExplicitResolution(){
        assertNull(HayTvRecordingQualityPolicy.select(HayTvRecordingQualityPolicy.Quality.HD,listOf(variants[0],variants[3])))
        assertNull(HayTvRecordingQualityPolicy.select(HayTvRecordingQualityPolicy.Quality.ECONOMY,listOf(variants[1].copy(bandwidth=0))))
    }
    @Test fun mediaWriteProtectsFinalizationMargin(){
        val mib=1024L*1024L
        val budget=HayTvRecordingBudgetPolicy.Settings(64,512)
        assertFalse(HayTvRecordingBudgetPolicy.canWriteMedia(budget,66*mib,1))
        assertTrue(HayTvRecordingBudgetPolicy.canWriteMedia(budget,67*mib,1))
        assertTrue(HayTvRecordingBudgetPolicy.canWrite(budget,66*mib,1))
        assertEquals(mib,HayTvRecordingBudgetPolicy.safeMediaBytes(budget,67*mib))
        assertEquals(0L,HayTvRecordingBudgetPolicy.safeMediaBytes(budget,Long.MIN_VALUE))
    }
}
