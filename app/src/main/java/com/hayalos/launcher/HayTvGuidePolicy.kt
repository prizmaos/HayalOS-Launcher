package com.hayalos.launcher

import java.security.MessageDigest

internal enum class HayTvGuideStatus(val label: String) {
    ALL("Tümü"), LIVE("Şimdi"), UPCOMING("Yaklaşan"), PAST("Geçmiş")
}

/** Pure policies for guide reminders and scoped favorites. Never carries stream credentials. */
internal object HayTvGuidePolicy {
    fun matchesStatus(start: Long, end: Long, now: Long, status: HayTvGuideStatus): Boolean {
        if (end <= start) return false
        return when (status) {
            HayTvGuideStatus.ALL -> true
            HayTvGuideStatus.LIVE -> start <= now && now < end
            HayTvGuideStatus.UPCOMING -> start > now
            HayTvGuideStatus.PAST -> end <= now
        }
    }

    private fun genreKey(value: String) = value.trim().take(100).lowercase(java.util.Locale.ROOT)
    fun matchesGenre(category: String, selected: String): Boolean =
        selected.isBlank() || genreKey(category) == genreKey(selected)

    fun genres(categories: List<String>): List<String> = categories.asSequence()
        .map { it.trim().take(100) }.filter { it.isNotBlank() }
        .distinctBy(::genreKey).sortedWith(compareBy { genreKey(it) }).take(30).toList()

    fun dayKey(now: Long, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): String =
        java.util.Calendar.getInstance(zone).apply { timeInMillis = now }.let {
            "${zone.id}:${it.get(java.util.Calendar.YEAR)}:${it.get(java.util.Calendar.DAY_OF_YEAR)}"
        }

    val reminderLeads = listOf(0, 5, 15, 30)

    fun profileKey(base: String, profile: String): String? = when (profile) {
        "MAIN" -> base // Existing users retain their legacy favorites.
        "CHILD" -> "$base.child"
        else -> null // Guest preferences never persist.
    }

    fun reminderId(sourceId: String, itemId: String, start: Long): String {
        val identity = "${sourceId.length}:$sourceId${itemId.length}:$itemId:$start"
        return MessageDigest.getInstance("SHA-256").digest(identity.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }

    fun reminderAt(start: Long, end: Long, now: Long, leadMinutes: Int): Long? {
        if (now < 0 || start <= now || end <= start || start - now > 8 * 86_400_000L ||
            end - start > 86_400_000L || leadMinutes !in reminderLeads) return null
        return (start - leadMinutes * 60_000L).coerceAtLeast(now)
    }

    fun canDeliver(profile: String, allowed: Boolean, locked: Boolean, at: Long, end: Long, now: Long) =
        profile == "MAIN" && allowed && !locked && now >= at && now < end

    fun orderFavoriteKeys(keys: List<String>, order: List<String>): List<String> {
        val rank = order.withIndex().associate { it.value to it.index }
        return keys.distinct().sortedBy { rank[it] ?: Int.MAX_VALUE }
    }
}
