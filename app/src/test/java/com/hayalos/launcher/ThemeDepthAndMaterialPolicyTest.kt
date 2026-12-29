package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class ThemeDepthAndMaterialPolicyTest {
    @Test fun depthPresetsPreserveOtherProperties(){
        val original=ThemeElementAppearance(backgroundPack=8,width=4,height=3,font=2,shadowColor=0xFF222222.toInt(),glowColor=0xFF998877.toInt(),foreground=0xFF010203.toInt())
        for(preset in ThemeDepthPresetPolicy.Preset.entries){
            val changed=ThemeDepthPresetPolicy.apply(original,preset)
            assertEquals(original,changed.copy(shadow=original.shadow,glow=original.glow,borderWidth=original.borderWidth,borderStyle=original.borderStyle))
        }
    }
    @Test fun worstSwatchNotAverageAndCompetingTextRecommendations(){
        val actual=ThemeContrastPolicy.evaluateSamples(listOf(0xFFFFFFFF.toInt(),0xFF000000.toInt()),0xFFFFFFFF.toInt(),0xFF111111.toInt())
        assertEquals(1.0,actual.ratio,0.0001)
        assertEquals(1.0,actual.recommendedRatio,0.0001)
        val dark=ThemeContrastPolicy.evaluateSamples(listOf(0xFF111111.toInt(),0xFF222222.toInt()),0xFF333333.toInt(),0xFF111111.toInt())
        assertEquals(-1,dark.recommendedForeground)
        assertTrue(dark.recommendedRatio>4.5)
    }
}
