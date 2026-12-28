package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayExamReviewPolicyTest {
    private fun q(id:String,group:String="Ehliyet",section:String="Trafik")=
        HayExamQuestion(id,group,"Test",section,"Soru",listOf("A","B"),0,"","")
    @Test fun ownerHistoryUnchangedAndGuestNeverPersisted() {
        assertEquals("haybook_exams",HayExamReviewPolicy.preferenceName("MAIN"))
        assertEquals("haybook_exams_child",HayExamReviewPolicy.preferenceName("CHILD"))
        assertNull(HayExamReviewPolicy.preferenceName("GUEST"))
        assertNull(HayExamReviewPolicy.preferenceName("unknown"))
    }
    @Test fun privateQuestionsOnlyForOwner(){
        assertTrue(HayExamReviewPolicy.canAccess("MAIN","İçe aktarılan"))
        assertTrue(HayExamReviewPolicy.canAccess("MAIN",HayBookQuestionPolicy.GROUP))
        assertFalse(HayExamReviewPolicy.canAccess("CHILD","İçe aktarılan"))
        assertFalse(HayExamReviewPolicy.canAccess("GUEST",HayBookQuestionPolicy.GROUP))
        assertTrue(HayExamReviewPolicy.canAccess("CHILD","Ehliyet"))
        assertFalse(HayExamReviewPolicy.canAccess("unknown","Ehliyet"))
    }
    @Test fun reviewUsesCurrentEligibleOrderAndLimit(){
        val available=listOf(q("a"),q("b"),q("a"),q("d"))
        assertEquals(listOf("a","d"),HayExamReviewPolicy.missed(available,setOf("a","d","deleted"),20).map{it.id})
        assertEquals(listOf("a"),HayExamReviewPolicy.missed(available,setOf("a","d"),1).map{it.id})
        assertTrue(HayExamReviewPolicy.missed(available,setOf("deleted"),20).isEmpty())
    }
}
