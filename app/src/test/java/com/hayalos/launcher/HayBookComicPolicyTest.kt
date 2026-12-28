package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookComicPolicyTest{
    @Test fun visualSpreadPreservesLogicalLocator(){
        assertEquals(listOf(2,3),HayBookComicPolicy.visualPages(2,true,false))
        assertEquals(listOf(3,2),HayBookComicPolicy.visualPages(2,true,true))
        assertEquals(listOf(2),HayBookComicPolicy.visualPages(2,false,true))
        assertEquals(1,HayBookComicPolicy.physicalDelta(-1,true))
        assertEquals(-1,HayBookComicPolicy.physicalDelta(-1,false))
    }
    @Test fun cropStaysInsideBitmapAndLetsInspectCorners(){
        val top=HayBookComicPolicy.View(zoom=200,x=0,y=0)
        val bottom=HayBookComicPolicy.View(zoom=200,x=2,y=2)
        assertEquals(HayBookComicPolicy.Geometry(0,0,500,1000),HayBookComicPolicy.geometry(1000,2000,top))
        assertEquals(HayBookComicPolicy.Geometry(500,1000,500,1000),HayBookComicPolicy.geometry(1000,2000,bottom))
        assertNull(HayBookComicPolicy.geometry(0,100,top))
        assertNull(HayBookComicPolicy.geometry(100,100,HayBookComicPolicy.View(zoom=250)))
    }
    @Test fun defaultAndMalformedOrGuestSettings(){
        assertEquals(HayBookComicPolicy.View(),HayBookComicPolicy.decode("true,250,0,0"))
        val v=HayBookComicPolicy.View(rtl=true,zoom=150,x=1,y=2)
        assertEquals(v,HayBookComicPolicy.decode(HayBookComicPolicy.encode(v)))
        assertNull(HayBookComicPolicy.key("GUEST","a"))
        assertNotEquals(HayBookComicPolicy.key("MAIN","a"),HayBookComicPolicy.key("CHILD","a"))
    }
}
