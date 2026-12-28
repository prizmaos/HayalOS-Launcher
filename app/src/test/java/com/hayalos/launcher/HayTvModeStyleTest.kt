package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvModeStyleTest {
    @Test fun fourTypesHaveIndependentKeysIncludingLegacyThemes() {
        val p = HayTvApprovedPlayerPolicy
        val keys = listOf("midnight","skin-nova-command","skin-sky-cloud").flatMap { theme ->
            listOf("live","movie","series","radio").map { p.modePreferenceKey(theme,it) }
        }
        assertEquals(12, keys.filterNotNull().distinct().size)
        assertNull(p.modePreferenceKey("midnight","unrecognized"))
        assertNull(p.modePreferenceKey("../a","live"))
    }
    @Test fun overridesDoNotChangeInheritedSharedStyle() {
        val p = HayTvApprovedPlayerPolicy
        assertEquals("prism",p.effectiveStyle("midnight","cinema","prism"))
        assertEquals("cinema",p.effectiveStyle("midnight","cinema",null))
        assertEquals("cinema",p.effectiveStyle("midnight","cinema","corrupt"))
        assertEquals("theme_auto",p.effectiveStyle("skin-nova-command","classic","theme_auto"))
        assertEquals("classic",p.effectiveStyle("midnight","classic","theme_auto"))
        assertEquals("html_right",p.effectiveStyle("skin-sky-cloud",null,null))
    }
}
