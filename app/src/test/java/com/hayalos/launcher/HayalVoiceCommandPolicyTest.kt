package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HayalVoiceCommandPolicyTest {

    @Test
    fun routesSettingsSearchWithoutMutatingForOwner() {
        val route = HayalVoiceCommandPolicy.parse(listOf("ses gecikmesini ayarla"), owner = true)
        assertEquals(HayalVoiceCommandPolicy.Route.SettingsSearch("ses gecikmesini"), route)

        val searchInSettings = HayalVoiceCommandPolicy.parse(listOf("ayarlarda bildirim ara"), owner = true)
        assertEquals(HayalVoiceCommandPolicy.Route.SettingsSearch("bildirim"), searchInSettings)

        val dedicatedPage = HayalVoiceCommandPolicy.parse(listOf("Ekran boyutunu ayarla"), owner = true)
        assertEquals(HayalVoiceCommandPolicy.Route.Page("safe_area"), dedicatedPage)
    }

    @Test
    fun blocksOwnerOnlySettingsAndPagesForChildOrGuest() {
        assertNull(HayalVoiceCommandPolicy.parse(listOf("ayarlarda depolama ara"), owner = false))
        assertNull(HayalVoiceCommandPolicy.parse(listOf("güncelleme merkezi aç"), owner = false))
        assertNull(HayalVoiceCommandPolicy.parse(listOf("haycast"), owner = false))
        assertEquals(
            HayalVoiceCommandPolicy.Route.Page("haybook"),
            HayalVoiceCommandPolicy.parse(listOf("HayBook aç"), owner = false)
        )
    }

    @Test
    fun parsesBrowseModesAndTrailingTurkishQueries() {
        assertEquals(
            HayalVoiceCommandPolicy.Route.Browse("live", ""),
            HayalVoiceCommandPolicy.parse(listOf("Canlı TV aç"), owner = true)
        )
        assertEquals(
            HayalVoiceCommandPolicy.Route.Browse("radio", "slow turk"),
            HayalVoiceCommandPolicy.parse(listOf("radyo slow türk aç"), owner = false)
        )
        assertEquals(
            HayalVoiceCommandPolicy.Route.Browse("live", "trt haber"),
            HayalVoiceCommandPolicy.parse(listOf("TRT Haber kanalı"), owner = false)
        )
        assertEquals(
            HayalVoiceCommandPolicy.Route.Browse("movie", "belgesel"),
            HayalVoiceCommandPolicy.parse(listOf("film belgesel bul"), owner = false)
        )
    }

    @Test
    fun prioritizesStructuredMatchOverFallbackFilter() {
        val route = HayalVoiceCommandPolicy.parse(
            listOf("bir şey", "radyoyu aç"),
            owner = false
        )
        assertEquals(HayalVoiceCommandPolicy.Route.Browse("radio", ""), route)
    }

    @Test
    fun resolvesTurkishChannelSpellingVariationsAndKeepsMultipleMatches() {
        val channels = listOf("TRT 1 HD", "TRT 1", "TRT Haber", "Show TV", "Kanal D", "ATV")

        val showMatch = HayalVoiceCommandPolicy.resolveVoiceChannelMatches("şov tv", channels)
        assertTrue(showMatch.firstOrNull() == "Show TV")

        val kanalDMatch = HayalVoiceCommandPolicy.resolveVoiceChannelMatches("kanald", channels)
        assertEquals(listOf("Kanal D"), kanalDMatch)

        val trtMatches = HayalVoiceCommandPolicy.resolveVoiceChannelMatches("trt1", channels)
        assertTrue("Multiple TRT 1 variants must stay selectable", trtMatches.size >= 2)
        assertEquals("TRT 1", trtMatches.first())
    }
}
