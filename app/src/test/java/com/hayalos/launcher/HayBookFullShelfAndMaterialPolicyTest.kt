package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookFullShelfAndMaterialPolicyTest{
    @Test fun customOrderIncludesAllNineAndPreservesLegacyFour(){
        val prior=HayBookShelfLayoutPrefs()
        assertNull(prior.fullOrder)
        assertTrue(prior.valid())
        val custom=prior.copy(fullOrder=HayBookShelfLayoutPrefs.DEFAULT_FULL_ORDER)
        assertTrue(custom.valid())
        assertEquals(HayBookShelfLayoutPrefs.SECTION_LABELS.keys,custom.fullOrder!!.toSet())
        val moved=custom.moveFull("catalog",-1)
        assertEquals(custom.fullOrder!!.indexOf("catalog")-1,moved.fullOrder!!.indexOf("catalog"))
        assertEquals(prior.order,moved.order)
        assertFalse(custom.copy(fullOrder=listOf("catalog","catalog")).valid())
        assertEquals(custom,custom.moveFull("recent",-1))
    }
    @Test fun onlyWoodAndThemeLegacyUseDepthAndMotionCanBeReduced(){
        assertTrue(HayBookShelfMaterialPolicy.material(HayBookShelfStyle.WOOD,false).depth)
        assertFalse(HayBookShelfMaterialPolicy.material(HayBookShelfStyle.GLASS,false).depth)
        assertTrue(HayBookShelfMaterialPolicy.material(HayBookShelfStyle.GLASS,false).reflection)
        assertFalse(HayBookShelfMaterialPolicy.material(HayBookShelfStyle.MINIMAL,false).border)
        assertEquals(0,HayBookShelfMaterialPolicy.material(HayBookShelfStyle.MINIMAL,false).shadow)
        val wood=HayBookShelfStyle.WOOD
        assertEquals(-12f,HayBookShelfMaterialPolicy.angle(wood,false,false,true,false,1).first,.001f)
        assertEquals(0f to 0f,HayBookShelfMaterialPolicy.angle(wood,false,true,true,false,1))
        assertEquals(0f to 0f,HayBookShelfMaterialPolicy.angle(wood,false,false,false,false,1))
        assertEquals(0f to 0f,HayBookShelfMaterialPolicy.angle(wood,false,false,true,true,1))
    }
}
