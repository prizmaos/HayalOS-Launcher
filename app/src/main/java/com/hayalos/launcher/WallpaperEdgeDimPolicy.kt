package com.hayalos.launcher

import kotlin.math.abs

/** Lightweight edge-dimming levels for wallpaper text readability (no GPU blur required). */
internal object WallpaperEdgeDimPolicy {
    val levels = listOf(0, 25, 45, 65)
    const val DEFAULT = 25

    fun normalize(raw: Int): Int {
        if (raw in levels) return raw
        val clamped = raw.coerceIn(0, 100)
        return levels.minBy { abs(it - clamped) }
    }

    fun edgeAlpha(percent: Int): Float = (normalize(percent) / 100f) * 0.85f

    fun centerAlpha(percent: Int): Float = (normalize(percent) / 100f) * 0.22f

    fun label(percent: Int): String {
        val value = normalize(percent)
        return if (value == 0) "Kapalı" else "%$value"
    }
}
