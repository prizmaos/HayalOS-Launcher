package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookLeitnerWorkflowTest {
    private val first="00000000-0000-4000-8000-000000000001"
    private val second="00000000-0000-4000-8000-000000000002"
    private val day=86_400_000L
    private fun card(id:String,correct:Int=0)=HayBookLeitnerPolicy.cardKey(id,"Matematik","Toplama","2+2?",listOf("4","5"),correct)!!

    @Test fun contentAndOrderFingerprintChangeWithRealQuestion() {
        val a=card("a");val b=card("b")
        assertNotEquals(a,card("a",1))
        assertNotEquals(a,b)
        assertNotEquals(a,HayBookLeitnerPolicy.cardKey("a","Matematik","Toplama","2+2?",listOf("4","5"),0,listOf("scene-v2")))
        assertFalse(a.contains("Matematik"))
        assertNotEquals(HayBookLeitnerPolicy.sessionKey(listOf(a,b)),HayBookLeitnerPolicy.sessionKey(listOf(b,a)))
        assertNull(HayBookLeitnerPolicy.sessionKey(listOf(a,a)))
        assertNull(HayBookLeitnerPolicy.cardKey("x","G","S","Soru",listOf("a","a"),0))
    }

    @Test fun realCorrectAndWrongAnswersScheduleAndDueSelection() {
        val a=card("a");val b=card("b");val now=100L
        val state=HayBookLeitnerPolicy.applyAttempt(HayBookLeitnerPolicy.Snapshot(),first,
            listOf(HayBookLeitnerPolicy.Answer(a,true),HayBookLeitnerPolicy.Answer(b,false)),now)!!
        assertEquals(2,state.updated)
        val rows=state.snapshot.cards.associateBy{it.cardId}
        assertEquals(2,rows.getValue(a).box)
        assertEquals(now+3*day,rows.getValue(a).nextDueMs)
        assertEquals(1,rows.getValue(b).box)
        assertEquals(now+day,rows.getValue(b).nextDueMs)
        assertTrue(HayBookLeitnerPolicy.dueCards(state.snapshot.cards,now).isEmpty())
        assertEquals(listOf(b),HayBookLeitnerPolicy.dueCards(state.snapshot.cards,now+day).map{it.cardId})
        val reviewed=HayBookLeitnerPolicy.applyAttempt(state.snapshot,second,listOf(HayBookLeitnerPolicy.Answer(b,true)),now+day)!!
        assertEquals(2,reviewed.snapshot.cards.single{it.cardId==b}.box)
        assertEquals(2,reviewed.snapshot.cards.single{it.cardId==b}.reviews)
    }

    @Test fun repeatCannotDoubleCountAttemptAndBlankSessionCannotCreateCards() {
        val a=card("a");val rows=listOf(HayBookLeitnerPolicy.Answer(a,true))
        assertNull(HayBookLeitnerPolicy.applyAttempt(HayBookLeitnerPolicy.Snapshot(),first,emptyList(),1))
        val once=HayBookLeitnerPolicy.applyAttempt(HayBookLeitnerPolicy.Snapshot(),first,rows,1)!!
        val replay=HayBookLeitnerPolicy.applyAttempt(once.snapshot,first,rows,10)!!
        assertTrue(replay.duplicate);assertEquals(0,replay.updated);assertEquals(once.snapshot,replay.snapshot)
        assertNull(HayBookLeitnerPolicy.applyAttempt(once.snapshot,second,rows+rows,11))
    }

    @Test fun capacityPreservesPriorCardsAndStillUpdatesExistingCard() {
        val cards=(1..HayBookLeitnerPolicy.MAX_RECORDS).map{n->HayBookLeitnerPolicy.CardState(card(n.toString()),1,1,1)}
        val snapshot=HayBookLeitnerPolicy.Snapshot(cards)
        val outcome=HayBookLeitnerPolicy.applyAttempt(snapshot,first,
            listOf(HayBookLeitnerPolicy.Answer(card("new"),true),HayBookLeitnerPolicy.Answer(cards.first().cardId,true)),2)!!
        assertEquals(1,outcome.updated);assertEquals(1,outcome.skipped)
        assertEquals(cards.map{it.cardId}.toSet(),outcome.snapshot.cards.map{it.cardId}.toSet())
        assertEquals(2,outcome.snapshot.cards.first{it.cardId==cards.first().cardId}.box)
    }

    @Test fun corruptSnapshotAndLargeClocksFailClosedOrSaturate() {
        val c=HayBookLeitnerPolicy.CardState(card("a"),2,5,1)
        assertFalse(HayBookLeitnerPolicy.valid(HayBookLeitnerPolicy.Snapshot(listOf(c,c))))
        assertNull(HayBookLeitnerPolicy.applyAttempt(HayBookLeitnerPolicy.Snapshot(listOf(c.copy(box=99))),first,listOf(HayBookLeitnerPolicy.Answer(c.cardId,true)),1))
        val safe=HayBookLeitnerPolicy.review(c.copy(reviews=Int.MAX_VALUE),true,Long.MAX_VALUE)
        assertEquals(Long.MAX_VALUE,safe.nextDueMs)
        assertEquals(Int.MAX_VALUE,safe.reviews)
    }
}
