package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HayTvAgeRatingPolicyTest {
    @Test fun normalizesCommonRatingSystems() {
        assertEquals(HayTvAgeRatingPolicy.AgeRating("Genel", 0, true), HayTvAgeRatingPolicy.normalize("G"))
        assertEquals(HayTvAgeRatingPolicy.AgeRating("Genel", 0, true), HayTvAgeRatingPolicy.normalize("Genel İzleyici"))
        assertEquals(HayTvAgeRatingPolicy.AgeRating("7+", 7, true), HayTvAgeRatingPolicy.normalize("TV-Y7"))
        assertEquals(HayTvAgeRatingPolicy.AgeRating("PG (7+)", 7, true), HayTvAgeRatingPolicy.normalize("pg"))
        assertEquals(HayTvAgeRatingPolicy.AgeRating("13+", 13, true), HayTvAgeRatingPolicy.normalize("PG-13"))
        assertEquals(HayTvAgeRatingPolicy.AgeRating("14+", 14, true), HayTvAgeRatingPolicy.normalize("TV-14"))
        assertEquals(HayTvAgeRatingPolicy.AgeRating("16+", 16, true), HayTvAgeRatingPolicy.normalize("16+"))
        assertEquals(HayTvAgeRatingPolicy.AgeRating("18+", 18, true), HayTvAgeRatingPolicy.normalize("TV-MA"))
        assertEquals(HayTvAgeRatingPolicy.AgeRating("18+", 18, true), HayTvAgeRatingPolicy.normalize("R"))
    }

    @Test fun neverFabricatesSafeRatingForUnknownOrBlank() {
        for (input in listOf(null, "", "   ", "NR", "Unrated", "IMDb 8.4", "2024", "bilinmiyor")) {
            val rating = HayTvAgeRatingPolicy.normalize(input)
            assertFalse(rating.known)
            assertNull(rating.minAge)
            assertEquals("Yaş bilgisi yok", rating.label)
        }
    }

    @Test fun childPolicyBlocksUnratedAndOverAgeByDefault() {
        assertTrue(HayTvAgeRatingPolicy.allowForChild("G", maxAge = 7))
        assertTrue(HayTvAgeRatingPolicy.allowForChild("7+", maxAge = 7))
        assertFalse(HayTvAgeRatingPolicy.allowForChild("13+", maxAge = 7))
        assertFalse(HayTvAgeRatingPolicy.allowForChild("TV-MA", maxAge = 16))
        assertFalse(HayTvAgeRatingPolicy.allowForChild(null, maxAge = 12))
        assertFalse(HayTvAgeRatingPolicy.allowForChild("NR", maxAge = 12))
        assertTrue(HayTvAgeRatingPolicy.allowForChild("NR", maxAge = 12, allowUnrated = true))
    }

    @Test fun firstKnownSkipsUnknownValues() {
        val chosen = HayTvAgeRatingPolicy.firstKnown(listOf("", "NR", "PG-13", "18+"))
        assertEquals("13+", chosen.label)
        assertEquals("Yaş bilgisi yok", HayTvAgeRatingPolicy.firstKnown(listOf(null, "unknown")).label)
    }
}
