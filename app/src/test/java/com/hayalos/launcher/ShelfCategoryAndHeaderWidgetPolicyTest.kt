package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class ShelfCategoryAndHeaderWidgetPolicyTest{
    @Test fun originalsPreserveMarkerAndReducedMotionFallsBack(){
        val default=ShelfCategoryStylePolicy.Style()
        val normal=ShelfCategoryStylePolicy.render(default,true,200,true)
        assertTrue(normal.measuredMarker&&normal.animated)
        assertEquals(200,normal.duration)
        val reduced=ShelfCategoryStylePolicy.render(default,true,200,false)
        assertFalse(reduced.measuredMarker)
        assertTrue(reduced.fallbackChip)
        val explicit=default.copy(position=ShelfCategoryStylePolicy.Position.BELOW,marker=ShelfCategoryStylePolicy.Marker.TRAVEL,
            edge=ShelfCategoryStylePolicy.Edge.TOP,duration=320,delay=60,thickness=4)
        val static=ShelfCategoryStylePolicy.render(explicit,false,120,false)
        assertTrue(static.measuredMarker&&!static.animated&&static.top)
        assertEquals(4,static.thickness)
        assertEquals(explicit,ShelfCategoryStylePolicy.decode(ShelfCategoryStylePolicy.encode(explicit)!!))
        val off=ShelfCategoryStylePolicy.render(explicit.copy(marker=ShelfCategoryStylePolicy.Marker.OFF),true,200,true)
        assertFalse(off.measuredMarker||off.fallbackChip)
        assertNull(ShelfCategoryStylePolicy.decode("ABOVE|TRAVEL|TOP|999|0|2"))
    }
    @Test fun headerDesignUsesActualTargetTimeAndStrictOptions(){
        val d=HeaderWidgetDesignPolicy.Design(HeaderWidgetDesignPolicy.WeatherMode.CURRENT,3,false,false,
            HeaderWidgetDesignPolicy.PrayerMode.COUNTDOWN,false)
        assertEquals(d,HeaderWidgetDesignPolicy.decode(HeaderWidgetDesignPolicy.encode(d)!!))
        assertEquals("—",HeaderWidgetDesignPolicy.prayerRemaining(0,null))
        assertEquals("1 sa 1 dk",HeaderWidgetDesignPolicy.prayerRemaining(0,3600001))
        assertEquals("0 dk",HeaderWidgetDesignPolicy.prayerRemaining(100,50))
        assertNull(HeaderWidgetDesignPolicy.decode("CURRENT|8|false|false|NEXT|true"))
    }
}
