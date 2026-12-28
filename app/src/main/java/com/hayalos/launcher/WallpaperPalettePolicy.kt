package com.hayalos.launcher

import kotlin.math.abs

/** Extracts a compact, contrast-checked color palette from sampled ARGB pixels without external deps. */
internal object WallpaperPalettePolicy {
    data class Swatch(
        val role: String,
        val argb: Int,
        val foregroundArgb: Int,
        val contrastRatio: Double
    ) {
        val hex: String
            get() = "#%02X%02X%02X".format((argb ushr 16) and 0xFF, (argb ushr 8) and 0xFF, argb and 0xFF)
    }

    private fun bucketKey(argb: Int): Int {
        val r = ((argb ushr 16) and 0xFF) / 24
        val g = ((argb ushr 8) and 0xFF) / 24
        val b = (argb and 0xFF) / 24
        return (r shl 10) or (g shl 5) or b
    }

    private fun colorDistance(a: Int, b: Int): Int {
        val dr = abs(((a ushr 16) and 0xFF) - ((b ushr 16) and 0xFF))
        val dg = abs(((a ushr 8) and 0xFF) - ((b ushr 8) and 0xFF))
        val db = abs((a and 0xFF) - (b and 0xFF))
        return dr + dg + db
    }

    private fun saturationScore(argb: Int): Int {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return maxOf(r, g, b) - minOf(r, g, b)
    }

    fun extract(pixels: IntArray): List<Swatch> {
        if (pixels.isEmpty()) return emptyList()
        val counts = HashMap<Int, LongArray>() // [count, sumR, sumG, sumB]
        for (px in pixels) {
            val alpha = (px ushr 24) and 0xFF
            if (alpha < 128) continue
            val key = bucketKey(px)
            val acc = counts.getOrPut(key) { LongArray(4) }
            acc[0] += 1L
            acc[1] += ((px ushr 16) and 0xFF).toLong()
            acc[2] += ((px ushr 8) and 0xFF).toLong()
            acc[3] += (px and 0xFF).toLong()
        }
        if (counts.isEmpty()) return emptyList()

        val ranked = counts.values.map { acc ->
            val n = acc[0].coerceAtLeast(1L)
            val r = (acc[1] / n).toInt().coerceIn(0, 255)
            val g = (acc[2] / n).toInt().coerceIn(0, 255)
            val b = (acc[3] / n).toInt().coerceIn(0, 255)
            val argb = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            acc[0] to argb
        }.sortedByDescending { it.first }

        val dominant = ranked.first().second
        val secondary = ranked.firstOrNull { colorDistance(it.second, dominant) >= 60 }?.second
            ?: ranked.getOrNull(1)?.second
            ?: dominant
        val accent = ranked
            .filter { colorDistance(it.second, dominant) >= 48 }
            .maxByOrNull { saturationScore(it.second) * 100L + it.first.coerceAtMost(99L) }
            ?.second
            ?: secondary

        val picks = listOf(
            "Ana ton" to dominant,
            "İkincil" to secondary,
            "Vurgu" to accent
        ).distinctBy { it.second }

        return picks.map { (role, argb) ->
            val contrast = ThemeContrastPolicy.evaluate(argb, 0xFFFFFFFF.toInt(), argb)
            Swatch(
                role = role,
                argb = argb,
                foregroundArgb = contrast.recommendedForeground,
                contrastRatio = contrast.recommendedRatio
            )
        }
    }
}
