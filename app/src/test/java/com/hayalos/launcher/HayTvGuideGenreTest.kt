package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test
import java.util.TimeZone

class HayTvGuideGenreTest {
    @Test fun suppliedGenresDeduplicateAndLimit() {
        assertEquals(listOf("Haber", "Spor"), HayTvGuidePolicy.genres(listOf("Haber", "", " haber ", "Spor")))
        assertEquals(30, HayTvGuidePolicy.genres((0..100).map { "Kategori $it" }).size)
    }
    @Test fun genreSelectionMatchesExactProviderLabel() {
        assertTrue(HayTvGuidePolicy.matchesGenre(" Spor ", "spor"))
        assertTrue(HayTvGuidePolicy.matchesGenre("", ""))
        assertFalse(HayTvGuidePolicy.matchesGenre("Spor Haber", "Spor"))
        assertFalse(HayTvGuidePolicy.matchesGenre("", "Spor"))
    }
    @Test fun dayKeyTracksDateAndTimezone() {
        val utc = TimeZone.getTimeZone("UTC")
        assertEquals(HayTvGuidePolicy.dayKey(0, utc), HayTvGuidePolicy.dayKey(86_399_999, utc))
        assertNotEquals(HayTvGuidePolicy.dayKey(0, utc), HayTvGuidePolicy.dayKey(86_400_000, utc))
        assertNotEquals(HayTvGuidePolicy.dayKey(0, utc), HayTvGuidePolicy.dayKey(0, TimeZone.getTimeZone("Europe/Istanbul")))
    }
}
