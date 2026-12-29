package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class ThemeLayerReviewPolicyTest {
    @Test fun groupsOnlyValidatedFields(){
        val layers=ThemeLayerReviewPolicy.layers(mapOf("top.clock.font" to 1,"top.clock.shadow" to 2,
            "dock.home.width" to 4,"dock.home.height" to 99,"invalid" to 1))
        assertEquals(2,layers.size)
        assertEquals(2,layers.single{it.component=="top.clock"}.fields.size)
        assertEquals("Üst menü",layers.single{it.component=="top.clock"}.group)
        assertEquals("Alt menü",layers.single{it.component=="dock.home"}.group)
    }
    @Test fun resetLeavesUnselectedFieldsAndRejectsStaleValues(){
        val fields=listOf(ThemeLayerReviewPolicy.Field("top.clock.font","font",2))
        val before=mapOf("tema::top.clock.font" to 2,"tema::top.clock.font_explicit" to true,
            "tema::top.clock.height" to 1,"tema::top.clock.other.font" to 4)
        val after=ThemeLayerReviewPolicy.clearFields("tema","top.clock",before,fields)
        assertEquals(mapOf("tema::top.clock.height" to 1,"tema::top.clock.other.font" to 4),after)
        assertNull(ThemeLayerReviewPolicy.clearFields("tema","top.clock",before,fields.map{it.copy(value=3)}))
        assertNull(ThemeLayerReviewPolicy.clearFields("tema","dock.home",before,fields))
    }
}
