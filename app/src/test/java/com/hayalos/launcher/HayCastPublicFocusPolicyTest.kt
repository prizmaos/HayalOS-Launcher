package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayCastPublicFocusPolicyTest {
    @Test fun fixedControlCodesOnlyNeverExposeDynamicTextOrContentIds(){
        assertEquals("nav_home",HayCastPublicFocusPolicy.code("top_nav","home"))
        assertEquals("nav_player",HayCastPublicFocusPolicy.code("top_nav","nav_hayplayer"))
        assertEquals("apps_card",HayCastPublicFocusPolicy.code("apps","app_card"))
        assertNull(HayCastPublicFocusPolicy.code("apps","private-film-title"))
        assertNull(HayCastPublicFocusPolicy.code("apps","app_card:com.private.package"))
        assertNull(HayCastPublicFocusPolicy.code("other","home"))
        assertNull(HayCastPublicFocusPolicy.code("top_nav","private-pin-4123"))
        assertTrue(HayCastPublicFocusPolicy.visibleOnPage("nav_player","home"))
        assertFalse(HayCastPublicFocusPolicy.visibleOnPage("settings_option","haytv"))
        assertFalse(HayCastPublicFocusPolicy.visibleOnPage("private-text","home"))
    }
}
