package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayTvSourceGroupVisibilityPolicyTest{
 private val a="a".repeat(64)
 private val b="b".repeat(64)
 @Test fun exactSourceModeAndNormalizedRawGroup(){
  val key=HayTvSourceGroupVisibilityPolicy.key(a,"live"," Haber ")!!
  assertEquals(key,HayTvSourceGroupVisibilityPolicy.key(a,"live","haber"))
  assertNotEquals(key,HayTvSourceGroupVisibilityPolicy.key(b,"live","haber"))
  assertNotEquals(key,HayTvSourceGroupVisibilityPolicy.key(a,"radio","haber"))
  assertNotEquals(key,HayTvSourceGroupVisibilityPolicy.key(a,"live","spor"))
  assertNull(HayTvSourceGroupVisibilityPolicy.key(a,"live","haber",true))
  assertNull(HayTvSourceGroupVisibilityPolicy.key("not-a-fingerprint","live","haber"))
  assertTrue(HayTvSourceGroupVisibilityPolicy.visible(setOf(key),b,"live","haber",false))
  assertFalse(HayTvSourceGroupVisibilityPolicy.visible(setOf(key),a,"live","haber",false))
  assertTrue(HayTvSourceGroupVisibilityPolicy.visible(setOf(key),a,"live","haber",true))
 }
 @Test fun boundedToggleRejectsConflictingExpectedState(){
  val key=HayTvSourceGroupVisibilityPolicy.key(a,"movie","")!!
  val hidden=HayTvSourceGroupVisibilityPolicy.change(emptySet(),key,false,true)!!
  assertTrue(key in hidden)
  assertNull(HayTvSourceGroupVisibilityPolicy.change(hidden,key,false,false))
  assertEquals(emptySet<String>(),HayTvSourceGroupVisibilityPolicy.change(hidden,key,true,false))
 }
}
