package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class ThemeContrastPolicyTest {
    @Test fun blackWhiteReference() {
        val result=ThemeContrastPolicy.evaluate(0xff000000.toInt(),0xffffffff.toInt(),0xff111111.toInt())
        assertEquals(21.0,result.ratio,0.001)
        assertEquals(0xffffffff.toInt(),result.recommendedForeground)
    }
    @Test fun darkOnDarkSuggestsWhite() {
        val result=ThemeContrastPolicy.evaluate(0xff222222.toInt(),0xff222222.toInt(),0xff000000.toInt())
        assertEquals(1.0,result.ratio,0.001)
        assertTrue(result.recommendedRatio>=4.5)
        assertEquals(0xffffffff.toInt(),result.recommendedForeground)
    }
    @Test fun transparentBackgroundUsesBackingReference() {
        val transparent=0x00000000
        val dark=ThemeContrastPolicy.evaluate(transparent,0xffffffff.toInt(),0xff000000.toInt())
        val light=ThemeContrastPolicy.evaluate(transparent,0xffffffff.toInt(),0xffffffff.toInt())
        assertEquals(21.0,dark.ratio,0.001)
        assertEquals(1.0,light.ratio,0.001)
        assertEquals(0xff000000.toInt(),light.recommendedForeground)
    }
    @Test fun foregroundAlphaIsNotTreatedAsOpaque() {
        val fading=ThemeContrastPolicy.evaluate(0xff000000.toInt(),0x00ffffff,0xff000000.toInt())
        assertEquals(1.0,fading.ratio,0.001)
    }
}
