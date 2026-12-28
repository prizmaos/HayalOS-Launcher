package com.hayalos.launcher

import java.text.Normalizer
import java.util.Locale

/** Local vocabulary/flashcard rules: user-authored explanations, no dictionary or AI requests. */
internal object HayBookWordbookPolicy {
    const val MAX_CARDS = 256
    const val MAX_TERM = 80
    const val MAX_MEANING = 240
    const val MAX_REVIEW_COUNT = 100_000
    const val MAX_TIME = 253402300799999L
    const val DAY = 86_400_000L
    const val AGAIN = 600_000L
    val intervals = listOf(1L, 3L, 7L, 14L, 30L, 60L)
    private val idPattern = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
    private val wordPattern = Regex("\\p{L}[\\p{L}\\p{M}]*")
    private val marks = Regex("\\p{M}+")
    enum class Grade { AGAIN, HARD, KNOWN }

    data class Card(
        val id: String, val term: String, val meaning: String,
        val stage: Int, val dueAt: Long, val reviews: Int, val lastReviewedAt: Long
    ) {
        fun valid(): Boolean = idPattern.matches(id) && term.length in 1..MAX_TERM && term == clean(term) &&
            meaning.length <= MAX_MEANING && meaning == clean(meaning) &&
            term.none(Char::isISOControl) && meaning.none(Char::isISOControl) &&
            stage in intervals.indices && dueAt in 1..MAX_TIME &&
            reviews in 0..MAX_REVIEW_COUNT && lastReviewedAt in 0..dueAt &&
            (if (reviews == 0) lastReviewedAt == 0L && stage == 0 else lastReviewedAt > 0)
    }

    private fun clean(text: String) = Normalizer.normalize(text.trim(), Normalizer.Form.NFC)
    private fun identity(text: String) = clean(text).lowercase(Locale.ROOT)
    private fun searchKey(text: String) = Normalizer.normalize(
        text.lowercase(Locale.ROOT).replace('ı', 'i'), Normalizer.Form.NFD
    ).replace(marks, "")

    /** Only one user-selectable word at a time is saved; never cache the page or its identity. */
    fun candidates(page: String): List<String> = wordPattern.findAll(page.take(24_000))
        .map { it.value }.filter { it.length in 2..40 }.distinctBy(::identity).take(120).toList()

    fun create(id: String, term: String, meaning: String, now: Long): Card? =
        Card(id, clean(term), clean(meaning), 0, now, 0, 0).takeIf { it.valid() }

    fun canAdd(cards: List<Card>, next: Card): Boolean = next.valid() && cards.size < MAX_CARDS &&
        cards.none { it.id == next.id || identity(it.term) == identity(next.term) }

    fun matches(card: Card, query: String): Boolean {
        if (query.isBlank()) return true
        val search = searchKey(card.term + " " + card.meaning)
        return searchKey(query.take(80).trim()).split(Regex("\\s+")).all { it in search }
    }

    fun due(cards: List<Card>, now: Long): List<Card> =
        cards.filter { it.valid() && it.meaning.isNotBlank() && it.dueAt <= now && it.lastReviewedAt <= now }
            .sortedWith(compareBy<Card> { it.dueAt }.thenBy { it.id })

    fun review(card: Card, grade: Grade, now: Long): Card? {
        if (!card.valid() || card.meaning.isBlank() || card.dueAt > now || card.lastReviewedAt > now ||
            now !in 1..MAX_TIME || card.reviews >= MAX_REVIEW_COUNT) return null
        val (stage, wait) = when (grade) {
            Grade.AGAIN -> 0 to AGAIN
            Grade.HARD -> (card.stage - 1).coerceAtLeast(0) to DAY
            Grade.KNOWN -> (card.stage + 1).coerceAtMost(intervals.lastIndex) to (intervals[card.stage] * DAY)
        }
        if (now > MAX_TIME - wait) return null
        return card.copy(stage = stage, dueAt = now + wait, reviews = card.reviews + 1, lastReviewedAt = now)
            .takeIf { it.valid() }
    }
}
