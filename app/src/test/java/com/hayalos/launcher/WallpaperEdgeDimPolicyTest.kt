package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperEdgeDimPolicyTest {
    @Test fun normalizesToSupportedLevels() {
        assertEquals(0, WallpaperEdgeDimPolicy.normalize(-10))
        assertEquals(0, WallpaperEdgeDimPolicy.normalize(0))
        assertEquals(25, WallpaperEdgeDimPolicy.normalize(22))
        assertEquals(45, WallpaperEdgeDimPolicy.normalize(45))
        assertEquals(65, WallpaperEdgeDimPolicy.normalize(99))
    }

    @Test fun alphaScalesMonotonicallyWithEdgeStrongerThanCenter() {
        assertEquals(0f, WallpaperEdgeDimPolicy.edgeAlpha(0), 0.0001f)
        assertEquals(0f, WallpaperEdgeDimPolicy.centerAlpha(0), 0.0001f)
        assertTrue(WallpaperEdgeDimPolicy.edgeAlpha(25) < WallpaperEdgeDimPolicy.edgeAlpha(45))
        assertTrue(WallpaperEdgeDimPolicy.edgeAlpha(45) < WallpaperEdgeDimPolicy.edgeAlpha(65))
        assertTrue(WallpaperEdgeDimPolicy.edgeAlpha(65) > WallpaperEdgeDimPolicy.centerAlpha(65))
        assertTrue(WallpaperEdgeDimPolicy.edgeAlpha(65) <= 0.6f)
    }

    @Test fun formatsTurkishLabels() {
        assertEquals("Kapalı", WallpaperEdgeDimPolicy.label(0))
        assertEquals("%25", WallpaperEdgeDimPolicy.label(25))
        assertEquals("%65", WallpaperEdgeDimPolicy.label(65))
    }
}
