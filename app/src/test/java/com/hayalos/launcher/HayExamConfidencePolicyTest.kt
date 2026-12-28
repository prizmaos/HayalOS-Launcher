package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayExamConfidencePolicyTest {
    @Test fun excludesBlankAndUnratedAndReportsRealCorrectness(){
        val r=HayExamConfidencePolicy.summarize(listOf(0,1,0,0,1),listOf(0,0,-1,0,1),listOf(3,3,3,0,1))
        assertEquals(3,r.sumOf{it.rated})
        assertEquals(2,r.sumOf{it.correct})
        assertEquals(1,r.single{it.level==3}.correct)
        assertEquals(2,r.single{it.level==3}.rated)
        assertEquals(1,r.single{it.level==1}.correct)
    }
    @Test fun mismatchingOrInvalidConfidenceDoesNotBecomeAClaim(){
        assertTrue(HayExamConfidencePolicy.summarize(listOf(0),emptyList(),listOf(3)).isEmpty())
        assertTrue(HayExamConfidencePolicy.summarize(listOf(0),listOf(0),listOf(9)).isEmpty())
    }
}
