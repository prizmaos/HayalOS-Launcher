package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperPalettePolicyTest {
    @Test fun returnsEmptyForEmptyOrFullyTransparentInput() {
        assertTrue(WallpaperPalettePolicy.extract(intArrayOf()).isEmpty())
        assertTrue(WallpaperPalettePolicy.extract(intArrayOf(0x00FF0000, 0x2000FF00)).isEmpty())
    }

    @Test fun extractsDistinctDominantAndAccentColorsWithValidContrast() {
        val pixels = IntArray(100) { i ->
            when {
                i < 60 -> 0xFF102030.toInt() // Dark navy dominant
                i < 85 -> 0xFF607080.toInt() // Muted slate secondary
                else -> 0xFFE63946.toInt()   // Vivid crimson accent
            }
        }
        val swatches = WallpaperPalettePolicy.extract(pixels)
        assertTrue(swatches.size >= 2)
        assertEquals("Ana ton", swatches.first().role)
        assertTrue(swatches.all { it.hex.matches(Regex("#[0-9A-F]{6}")) })
        assertTrue(swatches.all { it.contrastRatio >= 4.5 })
    }
}
