package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class ThemeAppearancePresetPolicyTest {
    @Test fun onlyExplicitAndLegacyNonDefaultValuesAreExtracted() {
        val all = mapOf(
            "base::top.clock.width" to 2,
            "base::top.clock.width_explicit" to true,
            "base::top.clock.radius" to 4,
            "base::top.clock.radius_explicit" to false,
            "base::top.clock.height" to 4,
            "base::top.clock.glow" to 0,
            "other::top.clock.height" to 3,
            "base::top.clock.secret" to 5,
            "base::top.clock.borderWidth" to 18,
            "base::top.clock.background" to -1,
            "base::top.clock.background_explicit" to true
        )
        val values = ThemeAppearancePresetPolicy.extract(all, "base") {
            if (it == "glow") 0 else 2
        }
        assertEquals(mapOf("top.clock.width" to 2, "top.clock.height" to 4, "top.clock.background" to -1), values)
    }

    @Test fun rejectsUnknownFieldAndCrossThemeKeysAndInvalidRanges() {
        assertFalse(ThemeAppearancePresetPolicy.validValue("other::top.clock.width", 4))
        assertFalse(ThemeAppearancePresetPolicy.validValue("top..clock.width", 4))
        assertFalse(ThemeAppearancePresetPolicy.validValue("top.clock.width", 5))
        assertFalse(ThemeAppearancePresetPolicy.validValue("top.clock.token", 1))
        assertTrue(ThemeAppearancePresetPolicy.validValue("app.com.example.player.background", -1))
    }

    @Test fun boundedNamesAndValuesRejectEmptyOrOversize() {
        assertEquals("Benim temam", ThemeAppearancePresetPolicy.validName(" Benim temam "))
        assertNull(ThemeAppearancePresetPolicy.validName(" "))
        assertNull(ThemeAppearancePresetPolicy.validName("a\nb"))
        assertNull(ThemeAppearancePresetPolicy.validName("x".repeat(41)))
        assertFalse(ThemeAppearancePresetPolicy.validValues(emptyMap()))
        val tooMany = (0..ThemeAppearancePresetPolicy.MAX_VALUES).associate { "item.$it.width" to 2 }
        assertFalse(ThemeAppearancePresetPolicy.validValues(tooMany))
    }
}
