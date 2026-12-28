package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test

class HayExamTopicMapTest {
    @Test fun countsAndOriginalMissedIndices() {
        val q=listOf(HayExamTopicItem("Ehliyet","Trafik",0), HayExamTopicItem("Ehliyet","İlk yardım",1), HayExamTopicItem("Ehliyet","Trafik",2), HayExamTopicItem("Ehliyet","Trafik",0))
        val r=HayExamTopicMap.summarize(q,listOf(0,-1,1))
        val traffic=r.first{it.section=="Trafik"}
        assertEquals(3,traffic.total)
        assertEquals(1,traffic.correct)
        assertEquals(1,traffic.wrong)
        assertEquals(1,traffic.blank)
        assertEquals(listOf(2,3),traffic.missed)
        assertEquals(2,traffic.nextMissed(0))
        assertEquals(3,traffic.nextMissed(2))
        assertEquals(2,traffic.nextMissed(3))
        assertEquals(1,r.first{it.section=="İlk yardım"}.blank)
    }
    @Test fun emptyAndPerfect() {
        assertTrue(HayExamTopicMap.summarize(emptyList(), listOf(1)).isEmpty())
        val r=HayExamTopicMap.summarize(listOf(HayExamTopicItem(""," ",1)),listOf(1,2)).single()
        assertEquals("Genel",r.section)
        assertEquals(1,r.correct)
        assertNull(r.nextMissed(0))
    }
    @Test fun sameSectionDifferentGroupsNeverMerged() {
        val q=listOf(HayExamTopicItem("A","Genel",0),HayExamTopicItem("B","Genel",0))
        val r=HayExamTopicMap.summarize(q,listOf(0,2))
        assertEquals(2,r.size)
        assertEquals(1,r.first{it.group=="B"}.wrong)
        assertEquals(listOf(1),r.first{it.group=="B"}.missed)
    }
}
