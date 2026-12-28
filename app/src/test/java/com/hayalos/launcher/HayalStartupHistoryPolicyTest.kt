package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test

class HayalStartupHistoryPolicyTest{
 @Test fun retentionAndBoundAndDistinctKinds(){
    val now=4_000_000_000L
    val p=HayalStartupHistoryPolicy
    val base=HayalStartupHistoryPolicy.Sample(now,120, HayalStartupHistoryPolicy.Kind.PROCESS_FIRST)
    val list=(1..40).map{base.copy(at=now-it,durationMs=it.toLong())}+base.copy(at=now-p.RETENTION_MS-1)+base.copy(at=now+1)
    val result=p.bounded(list,now)
    assertEquals(30,result.size);assertEquals(now-1,result.first().at)
    assertEquals(5L,p.summary((1..10).map{base.copy(durationMs=it.toLong())})!!.p50Ms)
    assertEquals(10L,p.summary((1..10).map{base.copy(durationMs=it.toLong())})!!.p95Ms)
 }
 @Test fun skipsInvalidAndInsufficientSamples(){
    val p=HayalStartupHistoryPolicy
    val base=HayalStartupHistoryPolicy.Sample(100,20, HayalStartupHistoryPolicy.Kind.ACTIVITY_LATER)
    assertTrue(p.bounded(listOf(base.copy(durationMs=-1),base.copy(at=0)),100).isEmpty())
    assertNull(p.summary(listOf(base)))
 }
}
