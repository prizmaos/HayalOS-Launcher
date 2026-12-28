package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayalFrameMetricPolicyTest{
 @Test fun nearestRankUsesActualValidDurations(){
    val c=HayalFrameMetricPolicy.Collector()
    listOf(10L,20L,30L,40L,50L).forEach{c.add(it*1_000_000,false,0)}
    c.add(0,false,0);c.add(1_000_000,true,0);c.add(-1,false,3)
    val result=c.snapshot()
    assertEquals(5,result.count)
    assertEquals(30.0,result.p50Ms!!,0.00001)
    assertEquals(50.0,result.p95Ms!!,0.00001)
    assertEquals(3L,result.missedCallbacks)
 }
 @Test fun capAndSparseDataAndClose(){
    val c=HayalFrameMetricPolicy.Collector()
    c.add(5_000_000,false,0)
    assertNull(c.snapshot().p95Ms)
    repeat(700){c.add(10_000_000,false,0)}
    val full=c.finish()
    assertEquals(600,full.count);assertTrue(full.capped)
    c.add(99_000_000,false,10)
    assertEquals(full,c.snapshot())
 }
}
