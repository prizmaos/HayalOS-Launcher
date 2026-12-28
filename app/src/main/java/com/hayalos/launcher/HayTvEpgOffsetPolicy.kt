package com.hayalos.launcher

import java.security.MessageDigest

/** Per-channel EPG display/real scheduling correction. Provider archive times stay immutable. */
internal object HayTvEpgOffsetPolicy {
    const val MAX_MINUTES = 12 * 60
    fun normalize(minutes: Int): Int = minutes.coerceIn(-MAX_MINUTES, MAX_MINUTES)

    fun key(sourceId: String, channelId: String): String {
        val identity = "${sourceId.length}:$sourceId${channelId.length}:$channelId"
        val digest = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray(Charsets.UTF_8))
        return "epg_offset_v1_" + digest.joinToString("") { "%02x".format(it.toInt() and 255) }
    }

    fun adjust(program: IptvProgram, minutes: Int): IptvProgram {
        val delta = normalize(minutes) * 60_000L
        return try {
            val correctedStart = Math.addExact(program.providerStartMillis, delta)
            val correctedEnd = Math.addExact(program.providerEndMillis, delta)
            if (correctedEnd <= correctedStart) program
            else program.copy(startMillis = correctedStart, endMillis = correctedEnd)
        } catch (_: ArithmeticException) {
            program
        }
    }
}
