package com.hayalos.launcher
import org.junit.Test
import org.junit.Assert.*
class HayTvRecordingNetworkPolicyTest{
 @Test fun defaultsRetainExistingHttpTimeouts(){
  val p=HayTvRecordingNetworkPolicy
  assertEquals(HayTvRecordingNetworkPolicy.Timeout(8000,8000),p.resolve(0,60,false))
  assertEquals(HayTvRecordingNetworkPolicy.Timeout(10000,15000),p.resolve(0,60,true))
  assertEquals(HayTvRecordingNetworkPolicy.Timeout(10000,15000),p.resolve(-1,null,true))
 }
 @Test fun explicitSourceAndFixedModesAreBounded(){
  val p=HayTvRecordingNetworkPolicy
  assertEquals(HayTvRecordingNetworkPolicy.Timeout(5000,5000),p.resolve(-1,1,false))
  assertEquals(HayTvRecordingNetworkPolicy.Timeout(60000,60000),p.resolve(-1,90,true))
  assertEquals(HayTvRecordingNetworkPolicy.Timeout(30000,30000),p.resolve(30,5,true))
  assertEquals(HayTvRecordingNetworkPolicy.Timeout(8000,8000),p.resolve(999,5,false))
 }
}
