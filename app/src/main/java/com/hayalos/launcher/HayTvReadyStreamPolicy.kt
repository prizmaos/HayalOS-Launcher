package com.hayalos.launcher

import java.net.URI
import java.security.MessageDigest
import java.util.Locale

/** Public catalogue links only; this is a transport check, never a rights decision. */
internal object HayTvReadyStreamPolicy {
    const val SUCCESS_TTL_MS = 7L * 24 * 60 * 60 * 1000
    const val FAILURE_TTL_MS = 15L * 60 * 1000

    fun isUsableUrl(raw: String): Boolean = runCatching {
        if (raw.length !in 1..2048 || raw.any { it.isWhitespace() || it.isISOControl() }) return false
        val uri = URI(raw)
        val host = uri.host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return false
        if (uri.scheme?.lowercase(Locale.ROOT) !in setOf("https", "http") ||
            uri.userInfo != null || uri.fragment != null || (uri.port != -1 && uri.port !in 1..65535) ||
            !host.matches(Regex("[a-z0-9.-]+\\.[a-z]{2,63}")) ||
            host.endsWith(".local") || host.endsWith(".internal") || host.endsWith(".localhost") ||
            host.endsWith(".lan") || host.endsWith(".test") || host.endsWith(".invalid") ||
            host.endsWith(".home") || host.endsWith(".onion") ||
            host == "localhost" || host == "localtest.me" || host.endsWith(".localtest.me")) return false
        val temporaryKeys = setOf("token", "access_token", "auth", "password", "signature", "sig", "expires", "key", "session", "sid", "listenerid")
        uri.rawQuery.orEmpty().split('&').none {
            val key = java.net.URLDecoder.decode(it.substringBefore('='), "UTF-8").trim().lowercase(Locale.ROOT)
            key in temporaryKeys
        }
    }.getOrDefault(false)

    fun clean(urls: List<String>): List<String> = urls.map(String::trim).filter(::isUsableUrl).distinct()

    private fun digest(text: String): String = MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    fun preferenceKey(entryKey: String) = "ready_stream_" + digest(entryKey)
    fun successRecord(url: String, now: Long) = "$now:" + digest(url)
    fun failureKey(entryKey: String) = "ready_stream_failed_" + digest(entryKey)

    // Preserve independent short cooldowns. A single legacy "timestamp:hash"
    // preference is a valid one-element list; no user data migration is needed.
    private const val MAX_FAILURES = 8
    private val recordPattern = Regex("^(\\d{1,19}):([a-f0-9]{64})$")
    private data class Failure(val at: Long, val hash: String) {
        fun encode() = "$at:$hash"
    }

    private fun recentFailures(raw: String?, now: Long): List<Failure> {
        if (now < 0 || raw.isNullOrEmpty() || raw.length > MAX_FAILURES * 85) return emptyList()
        return raw.split(';').mapNotNull { value ->
            val match = recordPattern.matchEntire(value) ?: return@mapNotNull null
            val at = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
            if (at > now || now - at > FAILURE_TTL_MS) null
            else Failure(at, match.groupValues[2])
        }.sortedByDescending { it.at }.distinctBy { it.hash }.take(MAX_FAILURES)
    }

    fun failureRecord(url: String, now: Long, existing: String? = null): String {
        val recent = recentFailures(existing, now)
        if (now < 0 || !isUsableUrl(url)) return recent.joinToString(";") { it.encode() }
        val next = Failure(now, digest(url))
        return (listOf(next) + recent.filterNot { it.hash == next.hash }).take(MAX_FAILURES)
            .joinToString(";") { it.encode() }
    }

    /** A recovered alternative does not prove that a different failed link recovered. */
    fun clearFailureForSuccess(existing: String?, url: String, now: Long): String? =
        recentFailures(existing, now).filterNot { it.hash == digest(url) }.joinToString(";") { it.encode() }.ifEmpty { null }

    /** TV success requires actual rendered video; radio can legitimately be audio-only. */
    fun renderedSuccess(isRadio: Boolean, firstFrameMs: Long, width: Int, height: Int): Boolean =
        isRadio || (firstFrameMs >= 0 && width > 0 && height > 0)

    /** Reuse only a still-present URL that actually played, and forget old observations. */
    fun order(urls: List<String>, success: String?, now: Long, failure: String? = null, preferCatalogOrder: Boolean = false): List<String> {
        val clean = clean(urls)
        val preferred = if (preferCatalogOrder || now < 0) null else success?.let { value ->
            val match = recordPattern.matchEntire(value)
            val at = match?.groupValues?.get(1)?.toLongOrNull()
            if (match == null || at == null || at > now || now - at > SUCCESS_TTL_MS) null
            else clean.firstOrNull { digest(it) == match.groupValues[2] }
        }
        val failed = recentFailures(failure, now).map { it.hash }.toSet()
        val ranked = listOfNotNull(preferred) + clean.filterNot { it == preferred }
        // An explicit high-quality preference tries the publisher-directory's
        // existing order first (a hint, not a measured resolution guarantee).
        // All recently failed URLs remain available, but every healthy candidate
        // is tried first, including when a different alternative recently played.
        val (deferred, healthy) = ranked.partition { digest(it) in failed }
        return healthy + deferred
    }
}
