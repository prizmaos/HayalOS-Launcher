package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test
import com.hayalos.launcher.HayBookWordbookPolicy.Grade

class HayBookWordbookPolicyTest {
    private val policy = HayBookWordbookPolicy
    private val now = 1_000_000_000L
    private fun id(i: Int) = "12345678-1234-1234-1234-" + i.toString().padStart(12, '0')
    private fun card(i: Int = 1, term: String = "Ağaç", meaning: String = "Bir bitki") =
        policy.create(id(i), term, meaning, now)!!

    @Test fun boundedUnicodeCandidatesAreWordsNotPageText() {
        assertEquals(listOf("Ağaç", "İstanbul", "kitap"), policy.candidates("Ağaç, AĞAÇ; İstanbul! kitap 12. x"))
        assertTrue(policy.candidates("x".repeat(500)).isEmpty())
        val many = (1..180).map { "kelime" + ('a' + it / 26) + ('a' + it % 26) }.joinToString(" ")
        assertEquals(120, policy.candidates(many).size)
    }

    @Test fun userAuthoredFieldsAreValidatedAndSearchIsAccentInsensitive() {
        val card = card(term = "  Ağaç ", meaning = " Bitki türü ")
        assertEquals("Ağaç", card.term)
        assertEquals("Bitki türü", card.meaning)
        assertTrue(policy.matches(card, "agac turu"))
        assertFalse(policy.matches(card, "deniz"))
        assertNull(policy.create(id(2), " ", "x", now))
        assertNull(policy.create(id(2), "a", "a".repeat(policy.MAX_MEANING+1), now))
        assertNull(policy.create(id(2), "a\nb", "x", now))
        assertNull(policy.create("bad", "abc", "", now))
    }

    @Test fun duplicateAndCapacityChecksDoNotOverwriteCards() {
        assertFalse(policy.canAdd(listOf(card()), card(i=2, term="AĞAÇ")))
        assertFalse(policy.canAdd(listOf(card()), card(term="Başka")))
        assertTrue(policy.canAdd(listOf(card()), card(i=2, term="Başka")))
        val full = (1..policy.MAX_CARDS).map { card(i=it, term="Kelime $it") }
        assertFalse(policy.canAdd(full, card(i=999, term="Fazla")))
    }

    @Test fun reviewRequiresDueCardWithAnswerAndUsesActualUserGrade() {
        val original = card()
        val again = policy.review(original, Grade.AGAIN, now)!!
        assertEquals(now + policy.AGAIN, again.dueAt)
        assertEquals(0, again.stage)
        assertEquals(1, again.reviews)
        assertNull(policy.review(again, Grade.KNOWN, now))
        val known = policy.review(again, Grade.KNOWN, again.dueAt)!!
        assertEquals(1, known.stage)
        assertEquals(again.dueAt + policy.DAY, known.dueAt)
        val hard = policy.review(known, Grade.HARD, known.dueAt)!!
        assertEquals(0, hard.stage)
        assertEquals(known.dueAt + policy.DAY, hard.dueAt)
        assertNull(policy.review(card(meaning=""), Grade.KNOWN, now))
        assertNull(policy.review(original, Grade.KNOWN, now-1))
    }

    @Test fun dueListExcludesUnansweredAndFutureAndFinalStageIsBounded() {
        val first=card()
        val future=policy.review(card(2,"Ev"), Grade.KNOWN, now)!!
        val empty=card(3,"Su","")
        assertEquals(listOf(first), policy.due(listOf(future,empty,first),now))
        val mature = first.copy(stage=policy.intervals.lastIndex, reviews=5, lastReviewedAt=now-1)
        val next = policy.review(mature,Grade.KNOWN,now)!!
        assertEquals(policy.intervals.lastIndex,next.stage)
        assertEquals(now + 60 * policy.DAY,next.dueAt)
    }
}
