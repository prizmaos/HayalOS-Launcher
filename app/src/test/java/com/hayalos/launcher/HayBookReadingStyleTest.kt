package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test

class HayBookReadingStyleTest {
    @Test fun clampsStructuralFieldsAndNonFiniteBrightness(){
        val normalized=HayBookReadingStyle(100,-1,9,-3,Float.NaN,true,false,true).normalize()
        assertEquals(32,normalized.font);assertEquals(2,normalized.spacing)
        assertEquals(3,normalized.theme);assertEquals(0,normalized.texture)
        assertEquals(1f,normalized.brightness,0f)
        assertFalse(normalized.doublePage)
    }
    @Test fun allBuiltInStylesStayInRealReaderRanges(){
        assertEquals(6,HayBookReadingProfiles.presets.size)
        assertEquals(6,HayBookReadingProfiles.presets.map{it.second}.distinct().size)
        HayBookReadingProfiles.presets.forEach{assertEquals(it.second,it.second.normalize())}
    }
}
