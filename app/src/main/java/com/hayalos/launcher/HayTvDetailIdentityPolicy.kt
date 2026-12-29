package com.hayalos.launcher

import java.text.Normalizer
import java.util.Locale

/** Evidence tiers, never a license, stream identity or episode match. */
internal object HayTvDetailIdentityPolicy {
    enum class Match(val label: String, val limit: Int) {
        IMDB("IMDb kimliği eşleşiyor", 48),
        TITLE_YEAR("Başlık ve yıl eşleşiyor • kontrol et", 24),
        TITLE_ONLY("Yalnız ad eşleşiyor • kontrol et", 12)
    }
    private val exactId = Regex("tt[0-9]{5,12}")
    private val imdbUrl = Regex("""https://(?:www\.)?imdb\.com/title/(tt[0-9]{5,12})/?""")
    private val exactYear = Regex("(?:18|19|20)[0-9]{2}")
    private val trailingYear = Regex("""\s*\((?:18|19|20)[0-9]{2}\)\s*$""")
    fun identity(value: String): String? {
        val s = value.trim()
        if (s.length > 100) return null
        return s.takeIf(exactId::matches) ?: imdbUrl.matchEntire(s)?.groupValues?.get(1)
    }
    private fun year(value: String): String? = value.trim().takeIf(exactYear::matches)
    private fun title(value: String): String? {
        if (value.length > 300) return null
        return Normalizer.normalize(value.trim().replace(trailingYear, "")
            .lowercase(Locale.ROOT).replace('ı', 'i'), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]+"), " ").trim()
            .takeIf { it.length >= 3 }
    }
    class Query(val kind: String, titles: List<String>, releaseYear: String, imdb: String) {
        private val names = titles.take(6).mapNotNull(::title).toSet()
        private val wantedYear = year(releaseYear)
        private val wantedId = identity(imdb)
        fun match(candidateKind: String, candidateTitle: String, candidateYear: String,
                  candidateImdb: String, itemId: String): Match? {
            if (kind != candidateKind || kind !in setOf("movie", "series", "live", "radio")) return null
            val otherYear = year(candidateYear)
            if (wantedYear != null && otherYear != null && wantedYear != otherYear) return null
            if (kind == "movie" || kind == "series") {
                val other = if (candidateImdb.isNotBlank()) identity(candidateImdb)
                            else itemId.takeIf(exactId::matches)
                if (wantedId != null && other != null)
                    return if (wantedId == other) Match.IMDB else null
            }
            val candidateName = title(candidateTitle) ?: return null
            if (candidateName !in names) return null
            return if ((kind == "movie" || kind == "series") && wantedYear != null && otherYear == wantedYear)
                Match.TITLE_YEAR else Match.TITLE_ONLY
        }
    }
}
