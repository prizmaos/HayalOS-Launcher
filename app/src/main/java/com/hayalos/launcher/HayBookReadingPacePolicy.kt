package com.hayalos.launcher

import kotlin.math.roundToLong
import java.security.MessageDigest

/** Estimates remaining reading time from measured per-page durations without inventing data. */
internal object HayBookReadingPacePolicy {
    const val MIN_SECONDS_PER_PAGE = 10L
    const val MAX_SECONDS_PER_PAGE = 600L
    const val MIN_SAMPLES = 2
    const val MAX_SAMPLES = 12

    data class PageVisit(val key: String, val page: Int, val sinceMs: Long)

    fun profileKey(profile: String): String? = profile.takeIf { it == "MAIN" || it == "CHILD" }

    fun bookKey(profile: String, bookId: String): String? {
        val owner = profileKey(profile) ?: return null
        if (bookId.isBlank() || bookId.length > 256) return null
        val hash = MessageDigest.getInstance("SHA-256").digest(bookId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        return "pace.$owner.$hash"
    }

    fun start(key: String, page: Int, nowMs: Long, eligible: Boolean): PageVisit? =
        PageVisit(key, page, nowMs).takeIf { eligible && page >= 0 && nowMs >= 0 && key.matches(Regex("pace\\.(MAIN|CHILD)\\.[0-9a-f]{64}")) }

    /** Only a deliberately advanced, adjacent single text page; never a jump, spread or background interval. */
    fun sample(visit: PageVisit?, key: String, from: Int, to: Int, nowMs: Long, eligible: Boolean): Long? {
        if (!eligible || visit == null || visit.key != key || visit.page != from || from < 0 || to.toLong() != from.toLong() + 1L || visit.sinceMs < 0 || nowMs < visit.sinceMs) return null
        val elapsed = nowMs - visit.sinceMs
        if (elapsed !in MIN_SECONDS_PER_PAGE * 1000L..MAX_SECONDS_PER_PAGE * 1000L) return null
        return elapsed / 1000L
    }

    fun decode(raw: String?): List<Long>? {
        if (raw == null) return emptyList()
        if (raw.isEmpty() || raw.length > MAX_SAMPLES * 4) return null
        val parts = raw.split(',')
        if (parts.size !in 1..MAX_SAMPLES) return null
        val values = parts.map { it.toLongOrNull() ?: return null }
        return values.takeIf { values.all { it in MIN_SECONDS_PER_PAGE..MAX_SECONDS_PER_PAGE } && values.joinToString(",") == raw }
    }

    fun append(samples: List<Long>, seconds: Long): List<Long>? {
        if (samples.size > MAX_SAMPLES || samples.any { it !in MIN_SECONDS_PER_PAGE..MAX_SECONDS_PER_PAGE } || seconds !in MIN_SECONDS_PER_PAGE..MAX_SECONDS_PER_PAGE) return null
        return (samples + seconds).takeLast(MAX_SAMPLES)
    }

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
        return (totalSeconds / 60.0).roundToLong().coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()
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
