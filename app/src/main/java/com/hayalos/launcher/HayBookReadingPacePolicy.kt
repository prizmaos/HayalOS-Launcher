package com.hayalos.launcher

import kotlin.math.roundToLong

/** Estimates remaining reading time from measured per-page durations without inventing data. */
internal object HayBookReadingPacePolicy {
    const val MIN_SECONDS_PER_PAGE = 10L
    const val MAX_SECONDS_PER_PAGE = 600L
    const val MIN_SAMPLES = 2

    fun averageSecondsPerPage(samplesSeconds: List<Long>): Long? {
        val valid = samplesSeconds.filter { it in MIN_SECONDS_PER_PAGE..MAX_SECONDS_PER_PAGE }
        if (valid.size < MIN_SAMPLES) return null
        val sorted = valid.sorted()
        val mid = sorted.size / 2
        val median = if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2L
        return median.coerceIn(MIN_SECONDS_PER_PAGE, MAX_SECONDS_PER_PAGE)
    }

    fun remainingMinutes(currentPage: Int, totalPages: Int, samplesSeconds: List<Long>): Int? {
        if (totalPages <= 0 || currentPage < 0 || currentPage >= totalPages) return null
        val perPage = averageSecondsPerPage(samplesSeconds) ?: return null
        val pagesLeft = totalPages - currentPage
        val totalSeconds = pagesLeft.toLong() * perPage
        return (totalSeconds / 60.0).roundToLong().coerceAtLeast(1L).toInt()
    }

    fun formatEtaTurkish(minutes: Int?): String? {
        val m = minutes ?: return null
        if (m < 1) return null
        val hours = m / 60
        val rem = m % 60
        return when {
            hours == 0 -> "~$m dk"
            rem == 0 -> "~$hours sa"
            else -> "~$hours sa $rem dk"
        }
    }
}
