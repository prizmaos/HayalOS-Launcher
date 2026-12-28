package com.hayalos.launcher

/** App-local output percentage cap; not a hardware volume limit or dynamic-range compressor. */
internal object HayTvNightVolumePolicy {
    fun normalizeLimit(percent: Int): Int = percent.coerceIn(10, 50)

    private fun safeUnit(value: Float): Float = if (value.isFinite()) value.coerceIn(0f, 1f) else 0f

    fun requestedLevel(volume: Float, enabled: Boolean, limit: Int): Float {
        val requested = safeUnit(volume)
        return if (enabled) minOf(requested, normalizeLimit(limit) / 100f) else requested
    }

    fun output(volume: Float, focusGain: Float, muted: Boolean, enabled: Boolean, limit: Int): Float =
        if (muted) 0f else requestedLevel(volume, enabled, limit) * safeUnit(focusGain)
}
