package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class PlayerSafeControlPolicyTest {
    @Test fun uniformScaleHonorsLargerCalibratedInset(){
        assertEquals(0.88f,DisplaySafeAreaPolicy.playerControlScale(ScreenScaleClass.TV_1080P,true,DisplaySafeAreaPolicy.Calibration(2,6)),0.001f)
        assertEquals(0.92f,DisplaySafeAreaPolicy.playerControlScale(ScreenScaleClass.TV_4K,true,DisplaySafeAreaPolicy.Calibration(4,1)),0.001f)
    }
    @Test fun defaultAndPhonesNeverShrink(){
        assertEquals(1f,DisplaySafeAreaPolicy.playerControlScale(ScreenScaleClass.TV_1080P,false,DisplaySafeAreaPolicy.Calibration(6,6)),0.001f)
        assertEquals(1f,DisplaySafeAreaPolicy.playerControlScale(ScreenScaleClass.PHONE_COMPACT,true,DisplaySafeAreaPolicy.Calibration(6,6)),0.001f)
    }
}
