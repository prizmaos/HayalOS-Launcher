package com.hayalos.launcher

import java.util.Locale

/** Normalizes media age ratings without fabricating safe ratings when metadata is missing. */
internal object HayTvAgeRatingPolicy {
    data class AgeRating(
        val label: String,
        val minAge: Int?,
        val known: Boolean
    )

    val unknown = AgeRating(label = "Yaş bilgisi yok", minAge = null, known = false)

    fun normalize(raw: String?): AgeRating {
        val cleaned = raw.orEmpty()
            .trim()
            .replace(Regex("\\s+"), " ")
            .replace('İ', 'I')
            .replace('ı', 'I')
            .uppercase(Locale.ROOT)
        if (cleaned.isBlank() || cleaned in setOf("NR", "N/A", "UNKNOWN", "UNRATED", "NOT RATED", "-", "?")) {
            return unknown
        }
        return when (cleaned) {
            "G", "TV-G", "TV-Y", "U", "ALL", "0+", "GENEL", "GENEL IZLEYICI" ->
                AgeRating("Genel", 0, true)
            "6+" -> AgeRating("6+", 6, true)
            "7+", "TV-Y7", "TV-Y7-FV" -> AgeRating("7+", 7, true)
            "PG", "TV-PG" -> AgeRating("PG (7+)", 7, true)
            "12+", "12A", "12" -> AgeRating("12+", 12, true)
            "PG-13", "13+" -> AgeRating("13+", 13, true)
            "TV-14", "14+" -> AgeRating("14+", 14, true)
            "15+" -> AgeRating("15+", 15, true)
            "16+" -> AgeRating("16+", 16, true)
            "R", "TV-MA", "NC-17", "18+", "X", "18" -> AgeRating("18+", 18, true)
            else -> {
                val explicitAge = Regex("^(\\d{1,2})\\+$").matchEntire(cleaned)?.groupValues?.get(1)?.toIntOrNull()
                if (explicitAge != null && explicitAge in 0..21) {
                    if (explicitAge == 0) AgeRating("Genel", 0, true)
                    else AgeRating("${explicitAge}+", explicitAge, true)
                } else {
                    unknown
                }
            }
        }
    }

    /** Child/restricted profile check: unrated content is blocked by default unless explicitly permitted. */
    fun allowForChild(raw: String?, maxAge: Int, allowUnrated: Boolean = false): Boolean {
        val rating = normalize(raw)
        if (!rating.known || rating.minAge == null) return allowUnrated
        return rating.minAge <= maxAge.coerceIn(0, 18)
    }

    /** Picks the first known age rating from candidate metadata tags, otherwise returns unknown. */
    fun firstKnown(candidates: Iterable<String?>): AgeRating {
        for (candidate in candidates) {
            val normalized = normalize(candidate)
            if (normalized.known) return normalized
        }
        return unknown
    }
}
