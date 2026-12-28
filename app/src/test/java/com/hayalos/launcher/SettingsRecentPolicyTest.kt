package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class SettingsRecentPolicyTest {
    private fun k(i: Int) = SettingsPinPolicy.key(1, "Ayar $i")!!

    @Test fun recentRowsBoundedDeduplicatedAndNewestFirst() {
        var recent = emptyList<String>()
        (1..20).forEach { recent = SettingsRecentPolicy.record(recent, k(it), true) }
        assertEquals((20 downTo 9).map(::k), recent)
        assertEquals(listOf(k(10), k(20)) + recent.filterNot { it == k(10) || it == k(20) }, SettingsRecentPolicy.record(recent, k(10), true))
    }

    @Test fun disabledHistoryDoesNotKeepOrRecordIds() {
        assertTrue(SettingsRecentPolicy.record(listOf(k(1)), k(2), false).isEmpty())
        assertEquals(listOf(k(2), k(1)), SettingsRecentPolicy.decode("value,${k(2)},${k(2)},${k(1)}"))
        assertEquals(listOf(k(1)), SettingsRecentPolicy.record(listOf(k(1)), "invalid", true))
    }

    @Test fun resolvesOnlyUniqueCurrentRowsInVisitOrderWithoutRunningActions() {
        var calls = 0
        fun row(tab: Int, title: String) = IndexedSettingRow(tab, "Kategori", title, "", "özel değer") { calls++ }
        val a = row(1, "Ayar 1")
        val b = row(1, "Ayar 2")
        val ambiguous = row(1, "Ayar 3")
        val rows = listOf(a, b, ambiguous, ambiguous.copy())
        assertEquals(listOf(b, a), SettingsRecentPolicy.resolve(rows, listOf(k(3), k(2), k(99), k(1))).map { it.second })
        assertEquals(0, calls)
    }
}
