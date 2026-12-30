package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvRecordingStartPolicyTest{
    @Test fun quickRecordingIgnoresPersistedBackgroundChoice(){
        assertFalse(HayTvRecordingStartPolicy.background("Hızlı",true))
        assertTrue(HayTvRecordingStartPolicy.background("Saat",true))
        assertFalse(HayTvRecordingStartPolicy.background("EPG",false))
    }
    @Test fun manualStopNeedsNoChosenDuration(){
        assertEquals(120,HayTvRecordingStartPolicy.MANUAL_LIMIT_MINUTES)
        assertEquals(7_201_000L,HayTvRecordingStartPolicy.quickEnd(1000L,HayTvRecordingStartPolicy.MANUAL_LIMIT_MINUTES))
        assertFalse(HayTvRecordingStartPolicy.background("Hızlı",true))
    }
    @Test fun durationDoesNotDelayBeginning(){
        assertEquals(61_000L,HayTvRecordingStartPolicy.quickEnd(1000L,1))
        assertEquals(7_201_000L,HayTvRecordingStartPolicy.quickEnd(1000L,120))
        assertNull(HayTvRecordingStartPolicy.quickEnd(1000L,0))
        assertNull(HayTvRecordingStartPolicy.quickEnd(Long.MAX_VALUE,5))
    }
}
