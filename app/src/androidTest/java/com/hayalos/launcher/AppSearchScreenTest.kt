package com.hayalos.launcher

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class AppSearchScreenTest {
    @get:Rule val screen = createComposeRule()

    @Test fun renamedAppIsFoundByOriginalNameAndLauncherNameWithoutOpeningIt() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = context.getSharedPreferences("app_original_label_test", Context.MODE_PRIVATE)
        val original = TvApp("Şarkı Çalar", "test.music", ImageBitmap(2,2), Kind.MUSIC)
        val renamed = original.copy(label="Aile Radyosu")
        assertEquals("Şarkı Çalar", renamed.originalLabel)
        val unrelated = TvApp("Haber", "test.news", ImageBitmap(2,2), Kind.TOOLS)
        val visible = listOf(renamed, unrelated)
        val launched = mutableListOf<String>()
        val ui = UiCtx(Cfg(prefs), Store(prefs, context, db = null, migrateLegacy = false), Live(), visible,
            { launched += it.pkg }, {}, {}, {}, {}, {}, {})
        screen.setContent { SearchPage(ui, visible) {} }
        val query=screen.onNodeWithTag("launcher-app-search")
        query.performTouchInput { click() }
        query.performTextInput("sarki")
        screen.onNodeWithTag("search-app-test.music").assertIsDisplayed()
        screen.onNodeWithTag("search-app-test.news").assertDoesNotExist()
        screen.runOnIdle { assertTrue(launched.isEmpty()) }
        query.performTextReplacement("aile radyo")
        screen.onNodeWithTag("search-app-test.music").assertIsDisplayed()
        screen.onNodeWithTag("search-app-test.music").performClick()
        screen.runOnIdle { assertEquals(listOf("test.music"),launched) }
    }
}
