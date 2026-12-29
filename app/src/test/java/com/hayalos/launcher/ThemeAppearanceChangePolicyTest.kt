package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class ThemeAppearanceChangePolicyTest{
    @Test fun reviewKeepsExplicitMarkersAndAbsence(){
        val raw=mapOf("base::top.clock.width" to 2,"base::top.clock.width_explicit" to false,
            "base::top.clock.height" to 3,"base::top.clock.height_explicit" to true,
            "other::top.clock.radius" to 4)
        val review=ThemeAppearanceChangePolicy.review("base",raw,mapOf("top.clock.width" to 2,"top.clock.height" to 3,"top.clock.radius" to 4))!!
        assertEquals(3,review.fields.size)
        assertEquals(2,review.changes.size)
        assertEquals(listOf("top.clock"),review.components)
        assertEquals(ThemeAppearanceChangePolicy.FieldState(2,false),review.fields.single{it.key=="top.clock.width"}.before)
        assertEquals(ThemeAppearanceChangePolicy.FieldState(null,null),review.fields.single{it.key=="top.clock.radius"}.before)
        assertFalse(review.fields.single{it.key=="top.clock.height"}.changed)
    }

    @Test fun selectingOneComponentDoesNotWriteOtherComponentsOrThemes(){
        val raw=mapOf("base::dock.icon.width" to 1,"other::dock.icon.width" to 3)
        val review=ThemeAppearanceChangePolicy.review("base",raw,mapOf("dock.icon.width" to 2,"top.clock.font" to 4))!!
        val chosen=ThemeAppearanceChangePolicy.selected(review,raw,setOf("dock.icon"))!!
        assertEquals(listOf("dock.icon.width"),chosen.fields.map{it.key})
        assertEquals("base",chosen.themeId)
        assertNull(ThemeAppearanceChangePolicy.selected(review,raw,emptySet()))
        assertNull(ThemeAppearanceChangePolicy.selected(review,raw,setOf("imaginary")))
        assertNull(ThemeAppearanceChangePolicy.selected(review,raw+("base::dock.icon.width_explicit" to true),setOf("dock.icon")))
        assertNull(ThemeAppearanceChangePolicy.selected(review,raw+("base::top.clock.font" to 1),setOf("dock.icon")))
    }

    @Test fun undoRejectsInterveningChangesButPreservesUnrelatedData(){
        val raw=mapOf("base::dock.icon.width" to 1,"base::dock.icon.width_explicit" to false)
        val review=ThemeAppearanceChangePolicy.review("base",raw,mapOf("dock.icon.width" to 4))!!
        val undo=ThemeAppearanceChangePolicy.selected(review,raw,setOf("dock.icon"))!!
        val applied=mapOf("base::dock.icon.width" to 4,"base::dock.icon.width_explicit" to true)
        assertTrue(ThemeAppearanceChangePolicy.canUndo(undo,applied+("base::top.clock.height" to 3)))
        assertTrue(ThemeAppearanceChangePolicy.canUndo(undo,applied+("other::dock.icon.width" to 0)))
        assertFalse(ThemeAppearanceChangePolicy.canUndo(undo,applied+("base::dock.icon.width" to 2)))
        assertFalse(ThemeAppearanceChangePolicy.canUndo(undo,applied+("base::dock.icon.width_explicit" to false)))
        assertEquals(ThemeAppearanceChangePolicy.FieldState(1,false),undo.fields.single().before)
    }

    @Test fun invalidOrUnsupportedRequestsFailWithoutMutation(){
        assertNull(ThemeAppearanceChangePolicy.review("other::base",emptyMap<String,Int>(),mapOf("top.clock.width" to 2)))
        assertNull(ThemeAppearanceChangePolicy.review("base",emptyMap<String,Int>(),mapOf("top.clock.width" to 99)))
        assertNull(ThemeAppearanceChangePolicy.review("base",emptyMap<String,Int>(),mapOf("top.clock.secret" to 2)))
        assertNull(ThemeAppearanceChangePolicy.review("base",mapOf("base::top.clock.width" to "wrong"),mapOf("top.clock.width" to 2)))
        assertNull(ThemeAppearanceChangePolicy.review("base",mapOf("base::top.clock.width_explicit" to 1),mapOf("top.clock.width" to 2)))
        assertNull(ThemeAppearanceChangePolicy.review("base",mapOf("base::top.clock.width" to 99),mapOf("top.clock.width" to 2)))
    }

    @Test fun duplicateUnchangedOrInvalidUndoRecordsAreNotAccepted(){
        val field=ThemeAppearanceChangePolicy.Field("top.clock.width",ThemeAppearanceChangePolicy.FieldState(null,null),2)
        assertTrue(ThemeAppearanceChangePolicy.validUndo(ThemeAppearanceChangePolicy.Undo("base",listOf(field))))
        assertFalse(ThemeAppearanceChangePolicy.validUndo(ThemeAppearanceChangePolicy.Undo("base",listOf(field,field))))
        assertFalse(ThemeAppearanceChangePolicy.validUndo(ThemeAppearanceChangePolicy.Undo("base",listOf(field.copy(before=field.after)))))
        assertFalse(ThemeAppearanceChangePolicy.validUndo(ThemeAppearanceChangePolicy.Undo("base",listOf(field.copy(target=5)))))
        assertFalse(ThemeAppearanceChangePolicy.validUndo(ThemeAppearanceChangePolicy.Undo("base",emptyList())))
        assertEquals("#FFFFFFFF",ThemeAppearanceChangePolicy.valueLabel("top.clock.background",-1))
    }
}
