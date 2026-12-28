package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayTvDeviceCodecPolicyTest{
 @Test fun supportDoesNotTurnUnknownIntoNo(){
  val p=HayTvDeviceCodecPolicy
  assertEquals(HayTvDeviceCodecPolicy.Support.YES,p.support(listOf(false,true,null)))
  assertEquals(HayTvDeviceCodecPolicy.Support.NO,p.support(listOf(false,false)))
  assertEquals(HayTvDeviceCodecPolicy.Support.UNKNOWN,p.support(listOf(false,null)))
  assertEquals(HayTvDeviceCodecPolicy.Support.UNKNOWN,p.support(emptyList()))
 }
 @Test fun aggregateKnownClaimsAndChannels(){
  val p=HayTvDeviceCodecPolicy
  val c=p.combine(listOf(HayTvDeviceCodecPolicy.Claim(true,listOf(true,false,null,false),6),HayTvDeviceCodecPolicy.Claim(false,listOf(false,true,false,null),2)))
  assertEquals(2,c.count);assertEquals(HayTvDeviceCodecPolicy.Support.YES,c.hardware)
  assertEquals(listOf(HayTvDeviceCodecPolicy.Support.YES,HayTvDeviceCodecPolicy.Support.YES,HayTvDeviceCodecPolicy.Support.UNKNOWN,HayTvDeviceCodecPolicy.Support.UNKNOWN),c.video)
  assertEquals(6,c.maxChannels)
  assertNull(p.combine(listOf(HayTvDeviceCodecPolicy.Claim(null,emptyList(),0))).maxChannels)
 }
}
