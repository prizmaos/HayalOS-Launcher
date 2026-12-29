package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvDetailIdentityPolicyTest {
    @Test fun exactIdentityAndKindAreRequiredForStrongMatch() {
        val q = HayTvDetailIdentityPolicy.Query("movie", listOf("Kış"), "2014", "tt1234567")
        assertEquals(HayTvDetailIdentityPolicy.Match.IMDB, q.match("movie", "Winter", "2014", "tt1234567", "other"))
        assertNull(q.match("series", "Kış", "2014", "tt1234567", "other"))
        assertNull(q.match("movie", "Kış", "2014", "tt7654321", "other"))
        assertNull(q.match("movie", "Kış", "2020", "tt1234567", "other"))
        assertEquals(HayTvDetailIdentityPolicy.Match.TITLE_YEAR, q.match("movie", "KIS (2014)", "2014", "", "item-x"))
    }
    @Test fun titleOnlyAndUndeclaredIdsNeverBecomeExactMatches() {
        val q = HayTvDetailIdentityPolicy.Query("movie", listOf("Güneş"), "", "tt1234567")
        assertEquals(HayTvDetailIdentityPolicy.Match.TITLE_ONLY, q.match("movie", "GÜNEŞ", "", "", "not-tt1234567-else"))
        assertEquals(HayTvDetailIdentityPolicy.Match.IMDB, q.match("movie", "Other", "", "", "tt1234567"))
        assertNull(q.match("movie", "Ay (Güneş)", "", "", "item"))
        assertNull(HayTvDetailIdentityPolicy.Query("episode", listOf("S01E01"), "", "tt1234567").match("episode", "S01E01", "", "tt1234567", "item"))
        assertEquals(HayTvDetailIdentityPolicy.Match.TITLE_ONLY,
            HayTvDetailIdentityPolicy.Query("live", listOf("TRT 1"), "", "").match("live", "TRT 1", "", "", "item"))
    }
}
