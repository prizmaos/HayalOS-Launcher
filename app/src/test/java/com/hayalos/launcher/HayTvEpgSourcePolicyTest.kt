package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvEpgSourcePolicyTest{
    @Test fun correctTurkishPrefixAndNoAmbiguousPlaylist(){
        assertEquals(HayTvEpgSourcePolicy.name("TRT 1 HD"),HayTvEpgSourcePolicy.name("TR: TRT 1"))
        assertEquals("trt1",HayTvEpgSourcePolicy.name("TRT 1"))
        assertEquals("now",HayTvEpgSourcePolicy.name("FOX HD",true))
        assertEquals("fox",HayTvEpgSourcePolicy.name("FOX HD"))
        assertEquals("https://example.org/guide.xml.gz",HayTvEpgSourcePolicy.playlistGuide("#EXTM3U x-tvg-url=\"https://example.org/guide.xml.gz\""))
        assertNull(HayTvEpgSourcePolicy.playlistGuide("#EXTM3U url-tvg=\"http://example.org/guide.xml\""))
        assertNull(HayTvEpgSourcePolicy.playlistGuide("#EXTM3U url-tvg=\"https://one.org/a,https://two.org/b\""))
    }
    @Test fun xmltvTimesUseExplicitZoneOrUtcAndRejectImpossibleDates(){
        assertEquals(HayTvEpgSourcePolicy.date("20261228180000 Z"),HayTvEpgSourcePolicy.date("20261228210000 +0300"))
        assertEquals(HayTvEpgSourcePolicy.date("20261228180000 Z"),HayTvEpgSourcePolicy.date("20261228180000"))
        assertEquals(HayTvEpgSourcePolicy.date("20261228180000 Z"),HayTvEpgSourcePolicy.date("202612282100 +03:00"))
        assertNull(HayTvEpgSourcePolicy.date("20260231000000 +0300"))
        assertNull(HayTvEpgSourcePolicy.date("20261228210000 garbage"))
    }
}
