package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test

class DockSnapGridPolicyTest{
    @Test fun moveToEmptyOrSwapNeverHidesApps(){
        val g=DockSnapGridPolicy.Grid(true,3)
        val apps=listOf("a.one","b.two","c.three")
        val first=DockSnapGridPolicy.layout(g,2,apps)!!
        assertEquals(listOf("a.one","b.two","c.three",null,null,null),first.cells)
        val empty=DockSnapGridPolicy.move(g,2,apps,"a.one",5)!!
        val moved=DockSnapGridPolicy.layout(empty,2,apps)!!
        assertEquals("a.one",moved.cells[5])
        val swapped=DockSnapGridPolicy.move(empty,2,apps,"a.one",1)!!
        assertEquals("a.one",DockSnapGridPolicy.layout(swapped,2,apps)!!.cells[1])
        assertEquals("b.two",DockSnapGridPolicy.layout(swapped,2,apps)!!.cells[5])
    }
    @Test fun rowChangeAndIncompatibleAppsUseFreeSpace(){
        val g=DockSnapGridPolicy.Grid(true,3,mapOf("a.one" to 7,"b.two" to 3))
        val changed=DockSnapGridPolicy.layout(g,1,listOf("a.one","b.two","c.new"))!!
        assertEquals(3,changed.cells.filterNotNull().distinct().size)
        assertEquals("b.two",changed.cells[1])
        assertTrue(DockSnapGridPolicy.layout(g,2,listOf("b.two"))!!.cells.contains("b.two"))
        assertNull(DockSnapGridPolicy.layout(g.copy(placements=mapOf("a.one" to 4,"b.two" to 4)),2,listOf("a.one","b.two")))
    }
    @Test fun maxDockAppsRemainReachable(){
        val apps=(1..32).map{"app.$it"}
        val layout=DockSnapGridPolicy.layout(DockSnapGridPolicy.Grid(true,3),1,apps)!!
        assertEquals(32,layout.columns)
        assertEquals(apps,layout.cells)
    }
}
