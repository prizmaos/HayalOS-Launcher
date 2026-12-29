package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvLocalMediaCinemaBudgetTest {
    @Test fun constrainedDecoderReportsLimitAndFocusedTileWins(){
        assertEquals(1,HayTvMultiBudgetPolicy.budget(8192,true,4).limit)
        assertEquals(2,HayTvMultiBudgetPolicy.budget(3071,false,8).limit)
        assertEquals(1,HayTvMultiBudgetPolicy.budget(8192,false,1).limit)
        assertEquals(setOf(3,0),HayTvMultiBudgetPolicy.activeSlots(listOf(0,1,2,3),3,setOf(0,1,3),2,true))
        assertTrue(HayTvMultiBudgetPolicy.activeSlots(listOf(0,1),0,setOf(0,1),4,false).isEmpty())
    }
    @Test fun ambientUsesOnlyNonBlackActualColors(){
        assertNull(HayTvCinemaAmbientPolicy.swatch(intArrayOf(0,0xff000000.toInt())))
        assertEquals(0xffd02040.toInt(),HayTvCinemaAmbientPolicy.swatch(intArrayOf(0xffe12f4f.toInt(),0xff000000.toInt())))
    }
    @Test fun archiveTargetsAreFiniteAndBounded(){
        assertNull(HayTvArchiveTimelinePolicy.target(Float.NaN,5000))
        assertNull(HayTvArchiveTimelinePolicy.target(.5f,0))
        assertEquals(5000L,HayTvArchiveTimelinePolicy.target(2f,5000))
        assertEquals(2500L,HayTvArchiveTimelinePolicy.target(.5f,5000))
        assertFalse(HayTvArchiveTimelinePolicy.valid(2500,5000,false))
        assertFalse(HayTvArchiveTimelinePolicy.valid(6000,5000,true))
        assertTrue(HayTvArchiveTimelinePolicy.valid(2500,5000,true))
    }
    @Test fun subtitlesUseSymmetricSafeInsets(){
        assertEquals(0 to 0,HayTvSubtitleInsetPolicy.padding(1920,1080,1f))
        assertEquals(192 to 108,HayTvSubtitleInsetPolicy.padding(1920,1080,.8f))
        assertEquals(0 to 0,HayTvSubtitleInsetPolicy.padding(1920,1080,Float.NaN))
    }
    @Test fun localSafIdentityCannotBecomeResumeOrBookmark(){
        assertNull(HayTvHistoryScope.resumeKey("MAIN",HAYTV_LOCAL_SAF_SOURCE,"saf:private"))
        assertNull(HayTvSceneBookmarkPolicy.mediaKey(HAYTV_LOCAL_SAF_SOURCE,"saf:private","movie"))
    }
}
