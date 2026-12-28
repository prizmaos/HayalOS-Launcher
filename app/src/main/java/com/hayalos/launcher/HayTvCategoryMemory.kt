package com.hayalos.launcher

/**
 * In-memory, four-mode catalog memory. No source URL, account data or preference
 * values are written. Only explicit choices are saved; season picks never replace
 * a series catalog choice. The caller supplies current visibility and availability.
 */
internal class HayTvCategoryMemory {
    private val modes = setOf("live", "radio", "movie", "series")
    private val last = mutableMapOf<String, String>()

    fun select(mode: String, category: String, enabled: Boolean, inSeries: Boolean) {
        if (enabled && !inSeries && mode in modes && category.isNotBlank() && category.length <= 256) {
            last[mode] = category
        }
    }

    fun restore(mode: String, enabled: Boolean, hidden: Set<String>, available: (String) -> Boolean): String? {
        if (!enabled || mode !in modes) return null
        val target = last[mode] ?: return null
        if (target != "Tümü" && target in hidden) return null
        return target.takeIf(available)
    }

    fun clear() = last.clear()
}
