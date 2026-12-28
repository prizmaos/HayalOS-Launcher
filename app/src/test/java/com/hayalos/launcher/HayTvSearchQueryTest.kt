package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvSearchQueryTest {
    @Test fun searchesActualTurkishMetadataAcrossFields() {
        assertTrue(HayTvSearchQuery("cocuk haber").matches("Çocuk TV", "Haber"))
        assertTrue(HayTvSearchQuery("İSTANBUL 2024").entry("movie", "İstanbul", "", "", "", "2024", "", "", null, null))
        assertTrue(HayTvSearchQuery("yilmaz komedi").entry("movie", "Film", "", "Komedi", "", "", "Yılmaz", "", null, null))
        assertTrue(HayTvSearchQuery("yönetmen").entry("series", "Dizi", "", "", "", "", "", "Yönetmen", null, null))
        assertFalse(HayTvSearchQuery("yilmaz yok").entry("movie", "Film", "", "Komedi", "", "", "Yılmaz", "", null, null))
    }
    @Test fun seasonEpisodeSearchUsesProvidedNumbersOnly() {
        assertTrue(HayTvSearchQuery("sezon 2 bölüm 3").entry("episode", "Bölüm", "", "", "", "", "", "", 2, 3))
        assertTrue(HayTvSearchQuery("S02E03").entry("episode", "Bölüm", "", "", "", "", "", "", 2, 3))
        assertFalse(HayTvSearchQuery("s02e03").entry("episode", "Bölüm", "", "", "", "", "", "", null, null))
        assertFalse(HayTvSearchQuery("s02e03").entry("episode", "Bölüm", "", "", "", "", "", "", 2, 4))
        assertFalse(HayTvSearchQuery("s02e03").entry("live", "Kanal", "", "", "", "", "", "", 2, 3))
        assertFalse(HayTvSearchQuery("sezon 3 bölüm 2").entry("episode", "Bölüm", "", "", "", "", "", "", 2, 3))
    }
    @Test fun emptyLiteralAndNoInventedFields() {
        assertTrue(HayTvSearchQuery(" ").matches(""))
        assertTrue(HayTvSearchQuery("trt 1").matches("TRT 1"))
        assertFalse(HayTvSearchQuery(".*").matches("TRT 1"))
        assertFalse(HayTvSearchQuery("\u0301").matches("TRT 1"))
        assertFalse(HayTvSearchQuery("oyuncu").entry("radio","Radyo","","","","","Oyuncu","",null,null))
        assertTrue(HayTvSearchQuery("haber akşam").matches("Haber","Akşam programı"))
    }
}
