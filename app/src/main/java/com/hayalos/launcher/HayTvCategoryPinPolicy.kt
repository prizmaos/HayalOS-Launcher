package com.hayalos.launcher

import java.security.MessageDigest

/** Bounded local preferences, never raw provider/category names or stream information. */
internal object HayTvCategoryPinPolicy {
    const val LIMIT = 8
    private val modes = setOf("live", "radio", "movie", "series")
    private val reserved = setOf("Tümü", "Favori TV", "Favori Radyo", "Favoriler")
    private val token = Regex("(live|radio|movie|series):[0-9a-f]{64}")

    private fun key(mode: String, category: String): String? {
        if (mode !in modes || category.isBlank() || category in reserved) return null
        val digest = MessageDigest.getInstance("SHA-256").digest(category.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "$mode:$digest"
    }

    private fun parse(encoded: String): List<String> {
        if (encoded.length > 8192) return emptyList()
        val entries = encoded.split(',').filter { token.matches(it) }.distinct()
        return modes.flatMap { mode -> entries.filter { it.startsWith("$mode:") }.takeLast(LIMIT) }
    }

    fun canPin(mode: String, category: String, inSeries: Boolean = false): Boolean =
        !inSeries && key(mode, category) != null

    fun isPinned(encoded: String, mode: String, category: String): Boolean =
        key(mode, category)?.let { it in parse(encoded) } ?: false

    fun toggle(encoded: String, mode: String, category: String): String {
        val target = key(mode, category) ?: return encoded
        val pins = parse(encoded)
        val next = if (target in pins) pins - target else {
            val sameMode = pins.filter { it.startsWith("$mode:") }
            (pins - sameMode.toSet()) + (sameMode + target).takeLast(LIMIT)
        }
        return next.joinToString(",")
    }

    fun order(visible: List<String>, encoded: String, mode: String, inSeries: Boolean = false): List<String> {
        if (inSeries || mode !in modes) return visible
        val pinned = parse(encoded).filter { it.startsWith("$mode:") }
        if (pinned.isEmpty()) return visible
        val rank = pinned.withIndex().associate { it.value to it.index }
        val visibleRanks = visible.associateWith { rank[key(mode, it)] }
        return visible.sortedWith(compareBy<String> {
            when {
                it in reserved -> 0
                visibleRanks[it] != null -> 1
                else -> 2
            }
        }.thenBy { visibleRanks[it] ?: Int.MAX_VALUE })
    }
}
