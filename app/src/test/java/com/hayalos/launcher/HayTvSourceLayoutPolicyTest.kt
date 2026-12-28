package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayTvSourceLayoutPolicyTest{
 @Test fun redactedByDefaultAndOptionalBoundedSafeLabels(){
  val entries=listOf(HayTvSourceLayoutPolicy.Entry("Haber kanalı","Ulusal",true,true,true,1),HayTvSourceLayoutPolicy.Entry("https://secret.com/x?token=abc","Gizli",false,false,true,0))
  val redacted=HayTvSourceLayoutPolicy.report("xtream","live",20,entries,false)
  assertFalse(redacted.contains("Haber"));assertFalse(redacted.contains("Ulusal"));assertFalse(redacted.contains("secret"));assertTrue(redacted.contains("\"hidden\":true"))
  val labels=HayTvSourceLayoutPolicy.report("xtream","live",20,entries,true)
  assertTrue(labels.contains("Haber kanalı"));assertTrue(labels.contains("Ulusal"));assertFalse(labels.contains("secret"))
  assertTrue(labels.contains("\"favorite_count\":2"))
  assertFalse(labels.contains("source_id"))
 }
 @Test fun neverSerializesLinkLikeOrOpaqueLabels(){
  val p=HayTvSourceLayoutPolicy
  for(x in listOf("https://example.com","example.org","123456789","ABCDEFGHIJKLMNOPQRSTUVWXYZ012345","user:pass","token=abc"))assertNull(p.safeLabel(x))
  assertEquals("Türkçe Haber",p.safeLabel(" Türkçe  Haber "))
 }
}
