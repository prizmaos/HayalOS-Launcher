package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class WidgetThemeAppearancePolicyTest {
    private val p = WidgetThemeAppearancePolicy
    @Test fun clocksPreserveLegacyAndOnlyOverrideSelectedField() {
        val legacy = mapOf("style" to 12, "color" to 4, "size" to 2)
        assertEquals(12,p.clock(legacy,emptyMap()).style)
        assertEquals(30,p.clock(legacy,mapOf("style" to 30)).style)
        assertEquals(4,p.clock(legacy,mapOf("style" to 30)).color)
        assertEquals(49,p.clock(legacy,mapOf("style" to 999)).style)
        assertEquals(0,p.clock(legacy,p.clockDefaults).style)
    }
    @Test fun independentKeysNeverOverwriteLegacyOrOtherTheme() {
        assertNotEquals(p.key("midnight","style"),p.key("skin-sky-cloud","style"))
        assertNotEquals("style",p.key("midnight","style"))
        assertNull(p.clockValue("invalid",1))
        assertNull(p.weatherValue("invalid",1))
    }
    @Test fun referenceThemeMustExplicitlyEnableOverlay() {
        assertFalse(p.weather(emptyMap(),emptyMap(),true,null,false).enabled)
        assertTrue(p.weather(emptyMap(),emptyMap(),true,null,true).enabled)
        assertTrue(p.weather(emptyMap(),mapOf("style" to 2),false,true,false).enabled)
        assertFalse(p.weather(emptyMap(),emptyMap(),true,false,true).enabled)
        assertEquals(2,p.weather(mapOf("intensity" to 2),emptyMap(),null,null,true).intensity)
        assertEquals(5,p.weather(emptyMap(),mapOf("color" to 999),true,true,false).color)
    }
}
