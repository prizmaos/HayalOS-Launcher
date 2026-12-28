package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test

class DisplaySafeAreaPolicyTest{
 @Test fun boundsAndExemptions(){
  val p=DisplaySafeAreaPolicy
  assertEquals(DisplaySafeAreaPolicy.Calibration(6,0),DisplaySafeAreaPolicy.Calibration(99,-9).normalized())
  assertTrue(p.appliesTo("home",ScreenScaleClass.TV_1080P))
  assertTrue(p.appliesTo("settings",ScreenScaleClass.TV_4K))
  assertFalse(p.appliesTo("haytv",ScreenScaleClass.TV_1080P))
  assertFalse(p.appliesTo("safe_area",ScreenScaleClass.TV_1080P))
  assertFalse(p.appliesTo("home",ScreenScaleClass.PHONE_COMPACT))
 }
}
