package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayalMeteredPolicyTest {
    @Test fun explicitRestrictionRequiresKnownUnmeteredConnection() {
        assertTrue(HayalMeteredPolicy.allows(true,HayalMeteredPolicy.Network.UNMETERED))
        assertFalse(HayalMeteredPolicy.allows(true,HayalMeteredPolicy.Network.METERED))
        assertFalse(HayalMeteredPolicy.allows(true,HayalMeteredPolicy.Network.UNKNOWN))
    }
    @Test fun defaultPreservesExistingAutomaticBehavior() {
        HayalMeteredPolicy.Network.values().forEach { assertTrue(HayalMeteredPolicy.allows(false,it)) }
    }
}
