package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookShelfLayoutPrefsTest{
    @Test fun approvedDefaultAndBoundedOptionalGeometry(){
        assertEquals(5,HayBookShelfLayoutPrefs().columns(5,true))
        assertEquals(6,HayBookShelfLayoutPrefs(width=85).columns(5,true))
        assertEquals(4,HayBookShelfLayoutPrefs(width=115).columns(5,true))
        assertEquals(2,HayBookShelfLayoutPrefs(width=85).columns(2,false))
        assertEquals(7,HayBookShelfLayoutPrefs(width=85).columns(7,true))
        assertFalse(HayBookShelfLayoutPrefs(width=300).valid())
        val moved=HayBookShelfLayoutPrefs().move("children",-1)
        assertEquals(listOf("favorites","children","suggested","heritage"),moved.order)
        assertTrue(moved.valid())
        assertFalse(moved.copy(order=listOf("children","children","heritage","favorites")).valid())
        assertEquals(1.15f,HayBookShelfLayoutPrefs(height=115).heightFactor(),.001f)
    }
}
