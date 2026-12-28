package com.hayalos.launcher

/** One native prepare-to-first-render metric; tags are ephemeral, never media URLs. */
internal class HayTvFirstFrameTracker {
    private var token: Any? = null
    private var preparedAt: Long = -1
    var elapsedMs: Long? = null
        private set

    fun begin(now: Long): Any {
        val newToken = Any()
        token = newToken
        preparedAt = now
        elapsedMs = null
        return newToken
    }

    fun clear() {
        token = null
        preparedAt = -1
        elapsedMs = null
    }

    fun owns(tag:Any?):Boolean=token!=null&&tag===token

    fun accept(eventTag: Any?, currentTag: Any?, renderedAt: Long, observedAt: Long): Long? {
        if (token == null || eventTag !== token || currentTag !== token || elapsedMs != null ||
            preparedAt < 0 || renderedAt < preparedAt || renderedAt > observedAt) return null
        val duration = renderedAt - preparedAt
        if (duration > MAX_DURATION) return null
        elapsedMs = duration
        return duration
    }

    companion object { const val MAX_DURATION = 600_000L }
}

internal data class HayTvFrameSample(val checkedAt: Long, val elapsedMs: Long) {
    fun valid(now: Long) = checkedAt > 0 && checkedAt <= now && now - checkedAt <= 30L * 86_400_000 &&
        elapsedMs in 0..HayTvFirstFrameTracker.MAX_DURATION
    fun encode() = "$checkedAt:$elapsedMs"
    companion object {
        fun decode(value: String?, now: Long): HayTvFrameSample? {
            if (value == null || value.length > 48) return null
            val parts = value.split(':')
            if (parts.size != 2) return null
            return HayTvFrameSample(parts[0].toLongOrNull() ?: return null, parts[1].toLongOrNull() ?: return null)
                .takeIf { it.valid(now) }
        }
    }
}
