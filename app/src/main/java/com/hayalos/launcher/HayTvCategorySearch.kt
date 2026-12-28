package com.hayalos.launcher

/** Local category lookup. The caller supplies only the already-visible catalog keys and titles. */
internal object HayTvCategorySearch {
    fun keys(visible: List<Pair<String, String>>, query: String): List<String> {
        val search = HayTvSearchQuery(query.trim().take(100))
        return visible.asSequence()
            .filter { (key, title) -> search.matches(key, title) }
            .map { it.first }.distinct().toList()
    }
}
