package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookStudyPolicyTest {
    @Test fun transitionsUseMonotonicDeadlines() {
        val s=HayBookStudyPolicy.start("book",25,5,1000L,true)!!
        assertEquals(1500L,HayBookStudyPolicy.remainingSeconds(s,1000L))
        assertEquals(HayBookStudyPolicy.Phase.FOCUS,HayBookStudyPolicy.advance(s,1500999).phase)
        val rest=HayBookStudyPolicy.advance(s,1501000)
        assertEquals(HayBookStudyPolicy.Phase.BREAK,rest.phase)
        assertEquals(300L,HayBookStudyPolicy.remainingSeconds(rest,1501000))
        assertEquals(HayBookStudyPolicy.Phase.FINISHED,HayBookStudyPolicy.advance(rest,1801000).phase)
        assertEquals(HayBookStudyPolicy.Phase.FINISHED,HayBookStudyPolicy.advance(s,1901000).phase)
    }
    @Test fun invalidInputNeverStarts() {
        assertNull(HayBookStudyPolicy.start("",25,5,0,false))
        assertNull(HayBookStudyPolicy.start("book",0,5,0,false))
        assertNull(HayBookStudyPolicy.start("book",25,9,0,false))
        assertNull(HayBookStudyPolicy.start("book",25,5,Long.MAX_VALUE,false))
    }
    @Test fun silenceOnlyFocusAndExplicitOptIn() {
        val s=HayBookStudyPolicy.start("book",10,5,0,true)!!
        assertTrue(s.quietActive)
        assertFalse(HayBookStudyPolicy.advance(s,600000).quietActive)
        assertFalse(HayBookStudyPolicy.start("book",10,5,0,false)!!.quietActive)
    }
}
