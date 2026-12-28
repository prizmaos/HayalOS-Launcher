package com.hayalos.launcher

import java.text.Normalizer
import java.util.Locale

/** A bounded, local search of visible metadata. Never accept stream URLs or credentials. */
internal class HayTvSearchQuery(raw: String) {
    companion object {
        private val marks = Regex("\\p{M}+")
        private val whitespace = Regex("\\s+")
        private val seasonPattern = Regex("(?:^|\\s)(?:sezon|season)\\s+(\\d+)(?=\\s|$)")
        private val episodePattern = Regex("(?:^|\\s)(?:bolum|episode)\\s+(\\d+)(?=\\s|$)")
        private fun fold(value: String): String =
            Normalizer.normalize(value.take(8192).lowercase(Locale.ROOT).replace('ı','i'), Normalizer.Form.NFD)
                .replace(marks, "")
    }

    private val blank = raw.isBlank()
    private val query = fold(raw.trim().take(100))
    private val terms = query.split(whitespace).filter { it.isNotEmpty() }
    private val seasons = seasonPattern.findAll(query).map { it.groupValues[1].toIntOrNull() }.toList()
    private val episodes = episodePattern.findAll(query).map { it.groupValues[1].toIntOrNull() }.toList()
    private val remaining = episodePattern.replace(seasonPattern.replace(query, " "), " ")
        .split(whitespace).filter { it.isNotEmpty() }

    private fun containsAll(wanted: List<String>, fields: Array<out String>): Boolean {
        if (wanted.isEmpty()) return true
        val normalized = fields.filter { it.isNotBlank() }.map(::fold)
        return wanted.all { term -> normalized.any { it.contains(term) } }
    }

    fun matches(vararg fields: String): Boolean =
        blank || terms.isNotEmpty() && containsAll(terms, fields)

    fun entry(kind: String, name: String, group: String, genre: String, description: String,
              year: String, cast: String, director: String, season: Int?, episode: Int?): Boolean {
        if (blank) return true
        if (terms.isEmpty()) return false
        if (kind != "movie" && kind != "series" && kind != "episode") return matches(name, group, genre, description)
        if (kind == "movie") return matches(name, group, genre, description, year, cast, director)
        if (seasons.any { it != season || season == null }) return false
        if (episodes.any { it != episode || episode == null }) return false
        val seasonCode = season?.takeIf { it >= 0 }?.let { "s"+it.toString().padStart(2,'0') }.orEmpty()
        val episodeCode = episode?.takeIf { it > 0 }?.let { "e"+it.toString().padStart(2,'0') }.orEmpty()
        val compact = if (seasonCode.isNotEmpty() && episodeCode.isNotEmpty()) seasonCode+episodeCode else ""
        val shortCompact = if (compact.isNotBlank()) "s${season}e${episode}" else ""
        return containsAll(remaining, arrayOf(name, group, genre, description, year, cast, director,
            season?.let { "sezon $it season $it s$it $seasonCode" }.orEmpty(),
            episode?.let { "bölüm $it episode $it e$it $episodeCode" }.orEmpty(), compact, shortCompact))
    }
}
