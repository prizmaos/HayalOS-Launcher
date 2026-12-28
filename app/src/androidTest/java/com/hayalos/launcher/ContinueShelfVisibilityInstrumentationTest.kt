package com.hayalos.launcher

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ContinueShelfVisibilityInstrumentationTest {
    @get:Rule val screen = createComposeRule()

    @Test fun longPressMenuHasRealHideAndAppearanceActions() {
        val item = MosaicMediaEntry("fixture", "Fixture film", "", "", "test", "movie", 0L)
        var hidden = false
        var appearance = false
        screen.setContent {
            MaterialTheme {
                ContinueShelfItemDialog(item, true, { hidden = true }, { appearance = true }, {})
            }
        }
        screen.onNodeWithText("Fixture film").assertExists()
        screen.onNodeWithText("Devam et rafından gizle").performClick()
        screen.runOnIdle { assertTrue(hidden) }
        screen.onNodeWithText("Raf görünümü").performClick()
        screen.runOnIdle { assertTrue(appearance) }
    }

    @Test fun profileVisibilityPreferencesPersistButGuestDoesNotPersist() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = ContinueShelfVisibilityStore(context)
        val oldMain = store.read(HayalProfile.MAIN)
        val oldChild = store.read(HayalProfile.CHILD)
        val id = ContinueShelfVisibility.identity("fixture", "test", "", "")
        try {
            store.write(HayalProfile.MAIN, setOf(id))
            store.write(HayalProfile.CHILD, emptySet())
            store.write(HayalProfile.GUEST, setOf(id))
            val reopened = ContinueShelfVisibilityStore(context)
            assertEquals(setOf(id), reopened.read(HayalProfile.MAIN))
            assertTrue(reopened.read(HayalProfile.CHILD).isEmpty())
            assertTrue(reopened.read(HayalProfile.GUEST).isEmpty())
            store.write(HayalProfile.MAIN, emptySet())
            assertTrue(reopened.read(HayalProfile.MAIN).isEmpty())
        } finally {
            store.write(HayalProfile.MAIN, oldMain)
            store.write(HayalProfile.CHILD, oldChild)
        }
    }
}
