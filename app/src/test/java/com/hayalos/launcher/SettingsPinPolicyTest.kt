package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class SettingsPinPolicyTest {
    private fun row(tab: Int, title: String, value: String = "Kapalı", action: () -> Unit = {}) =
        IndexedSettingRow(tab, "Ayarlar", title, "", value, action)

    @Test fun stableKeySeparatesTabsAndDoesNotStoreTitlesOrValues() {
        val a = SettingsPinPolicy.key(1, "Özel ayar")!!
        assertEquals(a, SettingsPinPolicy.key(1, "Özel ayar"))
        assertNotEquals(a, SettingsPinPolicy.key(2, "Özel ayar"))
        assertTrue(a.matches(Regex("[0-9a-f]{64}")))
        assertNull(SettingsPinPolicy.key(0, "Özel ayar"))
        assertNull(SettingsPinPolicy.key(1, " ".repeat(3)))
    }

    @Test fun persistOrderLimitAndRemoveWithoutEviction() {
        val keys = (1..25).map { SettingsPinPolicy.key(1, "Ayar $it")!! }
        var saved = emptyList<String>()
        keys.take(24).forEach { saved = SettingsPinPolicy.toggle(saved, it) }
        assertEquals(keys.take(24), saved)
        assertEquals(saved, SettingsPinPolicy.toggle(saved, keys.last()))
        assertEquals(keys.drop(1).take(23), SettingsPinPolicy.toggle(saved, keys.first()))
        assertEquals(listOf(keys.first()), SettingsPinPolicy.decode("bad,${keys.first()},${keys.first()}"))
    }

    @Test fun resolvesOnlyUniqueExistingRowsWithoutPerformingActions() {
        var calls=0
        val a = row(1,"Tema", "Açık") { calls++ }
        val b = row(2,"Kumanda") { calls++ }
        val x = row(3,"Çakışan")
        val y = row(3,"Çakışan")
        val unknown=SettingsPinPolicy.key(5,"Silinmiş")!!
        val pins=listOf(SettingsPinPolicy.key(2,b.title)!!,unknown,SettingsPinPolicy.key(3,x.title)!!,SettingsPinPolicy.key(1,a.title)!!)
        assertEquals(listOf(b,a),SettingsPinPolicy.resolve(listOf(a,b,x,y),pins).map{it.second})
        assertEquals(0,calls)
    }
}
