package com.hayalos.launcher

import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs

/** Local film/episode time marks. No provider address, token, title, or source ID is stored. */
internal object HayTvSceneBookmarkPolicy {
    const val MAX_PER_CONTENT = 24
    const val MAX_TOTAL = 256
    const val MAX_NOTE = 80
    const val MAX_DURATION = 7L * 24 * 60 * 60 * 1000
    private val KEY = Regex("[0-9a-f]{64}")

    /** In-memory only: the actual prepared MediaItem tag prevents stale drafts and seeks. */
    data class Scope(val mediaKey: String, val playbackToken: Any)
    data class Playback(val scope: Scope, val positionMs: Long, val durationMs: Long) {
        fun valid() = KEY.matches(scope.mediaKey) && durationMs in 1..MAX_DURATION &&
            positionMs in 0..durationMs
    }
    data class Bookmark(val mediaKey: String, val positionMs: Long, val durationMs: Long, val note: String) {
        fun valid() = KEY.matches(mediaKey) && durationMs in 1..MAX_DURATION &&
            positionMs in 0 until durationMs && note.length <= MAX_NOTE &&
            note == note.trim() && note.none(Char::isISOControl)
    }

    fun mediaKey(sourceId: String, itemId: String, kind: String): String? {
        if (kind !in setOf("movie", "episode") || sourceId.isBlank() || itemId.isBlank() ||
            sourceId in setOf("external-share", "haytv-recording",HAYTV_LOCAL_SAF_SOURCE)) return null
        val material = "${sourceId.length}:$sourceId${itemId.length}:$itemId${kind.length}:$kind"
        return MessageDigest.getInstance("SHA-256").digest(material.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(Locale.ROOT, it.toInt() and 255) }
    }

    fun create(captured: Playback, current: Playback, note: String): Bookmark? {
        if (!captured.valid() || !current.valid() || captured.scope != current.scope ||
            !durationMatches(captured.durationMs, current.durationMs) ||
            captured.positionMs >= current.durationMs) return null
        return Bookmark(captured.scope.mediaKey, captured.positionMs, captured.durationMs, note.trim())
            .takeIf { it.valid() }
    }

    fun canAdd(existing: List<Bookmark>, next: Bookmark): Boolean =
        next.valid() && existing.size < MAX_TOTAL &&
            existing.count { it.mediaKey == next.mediaKey } < MAX_PER_CONTENT &&
            existing.none { it.mediaKey == next.mediaKey && abs(it.positionMs - next.positionMs) < 1000 }

    fun canJump(mark: Bookmark, playback: Playback): Boolean =
        mark.valid() && playback.valid() && mark.mediaKey == playback.scope.mediaKey &&
            mark.positionMs < playback.durationMs && durationMatches(mark.durationMs, playback.durationMs)

    // A markedly changed edition/timeline is not trusted just because its catalog ID is unchanged.
    private fun durationMatches(saved: Long, actual: Long): Boolean =
        abs(saved - actual) <= (saved / 100).coerceIn(2_000L, 10_000L)

    fun timestamp(ms: Long): String {
        val seconds = ms.coerceAtLeast(0L) / 1000
        return "%02d:%02d:%02d".format(Locale.ROOT, seconds / 3600, seconds / 60 % 60, seconds % 60)
    }
}
