package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvEpgManualMappingTest {
    private val source=IptvSource("s","Kaynak","m3u","https://example.test/list")
    private val entry=IptvEntry("one","TRT 1 HD","https://example.test/stream",epgId="Local.One",sourceId="s")
    @Test fun sourceScopeChangesWithSourceAddressAccountAndGuide() {
        val key=HayTvEpgManualMappingPolicy.scopeKey(source)
        assertFalse(key.contains(source.address))
        assertNotEquals(key,HayTvEpgManualMappingPolicy.scopeKey(source.copy(id="other")))
        assertNotEquals(key,HayTvEpgManualMappingPolicy.scopeKey(source.copy(address="https://example.test/other")))
        assertNotEquals(key,HayTvEpgManualMappingPolicy.scopeKey(source.copy(username="account")))
        assertNotEquals(key,HayTvEpgManualMappingPolicy.scopeKey(source.copy(epgUrl="https://example.test/guide")))
    }
    @Test fun onlyCurrentUnlockedLiveLogicalTargetIsEditable() {
        val sd=entry.copy(id="sd",name="TRT 1 SD",epgId=" local.ONE ")
        assertEquals("local.one",HayTvEpgManualMappingPolicy.eligibleTarget(source,entry,listOf(entry,sd),emptySet()))
        assertNull(HayTvEpgManualMappingPolicy.eligibleTarget(source,entry,listOf(entry,sd),setOf("s|sd")))
        assertNull(HayTvEpgManualMappingPolicy.eligibleTarget(source,entry,listOf(entry.copy(sourceId="else")),emptySet()))
        assertNull(HayTvEpgManualMappingPolicy.eligibleTarget(source,entry.copy(kind="radio"),listOf(entry.copy(kind="radio")),emptySet()))
        assertNull(HayTvEpgManualMappingPolicy.eligibleTarget(source.copy(type="stalker"),entry,listOf(entry),emptySet()))
    }
    @Test fun boundedSanitizedOverrideAndReset() {
        val first=requireNotNull(HayTvEpgManualMappingPolicy.update(emptyMap(),"local.one"," Provider.42 "))
        assertEquals(mapOf("local.one" to "provider.42"),first)
        assertNull(HayTvEpgManualMappingPolicy.update(first,"another","PROVIDER.42"))
        assertNull(HayTvEpgManualMappingPolicy.update(first,"local.one","https://example.test/guide?token=secret"))
        assertNull(HayTvEpgManualMappingPolicy.update(first,"local.one","line\nbreak"))
        assertEquals(emptyMap<String,String>(),HayTvEpgManualMappingPolicy.update(first,"local.one",""))
    }
    @Test fun outdatedAndLockedMappingsAreNotApplied() {
        val saved=mapOf("local.one" to "provider.42","gone" to "provider.99")
        val other=entry.copy(id="other",sourceId="another",epgId="gone")
        assertEquals(mapOf("local.one" to "provider.42"),HayTvEpgManualMappingPolicy.effective(source,listOf(entry,other),emptySet(),saved))
        assertTrue(HayTvEpgManualMappingPolicy.effective(source,listOf(entry,other),setOf("s|one"),saved).isEmpty())
        val key=HayTvEpgSourcePolicy.catalogKey(listOf(entry))
        assertNotEquals(key,HayTvEpgSourcePolicy.catalogKey(listOf(entry),mapOf("local.one" to "provider.42")))
        assertEquals(key,HayTvEpgSourcePolicy.catalogKey(listOf(entry),emptyMap()))
    }
}
