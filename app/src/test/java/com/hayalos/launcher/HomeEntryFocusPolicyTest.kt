package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HomeEntryFocusPolicyTest {
    @Test fun explicitTargetOnlyKnownHomeSections(){
        assertEquals(listOf("top_nav","nova_navigation","scenic_navigation","premium_shortcuts"),HomeEntryFocusPolicy.sections(HomeEntryFocusPolicy.Mode.TOP,null))
        assertEquals(listOf("dock"),HomeEntryFocusPolicy.sections(HomeEntryFocusPolicy.Mode.DOCK,null))
        assertTrue(HomeEntryFocusPolicy.sections(HomeEntryFocusPolicy.Mode.DEFAULT,null).isEmpty())
    }
    @Test fun rememberedSectionCannotTargetDialogOrOtherPage(){
        assertTrue(HomeEntryFocusPolicy.sections(HomeEntryFocusPolicy.Mode.LAST,"settings_7").isEmpty())
        assertTrue(HomeEntryFocusPolicy.sections(HomeEntryFocusPolicy.Mode.LAST,"home_notifications_dialog").isEmpty())
        assertEquals(listOf("shelf_tv_Tümü"),HomeEntryFocusPolicy.sections(HomeEntryFocusPolicy.Mode.LAST,"shelf_tv_Tümü"))
    }
}
