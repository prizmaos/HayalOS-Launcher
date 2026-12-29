package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvNightBrightnessPolicyTest {
    @Test fun brightnessNeverBlacksOutWindow(){
        assertEquals(.15f,HayTvNightBrightnessPolicy.normalize(0f),.001f)
        assertEquals(.75f,HayTvNightBrightnessPolicy.normalize(1f),.001f)
        assertEquals(.35f,HayTvNightBrightnessPolicy.normalize(Float.NaN),.001f)
    }
    @Test fun restoreOnlyWhenStillOwned(){
        assertTrue(HayTvNightBrightnessPolicy.owns(.35f,.35f))
        assertFalse(HayTvNightBrightnessPolicy.owns(.50f,.35f))
        assertFalse(HayTvNightBrightnessPolicy.owns(-1f,.35f))
    }
}
