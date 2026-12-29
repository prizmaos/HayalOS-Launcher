package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class NativeVoicePolicyTest {
    @Test fun exactCommandRequiresReviewAndOwner() {
        assertEquals("live", NativeVoicePolicy.resolve("Canlı TV aç", true, emptyMap())?.target)
        assertNull(NativeVoicePolicy.resolve("ayarları sil", true, emptyMap()))
        assertNull(NativeVoicePolicy.resolve("HayCast aç", false, emptyMap()))
        assertNull(NativeVoicePolicy.resolve("HayCast aç lütfen", true, emptyMap()))
        assertEquals("haycast", NativeVoicePolicy.resolve("HayCast aç", true, emptyMap())?.target)
    }
    @Test fun aliasIsExactAndCannotOverrideBuiltIn() {
        assertEquals("hayal salon", NativeVoicePolicy.aliasKey("Hayal Salon"))
        assertNull(NativeVoicePolicy.aliasKey("salon"))
        assertNull(NativeVoicePolicy.aliasKey("hayal"))
        val aliases=mapOf("hayal salon" to "live", "hayal zararlı" to "update")
        assertEquals("live", NativeVoicePolicy.resolve("Hayal Salon", false, aliases)?.target)
        assertNull(NativeVoicePolicy.resolve("Hayal Salon aç", true, aliases))
        assertNull(NativeVoicePolicy.resolve("Hayal zararlı", true, aliases))
    }
    @Test fun lowConfidenceAndMissingText() {
        assertFalse(NativeVoicePolicy.acceptConfidence(.34f))
        assertTrue(NativeVoicePolicy.acceptConfidence(-1f))
        assertTrue(NativeVoicePolicy.acceptConfidence(null))
        assertFalse(NativeVoicePolicy.acceptConfidence(Float.NaN))
        assertNull(NativeVoicePolicy.resolve("", true, emptyMap()))
    }
}
