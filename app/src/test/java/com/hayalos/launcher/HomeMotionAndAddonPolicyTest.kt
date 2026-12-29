package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HomeMotionAndAddonPolicyTest{
    @Test fun defaultKeepsExistingThemeAndRejectsUnknownMotionValues(){
        val default=HomeMotionPolicy.Settings()
        assertEquals(0,default.parallaxDp)
        assertFalse(default.wave||default.indicator)
        assertEquals(HomeMotionPolicy.Menu.PINNED,default.menu)
        val edited=default.copy(parallaxDp=8,wave=true,indicator=true,duration=320,
            neighborDelay=45,menu=HomeMotionPolicy.Menu.AUTO,hideAfter=20)
        assertEquals(edited,HomeMotionPolicy.decode(HomeMotionPolicy.encode(edited)))
        assertNull(HomeMotionPolicy.decode("99|true|true|200|25|PINNED|10"))
        assertNull(HomeMotionPolicy.decode("4|true|true|9999|25|PINNED|10"))
        assertNull(HomeMotionPolicy.decode("4|true|true|200|25|UNKNOWN|10"))
        assertNull(HomeMotionPolicy.decode("4|true|true|200|25|AUTO|0"))
    }

    @Test fun focusCoordinatesUseActualViewportAndLayerMotionStaysCovered(){
        assertEquals(HomeMotionPolicy.Point(0f,0f),HomeMotionPolicy.focusPoint(500f,300f,100f,100f,800f,400f))
        assertEquals(HomeMotionPolicy.Point(-1f,1f),HomeMotionPolicy.focusPoint(-1f,900f,100f,100f,800f,400f))
        assertEquals(HomeMotionPolicy.Point(0f,0f),HomeMotionPolicy.focusPoint(0f,0f,0f,0f,Float.NaN,100f))
        assertEquals(-2f,HomeMotionPolicy.translation(1f,100f,100f,1f),0f)
        assertEquals(0.5f,HomeMotionPolicy.translation(-1f,100f,100f,.25f),0f)
        assertEquals(0f,HomeMotionPolicy.translation(1f,0f,10f,1f),0f)
        assertEquals(0f,HomeMotionPolicy.translation(Float.NaN,100f,10f,1f),0f)
    }

    @Test fun neighborWaveNeverWrapsOrMovesFocusTarget(){
        assertEquals(1,HomeMotionPolicy.neighborDistance(4,3,10))
        assertEquals(2,HomeMotionPolicy.neighborDistance(4,6,10))
        assertNull(HomeMotionPolicy.neighborDistance(4,4,10))
        assertNull(HomeMotionPolicy.neighborDistance(0,9,10))
        assertNull(HomeMotionPolicy.neighborDistance(-1,0,10))
        assertEquals(1f,HomeMotionPolicy.waveScale(null),0f)
        assertTrue(HomeMotionPolicy.waveScale(1)<HomeMotionPolicy.waveScale(2))
        assertTrue(HomeMotionPolicy.waveScale(2)<1f)
    }

    @Test fun categoryMarkerUsesRealItemWidthAndClipsToVisibleBounds(){
        val span=HomeMotionPolicy.indicatorSpan(20f,100f,200f)!!
        assertEquals(36f,span.left,.001f)
        assertEquals(68f,span.width,.001f)
        val clipped=HomeMotionPolicy.indicatorSpan(-60f,100f,200f)!!
        assertEquals(0f,clipped.left,.001f)
        assertEquals(24f,clipped.width,.001f)
        assertNull(HomeMotionPolicy.indicatorSpan(210f,10f,200f))
        assertNull(HomeMotionPolicy.indicatorSpan(0f,0f,200f))
    }

    @Test fun automaticMenuHidingRequiresConfirmedContentFocusAndActiveMotion(){
        assertTrue(HomeMotionPolicy.canAutoHide(HomeMotionPolicy.Menu.AUTO,true,"body"))
        assertFalse(HomeMotionPolicy.canAutoHide(HomeMotionPolicy.Menu.AUTO,true,"header"))
        assertFalse(HomeMotionPolicy.canAutoHide(HomeMotionPolicy.Menu.AUTO,true,"headerToggle"))
        assertFalse(HomeMotionPolicy.canAutoHide(HomeMotionPolicy.Menu.AUTO,true,null))
        assertFalse(HomeMotionPolicy.canAutoHide(HomeMotionPolicy.Menu.AUTO,false,"body"))
        assertFalse(HomeMotionPolicy.canAutoHide(HomeMotionPolicy.Menu.PINNED,true,"body"))
        assertFalse(HomeMotionPolicy.canAutoHide(HomeMotionPolicy.Menu.MANUAL,true,"body"))
    }

    @Test fun newDockAndRailPreferencesKeepLegacyRecords(){
        val p=HomeMotionPolicy
        assertEquals(HomeMotionPolicy.Settings(),p.decode("0|false|false|200|25|PINNED|10"))
        val c=HomeMotionPolicy.Settings(dockMenu=HomeMotionPolicy.Menu.AUTO,dockHideAfter=20,railBoundary=true)
        assertEquals(c,p.decode(p.encode(c)))
        assertTrue(p.railEdge(0,5,true));assertTrue(p.railEdge(4,5,false));assertFalse(p.railEdge(2,5,true));assertFalse(p.railEdge(-1,5,true))
    }
    @Test fun memoryPressureAndFramePacingHaveHysteresis(){
        val p=HomeMotionPolicy
        val slow=List(12){40L};val fast=List(12){16L}
        var budget=p.budget(HomeMotionPolicy.Budget(),false,slow,60f)
        assertFalse(budget.throttled)
        budget=p.budget(budget,false,slow,60f);assertTrue(budget.throttled)
        repeat(2){budget=p.budget(budget,false,fast,60f);assertTrue(budget.throttled)}
        assertFalse(p.budget(budget,false,fast,60f).throttled)
        assertTrue(p.budget(HomeMotionPolicy.Budget(),true,emptyList(),60f).throttled)
    }

    @Test fun bundledAddonsOnlyUseReviewedPublicDataAndCompatibleRegions(){
        val all=ThemeAddonCatalog.Area.entries.toSet()
        val packs=ThemeAddonCatalog.list(all)
        assertEquals(4,packs.size)
        assertEquals(packs.size,packs.map{it.id}.distinct().size)
        assertTrue(packs.all{ThemeAddonCatalog.valid(it)})
        assertTrue(packs.flatMap{it.values.entries}.all{PortableThemeAppearancePolicy.portableKey(it.key,it.value)})
        assertTrue(ThemeAddonCatalog.list(emptySet()).isEmpty())
        val html=ThemeAddonCatalog.list(setOf(ThemeAddonCatalog.Area.HTML_CARDS)).single()
        assertEquals(html.values,ThemeAddonCatalog.reviewedValues("skin-sky-cloud",html.id,setOf(ThemeAddonCatalog.Area.HTML_CARDS)))
        assertNull(ThemeAddonCatalog.reviewedValues("skin-sky-cloud",html.id,setOf(ThemeAddonCatalog.Area.HORIZONTAL_DOCK)))
        assertNull(ThemeAddonCatalog.reviewedValues("invalid/theme",html.id,all))
        assertNull(ThemeAddonCatalog.reviewedValues("midnight","arbitrary-download",all))
        assertFalse(ThemeAddonCatalog.valid(html.copy(values=mapOf("app.private.id.background" to 1))))
    }
}
