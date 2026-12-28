package com.hayalos.launcher

import java.util.Locale

/** Shift only standard SRT cues. The input is a user-selected local file, never the media stream. */
internal object HayTvSrtOffsetPolicy {
    const val MAX_BYTES = 1_048_576
    const val MAX_CUES = 10_000
    const val MAX_OFFSET_MS = 5_000
    private const val MAX_TIME = 359_999_999L
    private val timeLine = Regex("^([0-9]{2}):([0-5][0-9]):([0-5][0-9]),([0-9]{3})[ \\t]+-->[ \\t]+([0-9]{2}):([0-5][0-9]):([0-5][0-9]),([0-9]{3})[ \\t]*$")
    private fun time(group: List<String>, index: Int): Long =
        group[index].toLong() * 3_600_000L + group[index + 1].toLong() * 60_000L +
            group[index + 2].toLong() * 1_000L + group[index + 3].toLong()
    private fun stamp(ms: Long): String = String.format(
        Locale.ROOT, "%02d:%02d:%02d,%03d", ms / 3_600_000, ms / 60_000 % 60,
        ms / 1_000 % 60, ms % 1_000
    )

    /** Positive offsets delay captions; negative offsets advance them. Cues ending before zero are omitted. */
    fun shift(raw: String, offsetMs: Int): String? {
        if (raw.length > MAX_BYTES || offsetMs !in -MAX_OFFSET_MS..MAX_OFFSET_MS || offsetMs % 250 != 0) return null
        val text = raw.removePrefix("\uFEFF").replace("\r\n", "\n").trimEnd('\n')
        if (text.isBlank() || '\r' in text || '\u0000' in text) return null
        val blocks = text.split(Regex("\\n[ \\t]*\\n+"))
        if (blocks.size !in 1..MAX_CUES) return null
        val output = StringBuilder(text.length.coerceAtMost(MAX_BYTES))
        var retained = 0
        for (block in blocks) {
            val lines = block.lines()
            if (lines.size < 3 || !lines[0].trim().matches(Regex("[0-9]{1,9}"))) return null
            val groups = timeLine.matchEntire(lines[1])?.groupValues ?: return null
            val originalStart = time(groups, 1)
            val originalEnd = time(groups, 5)
            if (originalStart >= originalEnd || lines.drop(2).all { it.isBlank() }) return null
            val end = originalEnd + offsetMs
            if (end <= 0L) continue
            val start = (originalStart + offsetMs).coerceAtLeast(0L)
            if (start >= end || end > MAX_TIME) return null
            if (retained > 0) output.append('\n')
            output.append(++retained).append('\n')
                .append(stamp(start)).append(" --> ").append(stamp(end)).append('\n')
                .append(lines.drop(2).joinToString("\n")).append('\n')
            if (output.length > MAX_BYTES) return null
        }
        return output.toString().takeIf { retained > 0 }
    }
}
