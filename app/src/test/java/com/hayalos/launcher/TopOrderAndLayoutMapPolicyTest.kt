package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class TopOrderAndLayoutMapPolicyTest{
    @Test fun partialOrderDoesNotInsertHiddenUnknownOrDuplicateItems(){
        val default=listOf("weather","prayer","clock")
        assertEquals(default,TopComponentOrderPolicy.reorder(default,emptyList()){it})
        assertEquals(listOf("clock","weather","prayer"),TopComponentOrderPolicy.reorder(default,listOf("clock","qr","weather")){it})
        assertEquals(listOf("prayer","weather","clock"),TopComponentOrderPolicy.move(default,"weather",1))
        assertFalse(TopComponentOrderPolicy.valid(TopComponentOrderPolicy.Group.STATUS,listOf("weather","weather")))
        assertFalse(TopComponentOrderPolicy.valid(TopComponentOrderPolicy.Group.NAV,listOf("credentials")))
        assertTrue(TopComponentOrderPolicy.valid(TopComponentOrderPolicy.Group.NAV,TopComponentOrderPolicy.navigation("skin-nova-command")))
    }
    @Test fun measurementClipsOnlyVisibleGeometryAndFlagsMeaningfulIntersection(){
        val v=HomeLayoutMapPolicy.Bounds(0f,0f,1000f,600f)
        val a=HomeLayoutMapPolicy.Bounds(-20f,0f,100f,100f)
        val b=HomeLayoutMapPolicy.Bounds(80f,20f,160f,80f)
        val hidden=HomeLayoutMapPolicy.Bounds(0f,650f,80f,700f)
        assertEquals(HomeLayoutMapPolicy.Bounds(0f,0f,100f,100f),HomeLayoutMapPolicy.visible(v,a))
        assertNull(HomeLayoutMapPolicy.visible(v,hidden))
        val result=HomeLayoutMapPolicy.overlaps(HomeLayoutMapPolicy.Snapshot(v,mapOf("hero" to a,"continue" to b,"radio" to hidden)))
        assertEquals(listOf("hero" to "continue"),result)
        assertTrue(HomeLayoutMapPolicy.overlaps(HomeLayoutMapPolicy.Snapshot(null,mapOf("hero" to a))).isEmpty())
    }
}
