package com.hayalos.launcher

internal data class HayExamTopicItem(val group: String, val section: String, val correct: Int)

internal data class HayExamTopicResult(
    val group: String,
    val section: String,
    val total: Int,
    val correct: Int,
    val wrong: Int,
    val blank: Int,
    val missed: List<Int>,
) {
    /** Jump through original session indices, wrapping after the last missed item. */
    fun nextMissed(index: Int): Int? = missed.firstOrNull { it > index } ?: missed.firstOrNull()
}

internal object HayExamTopicMap {
    fun summarize(items: List<HayExamTopicItem>, answers: List<Int>): List<HayExamTopicResult> {
        val groups = items.indices.groupBy { i ->
            items[i].group.trim().ifBlank { "Genel" } to items[i].section.trim().ifBlank { "Genel" }
        }
        return groups.map { (key, indices) ->
            val correct = indices.count { answers.getOrNull(it) == items[it].correct }
            val blank = indices.count { (answers.getOrNull(it) ?: -1) < 0 }
            val missed = indices.filter { answers.getOrNull(it) != items[it].correct }
            HayExamTopicResult(key.first, key.second, indices.size, correct, indices.size-correct-blank, blank, missed)
        }.sortedWith(compareByDescending<HayExamTopicResult> { it.missed.size }.thenBy { it.group }.thenBy { it.section })
    }
}
