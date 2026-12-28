package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayCastGuidePolicyTest {
    @Test fun validCurrentAndFutureOnly(){
        val now=100000L
        val current=HayCastGuidePolicy.Program(" Haber ",90000,110000)
        val next=HayCastGuidePolicy.Program("Belgesel",110000,120000)
        val result=HayCastGuidePolicy.visible(HayCastGuidePolicy.Snapshot(current,next),now)!!
        assertEquals("Haber",result.current?.title)
        assertEquals(next,result.next)
    }
    @Test fun staleOrMalformedWindowNeverPublished(){
        val bad=HayCastGuidePolicy.Program("Eski",0,100)
        assertNull(HayCastGuidePolicy.visible(HayCastGuidePolicy.Snapshot(bad,bad),500))
        assertNull(HayCastGuidePolicy.visible(HayCastGuidePolicy.Snapshot(HayCastGuidePolicy.Program("",0,1000),null),500))
    }
}
