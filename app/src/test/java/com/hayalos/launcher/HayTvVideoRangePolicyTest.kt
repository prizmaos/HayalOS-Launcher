package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvVideoRangePolicyTest {
    private val p=HayTvVideoRangePolicy
    @Test fun distinguishesInputMetadataWithoutGuessing(){
        assertEquals(HayTvVideoRangePolicy.Range.DOLBY,p.range(true,HayTvVideoRangePolicy.Transfer.UNKNOWN))
        assertEquals(HayTvVideoRangePolicy.Range.PQ,p.range(false,HayTvVideoRangePolicy.Transfer.PQ))
        assertEquals(HayTvVideoRangePolicy.Range.HLG,p.range(false,HayTvVideoRangePolicy.Transfer.HLG))
        assertEquals(HayTvVideoRangePolicy.Range.SDR,p.range(false,HayTvVideoRangePolicy.Transfer.SDR))
        assertEquals(HayTvVideoRangePolicy.Range.UNKNOWN,p.range(false,HayTvVideoRangePolicy.Transfer.UNKNOWN))
    }
    @Test fun capRequiresBothSupportedFitAndLargerChoice(){
        val hd=HayTvVideoRangePolicy.Size(1280,720);val fhd=HayTvVideoRangePolicy.Size(1920,1080)
        assertTrue(p.canLimit(hd,listOf(hd,fhd)))
        assertFalse(p.canLimit(hd,listOf(fhd)))
        assertFalse(p.canLimit(hd,listOf(hd,HayTvVideoRangePolicy.Size(-1,-1))))
        assertFalse(p.canLimit(HayTvVideoRangePolicy.Size(0,0),listOf(hd,fhd)))
        assertFalse(p.fits(HayTvVideoRangePolicy.Size(720,1280),hd))
    }
    @Test fun displayEvidenceIsNotInferredFromOtherHdrTypes(){
        assertEquals(true,p.advertised(HayTvVideoRangePolicy.Range.PQ,setOf("HDR10+")))
        assertEquals(false,p.advertised(HayTvVideoRangePolicy.Range.DOLBY,setOf("HDR10")))
        assertEquals(false,p.advertised(HayTvVideoRangePolicy.Range.HLG,emptySet()))
        assertNull(p.advertised(HayTvVideoRangePolicy.Range.UNKNOWN,emptySet()))
    }
}
