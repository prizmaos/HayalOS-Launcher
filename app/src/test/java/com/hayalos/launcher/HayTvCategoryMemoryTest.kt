package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvCategoryMemoryTest {
    @Test fun separateModesRestoreOnlyTheirOwnExplicitSelection() {
        val memory = HayTvCategoryMemory()
        memory.select("live", "Spor", enabled = true, inSeries = false)
        memory.select("movie", "Macera", enabled = true, inSeries = false)
        assertEquals("Spor", memory.restore("live", true, emptySet()) { it == "Spor" })
        assertEquals("Macera", memory.restore("movie", true, emptySet()) { true })
        assertNull(memory.restore("radio", true, emptySet()) { true })
        memory.select("live", "Tümü", enabled = true, inSeries = false)
        assertEquals("Tümü", memory.restore("live", true, emptySet()) { true })
    }
    @Test fun seasonsAndHiddenOrMissingCategoriesAreNotRestored() {
        val memory = HayTvCategoryMemory()
        memory.select("series", "Dram", true, false)
        memory.select("series", "Sezon 2", true, true)
        assertEquals("Dram", memory.restore("series", true, emptySet()) { true })
        assertNull(memory.restore("series", true, setOf("Dram")) { true })
        assertNull(memory.restore("series", true, emptySet()) { false })
        assertNull(memory.restore("series", false, emptySet()) { true })
    }
    @Test fun disabledAndNonOwnerSelectionsDoNotRecordAndClearErasesPriorSessionChoices() {
        val memory = HayTvCategoryMemory()
        memory.select("live", "Haber", false, false)
        assertNull(memory.restore("live", true, emptySet()) { true })
        memory.select("unsupported", "Test", true, false)
        assertNull(memory.restore("unsupported", true, emptySet()) { true })
        memory.select("radio", "Müzik", true, false)
        memory.clear()
        assertNull(memory.restore("radio", true, emptySet()) { true })
        memory.select("radio", " ".repeat(500), true, false)
        assertNull(memory.restore("radio", true, emptySet()) { true })
    }
}
