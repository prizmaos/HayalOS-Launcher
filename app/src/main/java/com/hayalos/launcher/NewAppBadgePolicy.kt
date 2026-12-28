package com.hayalos.launcher

import java.security.MessageDigest

/** Exact package-install identity. Updates do not reset a seen badge; reinstall can. */
object NewAppBadgePolicy {
    const val WINDOW_MS = 7L * 24 * 60 * 60 * 1000
    const val MAX_SEEN = 256

    fun key(packageName: String, installed: Long): String? {
        if (packageName.isBlank() || installed <= 0) return null
        val digest = MessageDigest.getInstance("SHA-256").digest(packageName.toByteArray(Charsets.UTF_8))
        return "$installed:${digest.joinToString("") { "%02x".format(it.toInt() and 255) }}"
    }

    fun recent(installed: Long, now: Long): Boolean = installed > 0 && installed <= now && now - installed < WINDOW_MS

    fun visible(packageName: String, installed: Long, now: Long, seen: Set<String>): Boolean =
        recent(installed, now) && key(packageName, installed)?.let { it !in seen } == true

    fun prune(seen: Set<String>, installedKeys: Set<String>, now: Long): Set<String> = seen.asSequence()
        .filter { it in installedKeys && recent(it.substringBefore(':').toLongOrNull() ?: 0L, now) }
        .sortedWith(compareByDescending<String> { it.substringBefore(':').toLongOrNull() ?: 0L }.thenBy { it })
        .take(MAX_SEEN).toSet()
}
