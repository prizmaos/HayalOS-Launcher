package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class ThemeCustomColorPolicyTest {
    @Test fun opaqueAndAlphaColorsRemainExact() {
        assertEquals(0xFF0A1B2C.toInt(), ThemeCustomColorPolicy.parse("#0a1b2c"))
        assertEquals(0x20123456, ThemeCustomColorPolicy.parse("#20123456"))
        assertEquals("#00000000", ThemeCustomColorPolicy.format(0))
        assertEquals(0, ThemeCustomColorPolicy.parse(ThemeCustomColorPolicy.format(0)))
        assertEquals(-1, ThemeCustomColorPolicy.parse(ThemeCustomColorPolicy.format(-1)))
    }
    @Test fun invalidColorsAndUnsupportedMaterialValuesAreRejected() {
        listOf("", "#ABC", "#1234567", "0x123456", "#XYZXYZ", "#000000000").forEach {
            assertNull(ThemeCustomColorPolicy.parse(it))
        }
        assertTrue(ThemeAppearancePresetPolicy.validValue("top.clock.backgroundPack", 8))
        assertFalse(ThemeAppearancePresetPolicy.validValue("top.clock.backgroundPack", 9))
    }
}
