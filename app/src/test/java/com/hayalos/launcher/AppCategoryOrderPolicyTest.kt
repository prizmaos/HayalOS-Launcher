package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class AppCategoryOrderPolicyTest {
    private val a="Grup:A"
    private val b="Klasör:B"
    private val c="Grup:C"
    private val theme="glass"
    @Test fun restoresOnlyCurrentCategoriesAndAppendsNewOnes(){
        val stored=AppCategoryOrderPolicy.encode(theme,listOf(b,a))!!
        assertEquals(listOf(b,a,c),AppCategoryOrderPolicy.restore(theme,listOf(a,b,c),stored))
        assertEquals(listOf(a,c),AppCategoryOrderPolicy.restore(theme,listOf(a,c),stored))
        assertEquals(listOf(a,b),AppCategoryOrderPolicy.restore("other",listOf(a,b),stored))
    }
    @Test fun rejectsInvalidOrOversizedOrder(){
        assertNull(AppCategoryOrderPolicy.encode(theme,listOf(a,a)))
        assertNull(AppCategoryOrderPolicy.encode(theme,listOf("Tümü")))
        assertNull(AppCategoryOrderPolicy.encode(theme,(0..128).map{"Grup:$it"}))
        assertEquals(listOf(a,b),AppCategoryOrderPolicy.restore(theme,listOf(a,b),"invalid"))
        val duplicated=AppCategoryOrderPolicy.encode(theme,listOf(b))!!
        assertEquals(listOf(a,b),AppCategoryOrderPolicy.restore(theme,listOf(a,b),duplicated+","+duplicated))
    }
    @Test fun movesWithinBoundsWithoutDroppingCategories(){
        assertEquals(listOf(a,c,b),AppCategoryOrderPolicy.move(listOf(a,b,c),b,1))
        assertEquals(listOf(a,b,c),AppCategoryOrderPolicy.move(listOf(a,b,c),a,-1))
        assertEquals(listOf(a,b,c),AppCategoryOrderPolicy.move(listOf(a,b,c),b,2))
    }
}
