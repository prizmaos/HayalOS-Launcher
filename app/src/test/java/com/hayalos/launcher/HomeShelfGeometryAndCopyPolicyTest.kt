package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HomeShelfGeometryAndCopyPolicyTest{
    @Test fun safeWidthStopsAndRealNarrowFallback(){
        val value=HomeShelfGeometryPolicy.Placement(70,HomeShelfGeometryPolicy.Anchor.END)
        assertEquals(value,HomeShelfGeometryPolicy.decode(HomeShelfGeometryPolicy.encode(value)!!))
        assertNull(HomeShelfGeometryPolicy.decode("69|END"))
        assertNull(HomeShelfGeometryPolicy.decode("70|UNKNOWN"))
        assertEquals(1f,HomeShelfGeometryPolicy.renderFraction(value,400f),.001f)
        assertEquals(.7f,HomeShelfGeometryPolicy.renderFraction(value,1000f),.001f)
        assertEquals(.84f,HomeShelfGeometryPolicy.renderFraction(value,500f),.001f)
        assertEquals("movies",HomeShelfGeometryPolicy.canonical("movie"))
        assertNull(HomeShelfGeometryPolicy.canonical("dock"))
    }
    private fun snapshot(id:String,visible:Boolean,width:Int,order:List<String>)=HayCastLayoutProposalPolicy.Snapshot(
        id,mapOf("movies" to visible,"poster" to visible),mapOf("movies" to width,"poster" to width,"dock" to width),order)
    @Test fun incompatibleTopologyDoesNotCopyPosterOrDock(){
        val a=snapshot("skin-nova-command",false,80,listOf("series","movies"))
        val b=snapshot("skin-eclipse-orbit",true,100,listOf("movies","series"))
        val fields=HomeComponentGeometryCopyPolicy.fields(a,b).map{it.key}.toSet()
        assertEquals(setOf("visible:movies","size:movies","order"),fields)
        val patch=HomeComponentGeometryCopyPolicy.patch(a,b,setOf("size:movies"))!!
        assertEquals(b.themeId,patch.themeId)
        assertEquals(mapOf("movies" to 80),patch.size)
        assertTrue(patch.visible.isEmpty())
        assertNull(patch.order)
        assertNull(HomeComponentGeometryCopyPolicy.patch(a,b,setOf("size:dock")))
    }
    @Test fun compatibleTopologyCopiesOnlyExplicitlySelectedGeometry(){
        val a=snapshot("skin-nature",false,90,listOf("series","movies"))
        val b=snapshot("midnight",true,100,listOf("movies","series"))
        val selected=setOf("visible:poster","size:dock","order")
        val patch=HomeComponentGeometryCopyPolicy.patch(a,b,selected)!!
        assertEquals(mapOf("poster" to false),patch.visible)
        assertEquals(mapOf("dock" to 90),patch.size)
        assertEquals(a.order,patch.order)
        assertNull(HomeComponentGeometryCopyPolicy.patch(a,a,selected))
    }
}
