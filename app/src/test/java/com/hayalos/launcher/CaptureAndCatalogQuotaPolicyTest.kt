package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class CaptureAndCatalogQuotaPolicyTest{
    @Test fun exactWaveHeaderAndRiffBound(){
        val p=HayCastLocalCaptureBudget
        assertEquals(44L,p.WAV_HEADER)
        assertTrue(p.audioCanAppend(p.MAX_WAV_DATA-4,4))
        assertFalse(p.audioCanAppend(p.MAX_WAV_DATA-4,5))
        assertFalse(p.audioCanAppend(p.MAX_WAV_DATA+1,0))
        assertFalse(p.audioCanAppend(-1,1))
        assertFalse(p.audioCanAppend(0,-1))
    }
    @Test fun reserveChunkNeverBelowNextWrite(){
        val p=HayCastLocalCaptureBudget
        assertEquals(0L,p.reserveTarget(1024,2048))
        assertEquals(p.AUDIO_RESERVATION_CHUNK,p.reserveTarget(1024,0))
        assertEquals(8L*1024*1024,p.reserveTarget(8*1024*1024,0))
    }
    @Test fun onlyBoundedLocalProducersDeclareHardQuotas(){
        assertEquals(setOf("catalogs","capture_wav","package_staging","transfer_payloads","recordings","book_payloads"),StorageCategoryQuota.integratedCategories)
        assertFalse("captures" in StorageCategoryQuota.integratedCategories)
        assertTrue("recordings" in StorageCategoryQuota.integratedCategories)
        assertTrue("book_payloads" in StorageCategoryQuota.integratedCategories)
        assertFalse(StorageCategoryQuotaPolicy.permits(1024L,null,0,1))
        assertTrue(StorageCategoryQuotaPolicy.permits(1024L,500,500,24))
        assertFalse(StorageCategoryQuotaPolicy.permits(1024L,500,500,25))
    }
}
