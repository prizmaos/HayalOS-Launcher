package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayCastBookStatusPolicyTest{
    @Test fun onlyActiveMainPdfHasRealOneBasedPage(){
        assertEquals(HayCastBookStatusPolicy.Page(1,40),HayCastBookStatusPolicy.visible(true,true,"pdf",0,40))
        assertEquals(HayCastBookStatusPolicy.Page(40,40),HayCastBookStatusPolicy.visible(true,true,"pdf",39,40))
        assertNull(HayCastBookStatusPolicy.visible(false,true,"pdf",0,40))
        assertNull(HayCastBookStatusPolicy.visible(true,false,"pdf",0,40))
        assertNull(HayCastBookStatusPolicy.visible(true,true,"epub",0,40))
        assertNull(HayCastBookStatusPolicy.visible(true,true,"pdf",40,40))
        assertNull(HayCastBookStatusPolicy.visible(true,true,"pdf",-1,40))
    }
}
