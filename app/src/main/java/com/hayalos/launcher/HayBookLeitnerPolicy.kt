package com.hayalos.launcher

/** 5-box Leitner spaced-repetition scheduler for exam review cards. */
internal object HayBookLeitnerPolicy {
    const val MIN_BOX = 1
    const val MAX_BOX = 5
    private const val DAY_MS = 86_400_000L

    private val intervalDays = mapOf(
        1 to 1L,
        2 to 3L,
        3 to 7L,
        4 to 14L,
        5 to 30L
    )

    data class CardState(
        val cardId: String,
        val box: Int = MIN_BOX,
        val nextDueMs: Long = 0L,
        val reviews: Int = 0
    )

    fun intervalMs(box: Int): Long = (intervalDays[box.coerceIn(MIN_BOX, MAX_BOX)] ?: 1L) * DAY_MS

    fun review(card: CardState, correct: Boolean, nowMs: Long): CardState {
        val safeNow = nowMs.coerceAtLeast(0L)
        val currentBox = card.box.coerceIn(MIN_BOX, MAX_BOX)
        val nextBox = if (correct) (currentBox + 1).coerceAtMost(MAX_BOX) else MIN_BOX
        return card.copy(
            box = nextBox,
            nextDueMs = safeNow + intervalMs(nextBox),
            reviews = (card.reviews.coerceAtLeast(0)) + 1
        )
    }

    fun dueCards(cards: List<CardState>, nowMs: Long, limit: Int = 20): List<CardState> {
        val safeLimit = limit.coerceIn(0, 500)
        if (safeLimit == 0) return emptyList()
        return cards
            .filter { it.nextDueMs <= nowMs }
            .sortedWith(compareBy<CardState> { it.box.coerceIn(MIN_BOX, MAX_BOX) }.thenBy { it.nextDueMs })
            .take(safeLimit)
    }
}
