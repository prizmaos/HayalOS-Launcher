package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookFamilyClubPolicyTest{
    private val a="a".repeat(64)
    private val b="b".repeat(64)
    @Test fun neverAddsUnapprovedOrMarksAnUnfinishedStory(){
        val empty=HayBookFamilyClubPolicy.Plan()
        assertNull(HayBookFamilyClubPolicy.toggle(empty,a,false))
        val plan=requireNotNull(HayBookFamilyClubPolicy.toggle(empty,a,true))
        assertNull(HayBookFamilyClubPolicy.mark(plan,a,true,false))
        assertNull(HayBookFamilyClubPolicy.mark(plan,b,true,true))
        assertNull(HayBookFamilyClubPolicy.mark(plan,a,false,true))
        val done=requireNotNull(HayBookFamilyClubPolicy.mark(plan,a,true,true))
        assertEquals(1,HayBookFamilyClubPolicy.progress(done,setOf(a)))
        assertEquals(0,HayBookFamilyClubPolicy.progress(done,emptySet()))
        assertEquals(empty,HayBookFamilyClubPolicy.toggle(done,a,false))
    }
    @Test fun boundsAndMalformedRecordsFailClosed(){
        assertFalse(HayBookFamilyClubPolicy.valid(HayBookFamilyClubPolicy.Plan(goal=2)))
        assertFalse(HayBookFamilyClubPolicy.valid(HayBookFamilyClubPolicy.Plan(stories=setOf("invalid"))))
        assertFalse(HayBookFamilyClubPolicy.valid(HayBookFamilyClubPolicy.Plan(stories=setOf(a),marked=setOf(b))))
    }
}
