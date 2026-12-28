package com.hayalos.launcher

import android.content.Context
import org.json.JSONArray

/** Stores recent clamped per-page reading durations (seconds) to estimate remaining reading time. */
internal object HayBookReadingPaceStore {
    private const val MAX_SAMPLES = 30

    private fun prefName(profile: String): String? = when (profile) {
        "MAIN" -> "haybook_pace_v1"
        "CHILD" -> "haybook_pace_child_v1"
        else -> null
    }

    private fun prefs(ctx: Context, profile: String) =
        prefName(profile)?.let { ctx.getSharedPreferences(it, Context.MODE_PRIVATE) }

    fun samples(ctx: Context, bookId: String): List<Long> {
        if (bookId.isBlank()) return emptyList()
        val profile = AdvancedPrefs.get(ctx).profile.name
        val p = prefs(ctx, profile) ?: return emptyList()
        val raw = p.getString(bookId, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val value = arr.optLong(idx, -1L)
                value.takeIf { it in HayBookReadingPacePolicy.MIN_SECONDS_PER_PAGE..HayBookReadingPacePolicy.MAX_SECONDS_PER_PAGE }
            }
        }.getOrDefault(emptyList())
    }

    fun record(ctx: Context, bookId: String, durationSeconds: Long): Boolean {
        if (bookId.isBlank() || durationSeconds !in HayBookReadingPacePolicy.MIN_SECONDS_PER_PAGE..HayBookReadingPacePolicy.MAX_SECONDS_PER_PAGE) {
            return false
        }
        val profile = AdvancedPrefs.get(ctx).profile.name
        val p = prefs(ctx, profile) ?: return false
        val next = (samples(ctx, bookId) + durationSeconds).takeLast(MAX_SAMPLES)
        val arr = JSONArray()
        next.forEach { arr.put(it) }
        return p.edit().putString(bookId, arr.toString()).commit()
    }

    fun etaLabel(ctx: Context, bookId: String, currentPage: Int, totalPages: Int): String? {
        val minutes = HayBookReadingPacePolicy.remainingMinutes(currentPage, totalPages, samples(ctx, bookId))
        return HayBookReadingPacePolicy.formatEtaTurkish(minutes)
    }
}
