package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class AppAutoGroupPolicyTest {
    @Test fun proposalsOnlyIncludeEligibleUngroupedApps() {
        val apps = listOf(
            AppAutoGroupPolicy.Candidate("com.example.video", "Akıllı Medya", false, false),
            AppAutoGroupPolicy.Candidate("com.example.system", "Akıllı Araçlar", true, false),
            AppAutoGroupPolicy.Candidate("com.example.hidden", "Akıllı Medya", false, true),
            AppAutoGroupPolicy.Candidate("com.example.existing", "Akıllı Oyun", false, false),
            AppAutoGroupPolicy.Candidate("com.example.folder", "Akıllı Müzik", false, false),
            AppAutoGroupPolicy.Candidate("com.example.unknown", null, false, false))
        assertEquals(mapOf("com.example.video" to "Akıllı Medya"),
            AppAutoGroupPolicy.proposals(apps, mapOf("com.example.existing" to "Benim"), mapOf("com.example.folder" to "Klasör")))
    }
    @Test fun staleOrInvalidAssignmentIsRejectedAsWhole() {
        val proposals = mapOf("com.example.first" to "Akıllı Medya", "com.example.second" to "Akıllı Oyun")
        assertTrue(AppAutoGroupPolicy.canApply(proposals, emptyMap(), emptyMap(), emptySet()))
        assertFalse(AppAutoGroupPolicy.canApply(proposals, mapOf("com.example.second" to "Kişisel"), emptyMap(), emptySet()))
        assertFalse(AppAutoGroupPolicy.canApply(proposals, emptyMap(), mapOf("com.example.first" to "Klasör"), emptySet()))
        assertFalse(AppAutoGroupPolicy.canApply(proposals, emptyMap(), emptyMap(), setOf("com.example.first")))
        assertFalse(AppAutoGroupPolicy.canApply(mapOf("invalid" to "Akıllı Medya"), emptyMap(), emptyMap(), emptySet()))
        assertFalse(AppAutoGroupPolicy.canApply(mapOf("com.example.first" to "Bilinmeyen"), emptyMap(), emptyMap(), emptySet()))
    }
}
