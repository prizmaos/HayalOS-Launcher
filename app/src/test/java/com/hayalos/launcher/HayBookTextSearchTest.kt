package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookTextSearchTest {
    @Test fun findsRealPageOffsetsAndNearbyTextIgnoringCase() {
        val pages = listOf("Birinci sayfa. Başka metin.", "Önce ÇINAR sonra çınar ve son.")
        val result = HayBookTextSearch.find(pages, " çınar ")
        assertEquals(listOf(1,1), result.hits.map { it.page })
        assertEquals(listOf(5,17), result.hits.map { it.start })
        assertEquals(listOf("ÇINAR","çınar"), result.hits.map { pages[it.page].substring(it.start,it.end) })
        assertTrue(result.hits.all { it.preview.contains("Önce") && it.preview.contains("son") })
        assertFalse(result.partial)
    }

    @Test fun boundsMatchesAndScannedTextWithoutFakeCounts() {
        val result = HayBookTextSearch.find(listOf("aa aa aa"), "aa", maxMatches=2)
        assertEquals(2,result.hits.size)
        assertTrue(result.partial)
        val capped = HayBookTextSearch.find(listOf("abcdef", "needle"), "needle", maxChars=6)
        assertTrue(capped.hits.isEmpty())
        assertTrue(capped.partial)
        assertFalse(HayBookTextSearch.find(listOf("aa aa"), "aa", maxMatches=2).partial)
    }

    @Test fun blankAndUnsupportedSearchDoNotFabricateResults() {
        assertTrue(HayBookTextSearch.find(listOf("text"), " ").hits.isEmpty())
        assertTrue(HayBookTextSearch.find(emptyList(), "text").hits.isEmpty())
    }

    @Test fun cancellationHookStopsScanAndSnippetKeepsBoundedContext() {
        val hit=HayBookTextSearch.find(listOf("x".repeat(200)+"word"+"y".repeat(200)), "word").hits.single()
        assertTrue(hit.preview.length<170)
        assertTrue(hit.preview.startsWith("…"))
        assertTrue(hit.preview.endsWith("…"))
        var checked=false
        try {
            HayBookTextSearch.find(listOf("word"), "word") { checked=true; throw IllegalStateException("cancel") }
            fail("Cancellation callback must propagate")
        } catch (expected: IllegalStateException) { assertEquals("cancel",expected.message) }
        assertTrue(checked)
    }
}
