package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class HayBookLeitnerPolicyTest {
    private val day = 86_400_000L

    @Test fun advancesOnCorrectUpToMaxAndResetsOnWrong() {
        val c1 = HayBookLeitnerPolicy.CardState("q1", box = 1, nextDueMs = 0L, reviews = 0)
        val c2 = HayBookLeitnerPolicy.review(c1, correct = true, nowMs = 1000L)
        assertEquals(2, c2.box)
        assertEquals(1000L + 3 * day, c2.nextDueMs)
        assertEquals(1, c2.reviews)

        val cWrong = HayBookLeitnerPolicy.review(c2, correct = false, nowMs = 5000L)
        assertEquals(1, cWrong.box)
        assertEquals(5000L + day, cWrong.nextDueMs)
        assertEquals(2, cWrong.reviews)

        val cMax = HayBookLeitnerPolicy.review(c1.copy(box = 5), correct = true, nowMs = 0L)
        assertEquals(5, cMax.box)
        assertEquals(30 * day, cMax.nextDueMs)
    }

    @Test fun returnsDueCardsLowestBoxAndOldestFirst() {
        val cards = listOf(
            HayBookLeitnerPolicy.CardState("future", box = 1, nextDueMs = 1000L),
            HayBookLeitnerPolicy.CardState("box3", box = 3, nextDueMs = 10L),
            HayBookLeitnerPolicy.CardState("box1Late", box = 1, nextDueMs = 50L),
            HayBookLeitnerPolicy.CardState("box1Early", box = 1, nextDueMs = 5L)
        )
        assertEquals(
            listOf("box1Early", "box1Late", "box3"),
            HayBookLeitnerPolicy.dueCards(cards, nowMs = 100L).map { it.cardId }
        )
    }
}
