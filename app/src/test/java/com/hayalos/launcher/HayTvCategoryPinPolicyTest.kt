package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvCategoryPinPolicyTest {
    @Test fun reservedControlsStayFirstAndUnpinnedOrderIsStable() {
        val keys = listOf("Tümü", "Favori TV", "Favori Radyo", "Ulusal", "Haber", "Spor", "Müzik")
        var pins = HayTvCategoryPinPolicy.toggle("", "live", "Müzik")
        pins = HayTvCategoryPinPolicy.toggle(pins, "live", "Haber")
        assertEquals(listOf("Tümü", "Favori TV", "Favori Radyo", "Müzik", "Haber", "Ulusal", "Spor"),
            HayTvCategoryPinPolicy.order(keys, pins, "live"))
        assertEquals(keys, HayTvCategoryPinPolicy.order(keys, pins, "radio"))
        assertEquals(keys, HayTvCategoryPinPolicy.order(keys, pins, "live", true))
    }
    @Test fun absentHiddenAndReservedCategoriesCannotBeInjected() {
        val keys = listOf("Tümü", "Spor", "Müzik")
        var pins = HayTvCategoryPinPolicy.toggle("", "live", "Haber")
        pins = HayTvCategoryPinPolicy.toggle(pins, "live", "Müzik")
        assertEquals(pins, HayTvCategoryPinPolicy.toggle(pins, "live", "Tümü"))
        val visible = keys.filterNot { it == "Müzik" }
        assertEquals(visible, HayTvCategoryPinPolicy.order(visible, pins, "live"))
        assertFalse(pins.contains("Haber"))
        assertFalse(pins.contains("Müzik"))
    }
    @Test fun pinsAreBoundedAndRemovableEvenWithCorruptPreferences() {
        var pins = HayTvCategoryPinPolicy.toggle("invalid,live:abc", "live", "one")
        assertTrue(HayTvCategoryPinPolicy.isPinned(pins, "live", "one"))
        for (i in 1..30) pins = HayTvCategoryPinPolicy.toggle(pins, "live", "cat$i")
        assertEquals(8, pins.split(",").size)
        assertFalse(HayTvCategoryPinPolicy.isPinned(pins, "live", "one"))
        assertTrue(HayTvCategoryPinPolicy.isPinned(pins, "live", "cat30"))
        pins = HayTvCategoryPinPolicy.toggle(pins, "live", "cat30")
        assertFalse(HayTvCategoryPinPolicy.isPinned(pins, "live", "cat30"))
        assertEquals(7, pins.split(",").size)
    }
}
