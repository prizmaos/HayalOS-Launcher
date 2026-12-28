package com.hayalos.launcher

import java.security.MessageDigest

/**
 * Privacy-safe notification read-state sync contract (NB07).
 * Only SHA-256 key hashes, read booleans, and UTC epoch timestamps leave the listener;
 * notification titles, bodies, package names, and raw keys are never serialized.
 */
internal object NotificationReadSyncPolicy {
    const val MAX_ENTRIES = 200
    const val MAX_PAYLOAD_BYTES = 32 * 1024

    data class Entry(
        val keyHash: String,
        val read: Boolean,
        val updatedAt: Long
    )

    private val hex64 = Regex("^[0-9a-f]{64}$")

    fun hashKey(rawKey: String): String {
        val clean = rawKey.trim()
        if (clean.isEmpty()) return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(clean.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (b in digest) {
                val v = b.toInt() and 0xFF
                append("0123456789abcdef"[v ushr 4])
                append("0123456789abcdef"[v and 0x0F])
            }
        }
    }

    fun isValidEntry(entry: Entry): Boolean =
        entry.keyHash.matches(hex64) && entry.updatedAt > 0L

    /**
     * Deterministic last-write-wins merge keyed by SHA-256 key hash.
     * On exact timestamp ties, read=true wins so a read notice never spuriously reappears.
     */
    fun merge(
        local: Collection<Entry>,
        remote: Collection<Entry>,
        maxEntries: Int = MAX_ENTRIES
    ): List<Entry> {
        val best = linkedMapOf<String, Entry>()
        for (item in local.asSequence() + remote.asSequence()) {
            if (!isValidEntry(item)) continue
            val existing = best[item.keyHash]
            if (existing == null ||
                item.updatedAt > existing.updatedAt ||
                (item.updatedAt == existing.updatedAt && item.read && !existing.read)
            ) {
                best[item.keyHash] = item
            }
        }
        return best.values
            .sortedWith(compareByDescending<Entry> { it.updatedAt }.thenBy { it.keyHash })
            .take(maxEntries.coerceIn(1, MAX_ENTRIES))
    }

    /**
     * Applies merged sync entries onto currently active raw keys without touching
     * keys that have no matching sync entry.
     */
    fun applyToReadKeys(
        activeKeys: Collection<String>,
        currentReadKeys: Set<String>,
        merged: Collection<Entry>
    ): Set<String> {
        val byHash = merged.filter(::isValidEntry).associateBy { it.keyHash }
        val next = currentReadKeys.toMutableSet()
        for (rawKey in activeKeys) {
            val hash = hashKey(rawKey)
            val entry = byHash[hash] ?: continue
            if (entry.read) next.add(rawKey) else next.remove(rawKey)
        }
        return next
    }

    /** Strict pipe-delimited wire encoding (hash|1/0|epochMs) so zero Android org.json stubs are needed. */
    fun encode(entries: Collection<Entry>, maxEntries: Int = MAX_ENTRIES): String {
        val safe = entries.asSequence()
            .filter(::isValidEntry)
            .sortedWith(compareByDescending<Entry> { it.updatedAt }.thenBy { it.keyHash })
            .distinctBy { it.keyHash }
            .take(maxEntries.coerceIn(1, MAX_ENTRIES))
            .map { "${it.keyHash}|${if (it.read) 1 else 0}|${it.updatedAt}" }
            .toList()
        return safe.joinToString("\n")
    }

    fun decode(payload: String, maxEntries: Int = MAX_ENTRIES): List<Entry>? {
        if (payload.toByteArray(Charsets.UTF_8).size > MAX_PAYLOAD_BYTES) return null
        if (payload.isBlank()) return emptyList()
        val parsed = ArrayList<Entry>()
        for (line in payload.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val parts = trimmed.split('|')
            if (parts.size != 3) return null
            val hash = parts[0]
            if (!hash.matches(hex64)) return null
            val read = when (parts[1]) {
                "1" -> true
                "0" -> false
                else -> return null
            }
            val updatedAt = parts[2].toLongOrNull() ?: return null
            if (updatedAt <= 0L) return null
            parsed.add(Entry(hash, read, updatedAt))
            if (parsed.size > maxEntries.coerceIn(1, MAX_ENTRIES)) break
        }
        return merge(parsed, emptyList(), maxEntries)
    }
}
