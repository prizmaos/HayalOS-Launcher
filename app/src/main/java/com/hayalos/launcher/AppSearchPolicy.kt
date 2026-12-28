package com.hayalos.launcher

import java.text.Normalizer
import java.util.Locale

/** Local search only. The caller supplies its already authorized/visible app list. */
internal object AppSearchPolicy {
    private val marks = Regex("\\p{M}+")
    private val whitespace = Regex("\\s+")
    private fun fold(value: String): String =
        Normalizer.normalize(value.lowercase(Locale.ROOT).replace('ı', 'i'), Normalizer.Form.NFD)
            .replace(marks, "")

    /** Smaller score means closer match; null means at least one query term is absent. */
    fun matchScore(label: String, packageName: String, category: String, rawQuery: String, originalLabel: String = label): Int? {
        val trimmed = rawQuery.trim().take(100)
        if (trimmed.isEmpty()) return 0
        val q = fold(trimmed)
        if (q.isBlank()) return null
        val name = fold(label)
        val original = fold(originalLabel)
        val pkg = fold(packageName)
        val kind = fold(category)
        val terms = q.split(whitespace).filter { it.isNotEmpty() }
        fun nameContains(term: String): Boolean = name.contains(term) || original.contains(term)
        if (!terms.all { nameContains(it) || pkg.contains(it) || kind.contains(it) }) return null
        return when {
            name == q || original == q -> 0
            name.startsWith(q) || original.startsWith(q) -> 1
            nameContains(q) -> 2
            terms.all(::nameContains) -> 3
            pkg == q || pkg.contains(q) -> 4
            terms.all { nameContains(it) || pkg.contains(it) } -> 5
            else -> 6
        }
    }

    /** Preserve the selected sort for blank searches and use its order to settle equal matches. */
    fun <T> rankVisible(visible: List<T>, rawQuery: String, score: (T) -> Int?): List<T> =
        if (rawQuery.isBlank()) visible else visible.mapNotNull { app -> score(app)?.let { app to it } }
            .sortedBy { it.second }
            .map { it.first }

    /** Provider grouping follows the installed identity, never a mutable launcher display name. */
    fun providerMatches(packageName: String, originalLabel: String, names: List<String>): Boolean {
        val identity = fold(packageName) + " " + fold(originalLabel)
        return names.map(::fold).any { it.isNotBlank() && identity.contains(it) }
    }
}
