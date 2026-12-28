package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchRankingTest {
    private fun row(title: String, category: String = "Görünüm", desc: String = "", value: String = "") =
        IndexedSettingRow(1, category, title, desc, value) {}

    @Test fun multipleTermsAcrossCategoryAndTitle() {
        val night = row("Gece ses sınırı", "HayPlayer", "Ses sınırını etkinleştir")
        val another = row("Gece görünümü", "Temalar", "Karanlık tema")
        assertEquals(listOf(night), SettingsCenterStore.filterRows(
            listOf(another, night), "HAYPLAYER gece   SINIRI", SettingsViewMode.ADVANCED))
    }

    @Test fun exactTitleRanksBeforeDescriptionAndCatalogOrder() {
        val description = row("Görüntü seçenekleri", desc="Altyazı boyutu")
        val prefix = row("Altyazı boyutu • Özel")
        val exact = row("Altyazı boyutu")
        assertEquals(listOf(exact, prefix, description), SettingsCenterStore.filterRows(
            listOf(description, prefix, exact), "altyazi boyutu", SettingsViewMode.ADVANCED))
    }

    @Test fun differentWordOrderAndDecomposedTurkishMatch() {
        val target = row("Üst menü saati • Görünüm")
        val wrong = row("Alt menü • Görünüm")
        assertEquals(listOf(target), SettingsCenterStore.filterRows(
            listOf(wrong, target), "go\u0308ru\u0308nu\u0308m UST SAATI", SettingsViewMode.ADVANCED))
    }

    @Test fun unknownTermRejectsAndEmptyQueryKeepsBasicScope() {
        val regular = row("Tema galerisi")
        val advanced = row("Geliştirici seçenekleri", "Sistem")
        val rows = listOf(regular, advanced)
        assertTrue(SettingsCenterStore.filterRows(rows, "tema olmayan", SettingsViewMode.ADVANCED).isEmpty())
        assertEquals(listOf(regular), SettingsCenterStore.filterRows(rows, " ", SettingsViewMode.BASIC))
        assertEquals(listOf(advanced), SettingsCenterStore.filterRows(rows, "sistem gelistirici", SettingsViewMode.BASIC))
    }

    @Test fun equallyRankedRowsRetainOrderAndSearchNeverActivatesThem() {
        var invoked = 0
        val first = IndexedSettingRow(1,"Görünüm","Renk A","","") { invoked++ }
        val second = IndexedSettingRow(2,"Görünüm","Renk B","","") { invoked++ }
        val hits = SettingsCenterStore.filterRows(listOf(second, first), "renk", SettingsViewMode.ADVANCED)
        assertEquals(listOf(second, first), hits)
        assertEquals(0, invoked)
    }
}
