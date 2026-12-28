package com.hayalos.launcher

import java.security.MessageDigest

internal data class SourceProbeCheck(val checkedAt: Long, val result: SourceProbeResult)

/** Local diagnostic history contains only time, TCP outcome and measured latency. */
internal object HayTvSourceProbeHistory {
    private const val MAX_CHECKS = 12
    private const val MAX_AGE = 30L * 86_400_000
    const val MAX_SOURCES = 128

    fun key(sourceId: String, type: String, address: String): String {
        val value = "${sourceId.length}:$sourceId${type.length}:$type$address"
        return MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
    }

    fun normalize(rows: List<SourceProbeCheck>, now: Long): List<SourceProbeCheck> =
        rows.filter { it.checkedAt > 0 && it.checkedAt <= now && now - it.checkedAt <= MAX_AGE &&
            ((it.result as? SourceProbeResult.Reachable)?.elapsedMs ?: 0L) >= 0 }
            .distinct().sortedByDescending { it.checkedAt }.take(MAX_CHECKS)

    fun encode(rows: List<SourceProbeCheck>): String = rows.joinToString("\n") { row ->
        when (val result = row.result) {
            is SourceProbeResult.Reachable -> "${row.checkedAt}:R:${result.elapsedMs}"
            SourceProbeResult.Unreachable -> "${row.checkedAt}:U"
            SourceProbeResult.NotApplicable -> "${row.checkedAt}:N"
        }
    }

    fun decode(raw: String, now: Long): List<SourceProbeCheck> {
        // SharedPreferences is private but malformed/old values must not crash or grow allocations.
        if (raw.length > 8192) return emptyList()
        val rows = raw.lineSequence().mapNotNull { line ->
            val parts = line.split(':')
            val time = parts.firstOrNull()?.toLongOrNull() ?: return@mapNotNull null
            val result = when (parts.getOrNull(1)) {
                "R" -> if (parts.size == 3) parts[2].toLongOrNull()?.takeIf { it >= 0 }
                    ?.let { SourceProbeResult.Reachable(it) } else null
                "U" -> SourceProbeResult.Unreachable.takeIf { parts.size == 2 }
                "N" -> SourceProbeResult.NotApplicable.takeIf { parts.size == 2 }
                else -> null
            } ?: return@mapNotNull null
            SourceProbeCheck(time, result)
        }.toList()
        return normalize(rows, now)
    }

    fun reachableCount(rows: List<SourceProbeCheck>): Int = rows.count { it.result is SourceProbeResult.Reachable }
    fun tcpAttemptCount(rows: List<SourceProbeCheck>): Int = rows.count { it.result != SourceProbeResult.NotApplicable }
}
