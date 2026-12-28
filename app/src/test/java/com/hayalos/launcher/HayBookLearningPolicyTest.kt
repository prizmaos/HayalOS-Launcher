package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class HayBookLearningPolicyTest {
    private val now=10_000_000_000L
    private fun attempt(i:Int)=HayBookLearningPolicy.Attempt(UUID(0,i.toLong()).toString(),now-i,"Ehliyet",false,3,1,5)
    @Test fun duplicateAttemptDoesNotDoubleCount() {
        val row=attempt(1)
        assertEquals(listOf(row),HayBookLearningPolicy.add(listOf(row),row.copy(correct=4),now))
    }
    @Test fun rejectsImpossibleFutureAndExpiredResults() {
        val row=attempt(1)
        val rows=listOf(row,row.copy(id=UUID(0,2L).toString(),correct=6),row.copy(id=UUID(0,3L).toString(),at=now+1),row.copy(id=UUID(0,4L).toString(),at=now-HayBookLearningPolicy.RETENTION_MS-1))
        assertEquals(listOf(row),HayBookLearningPolicy.bounded(rows,now))
    }
    @Test fun capsToNewestHundredWithoutLosingQuestionTotals() {
        val rows=(1..120).map(::attempt)
        val kept=HayBookLearningPolicy.bounded(rows.reversed(),now)
        assertEquals(100,kept.size)
        assertEquals(attempt(1),kept.first())
        assertEquals(500,kept.sumOf{it.total})
    }
}
