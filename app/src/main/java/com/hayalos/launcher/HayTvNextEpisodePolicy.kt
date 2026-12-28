package com.hayalos.launcher

/** A countdown binds an actual next episode to one source, series, playback and profile.
 * No URL, account credentials, or persistent selection is stored by the offer. */
internal object HayTvNextEpisodePolicy {
    val delayChoices = listOf(5, 10, 15, 20)
    const val DEFAULT_SECONDS = 10
    fun normalizedDelay(seconds: Int): Int = seconds.takeIf { it in delayChoices } ?: DEFAULT_SECONDS
    fun nextDelay(seconds: Int): Int = delayChoices[(delayChoices.indexOf(normalizedDelay(seconds)) + 1) % delayChoices.size]

    fun seriesIdentity(itemId: String, explicit: String): String =
        explicit.ifBlank { itemId.substringAfter("stremio:series:", "").ifBlank { itemId } }

    data class Ref(val source: String, val series: String, val item: String) {
        val valid: Boolean get() = source.isNotBlank() && series.isNotBlank() && item.isNotBlank()
        val key: String get() = "$source|$item"
    }
    data class Offer(val ended: Ref, val next: Ref, val generation: Int, val profile: String, val deadline: Long)

    private fun next(ended: Ref, ordered: List<Ref>, blocked: Set<String>): Ref? {
        if (!ended.valid) return null
        val series = ordered.filter { it.valid && it.source == ended.source && it.series == ended.series }
        if (series.map { it.item }.distinct().size != series.size) return null
        val index = series.indexOf(ended)
        if (index < 0) return null
        return series.getOrNull(index + 1)?.takeUnless { it.key in blocked }
    }

    fun offer(ended: Ref, ordered: List<Ref>, generation: Int, profile: String, now: Long, seconds: Int, blocked: Set<String>): Offer? {
        if (profile.isBlank() || now < 0L || now > Long.MAX_VALUE - 20_000L) return null
        val target = next(ended, ordered, blocked) ?: return null
        return Offer(ended, target, generation, profile, now + normalizedDelay(seconds) * 1000L)
    }

    fun resolve(offer: Offer, current: Ref?, ordered: List<Ref>, generation: Int, profile: String,
                endedPlayback: Boolean, available: Boolean, blocked: Set<String>): Ref? {
        if (!endedPlayback || !available || current != offer.ended || generation != offer.generation || profile != offer.profile) return null
        return next(offer.ended, ordered, blocked)?.takeIf { it == offer.next }
    }

    fun remaining(offer: Offer, now: Long): Int {
        if (now < 0 || now > offer.deadline) return 0
        return ((offer.deadline - now).coerceAtMost(20_000L) + 999L).div(1000L).toInt()
    }
}
