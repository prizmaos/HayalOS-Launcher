package com.hayalos.launcher

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test

class HayTvSourceCenterInstrumentationTest {
    @get:Rule val screen = createComposeRule()

    @Test fun navigatesBetweenLibraryHealthAndImportTypesWithoutNetwork() {
        screen.setContent {
            MaterialTheme {
                HayTvSourceCenter(
                    onClose = {}, onImport = { _, _, _, _, _, _, _ -> },
                    onPortalTest = {}, onPickFile = {}, selectedFileUri = "",
                    savedSources = emptyList(), activeSourceId = "",
                    loading = false, error = "", onSelectSource = {},
                    onEditSource = {}, onDeleteSource = {}, onRefreshSource = {},
                    onOpenBackup = {}, deletedSourceName = "", onUndoDelete = {}
                )
            }
        }
        screen.onNodeWithText("HAYPLAYER • KAYNAK MERKEZİ").assertExists()
        screen.onNodeWithText("Kaynak ekle", substring = false).performScrollTo().performClick()
        screen.onNodeWithText("01  •  Kaynak türü").assertExists()
        screen.onNodeWithText("Xtream", substring = false).performClick()
        screen.onNodeWithText("Xtream hesabını bağla").assertExists()
        screen.onNodeWithText("Sağlık", substring = false).performScrollTo().performClick()
        screen.onNodeWithText("Kaynak sağlık merkezi").assertExists()
    }

    @Test fun sourceReportShowsLocalHistorySection() {
        val fixture = IptvSource("health-fixture", "Yerel test kaynağı", "file", "content://fixture/list")
        screen.setContent {
            MaterialTheme {
                HayTvSourceCenter(
                    onClose = {}, onImport = { _, _, _, _, _, _, _ -> },
                    onPortalTest = {}, onPickFile = {}, selectedFileUri = "",
                    savedSources = listOf(fixture), activeSourceId = "",
                    loading = false, error = "", onSelectSource = {},
                    onEditSource = {}, onDeleteSource = {}, onRefreshSource = {},
                    onOpenBackup = {}, deletedSourceName = "", onUndoDelete = {},
                    initialSection = "Sağlık"
                )
            }
        }
        screen.onNodeWithTag("hayplayer-source-library").performScrollToNode(hasText("Rapor", substring = false))
        screen.onNodeWithText("Rapor", substring = false).performScrollTo().performClick()
        screen.onNodeWithText("Bağlantı geçmişi", substring = false).assertExists()
        screen.onNodeWithText("Bağlantı kontrolü", substring = false).assertExists()
    }
}
