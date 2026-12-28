package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class KeyInputLabPolicyTest{
 @Test fun realDownRepeatUpAndNextGap(){
  val lab=KeyInputLabPolicy();val id=KeyInputLabPolicy.Id(1,22,10)
  assertNull(lab.capture(id,true,100,100,0,107).heldMs)
  assertEquals(7L,lab.capture(id,true,100,110,1,117).eventAgeMs)
  val up=lab.capture(id,false,100,650,0,655)
  assertEquals(550L,up.heldMs);assertEquals(1,up.repeats)
  assertEquals(120L,lab.capture(id,true,770,770,0,771).gapMs)
 }
 @Test fun unmatchedCanceledAndOtherDeviceAreNotReportedAsHold(){
  val lab=KeyInputLabPolicy();val id=KeyInputLabPolicy.Id(1,22,10)
  lab.capture(id,true,100,100,0,102)
  assertNull(lab.capture(id.copy(device=2),false,100,900,0,903).heldMs)
  assertNull(lab.capture(id,false,100,900,0,903,true).heldMs)
  assertNull(lab.capture(id,false,100,1000,0,1003).heldMs)
  assertNull(lab.capture(id,true,2000,2000,0,1900).eventAgeMs)
 }
}
