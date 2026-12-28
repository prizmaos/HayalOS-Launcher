package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvCategorySearchTest {
    private val visible = listOf(
        "Tümü" to "Tümü", "Spor" to "Spor", "Çocuk" to "Çocuk",
        "Documentary" to "Belgesel", "Sezon 2" to "Sezon 2")
    @Test fun searchFindsTranslatedAndOriginalCategoryNames() {
        assertEquals(listOf("Documentary"), HayTvCategorySearch.keys(visible, "belgesel"))
        assertEquals(listOf("Documentary"), HayTvCategorySearch.keys(visible, "documentary"))
        assertEquals(listOf("Documentary"), HayTvCategorySearch.keys(visible, "belgesel doc"))
        assertEquals(listOf("Çocuk"), HayTvCategorySearch.keys(visible, "COCUK"))
        assertEquals(listOf("Sezon 2"), HayTvCategorySearch.keys(visible, "sezon 2"))
    }
    @Test fun blankPreservesVisiblePinOrderAndDuplicateKeysAreRemoved() {
        assertEquals(visible.map { it.first }, HayTvCategorySearch.keys(visible, " "))
        assertEquals(listOf("Spor"), HayTvCategorySearch.keys(visible + ("Spor" to "Spor"), "spor"))
    }
    @Test fun cannotRevealHiddenCategoriesOrTreatRegexAsWildcard() {
        assertTrue(HayTvCategorySearch.keys(visible, "Yetişkin").isEmpty())
        assertTrue(HayTvCategorySearch.keys(visible, ".*").isEmpty())
        assertTrue(HayTvCategorySearch.keys(visible, "\u0301").isEmpty())
        assertEquals(listOf("Spor"), HayTvCategorySearch.keys(visible, "spor" + " ".repeat(1000)))
    }
}
