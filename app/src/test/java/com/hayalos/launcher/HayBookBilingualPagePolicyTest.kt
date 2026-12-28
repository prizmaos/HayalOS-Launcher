package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookBilingualPagePolicyTest {
    @Test fun onlyNonTurkishBoundedTextCanBeRequested() {
        assertEquals("en",HayBookBilingualPagePolicy.request("en-US","Original page")?.source)
        assertNull(HayBookBilingualPagePolicy.request("tr-TR","Türkçe"))
        assertNull(HayBookBilingualPagePolicy.request("","text"))
        assertNull(HayBookBilingualPagePolicy.request("und","text"))
        assertNull(HayBookBilingualPagePolicy.request("en"," "))
        assertNull(HayBookBilingualPagePolicy.request("en","a".repeat(12001)))
    }
    @Test fun resultRequiresRealBoundedTranslation() {
        assertNull(HayBookBilingualPagePolicy.acceptResult(""))
        assertNull(HayBookBilingualPagePolicy.acceptResult("a".repeat(48001)))
        assertEquals("Türkçe metin",HayBookBilingualPagePolicy.acceptResult("Türkçe metin"))
    }
}
