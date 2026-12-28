package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class HayTvSyncOffsetPolicyTest {
    @Test fun clampsAndSnapsSubtitleAndAudioOffsets() {
        assertEquals(-5000, HayTvSyncOffsetPolicy.clampSubtitle(-9000))
        assertEquals(5000, HayTvSyncOffsetPolicy.clampSubtitle(9000))
        assertEquals(250, HayTvSyncOffsetPolicy.clampSubtitle(220))
        assertEquals(-500, HayTvSyncOffsetPolicy.clampAudio(-900))
        assertEquals(500, HayTvSyncOffsetPolicy.clampAudio(900))
        assertEquals(50, HayTvSyncOffsetPolicy.clampAudio(42))
    }

    @Test fun formatsTurkishOffsetLabels() {
        assertEquals("0 ms", HayTvSyncOffsetPolicy.format(0))
        assertEquals("+250 ms", HayTvSyncOffsetPolicy.format(250))
        assertEquals("−25 ms", HayTvSyncOffsetPolicy.format(-25))
        assertEquals("+1,25 sn", HayTvSyncOffsetPolicy.format(1250))
        assertEquals("−2 sn", HayTvSyncOffsetPolicy.format(-2000))
    }

    @Test fun resolvesScopeKeySafely() {
        assertEquals("global", HayTvSyncOffsetPolicy.scopeKey("", ""))
        assertEquals("global", HayTvSyncOffsetPolicy.scopeKey("src1", ""))
        assertEquals("src1|ch2", HayTvSyncOffsetPolicy.scopeKey(" src1 ", " ch2 "))
    }
}
