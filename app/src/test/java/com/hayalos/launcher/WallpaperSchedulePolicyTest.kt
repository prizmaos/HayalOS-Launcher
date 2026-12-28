package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class WallpaperSchedulePolicyTest {
    @Test fun dailySceneChangesOnStartHoursAndUsesOnlyLocalArt() {
        val s = WallpaperArtSchedule(enabled = true)
        assertEquals("hayal-art://gallery/HORIZON/OCEAN", s.scene(2, 6))
        assertEquals("hayal-art://gallery/HORIZON/OCEAN", s.scene(2, 17))
        assertEquals("hayal-art://gallery/ORBIT/MONO", s.scene(2, 18))
        assertEquals("hayal-art://gallery/ORBIT/MONO", s.scene(2, 5))
    }
    @Test fun reverseHoursAndDisabledDaysAreHandled() {
        val s = WallpaperArtSchedule(enabled = true, dayHour = 18, nightHour = 6, weekdays = 2)
        assertEquals("hayal-art://gallery/HORIZON/OCEAN", s.scene(2, 23))
        assertEquals("hayal-art://gallery/HORIZON/OCEAN", s.scene(2, 5))
        assertEquals("hayal-art://gallery/ORBIT/MONO", s.scene(2, 6))
        assertNull(s.scene(1, 23))
        assertNull(s.scene(8, 10))
    }
    @Test fun invalidOrDisabledSchedulesDoNotOverrideBase() {
        assertNull(WallpaperArtSchedule().scene(2, 10))
        assertNull(WallpaperArtSchedule(enabled = true, dayHour = 8, nightHour = 8).scene(2, 10))
        assertNull(WallpaperArtSchedule(enabled = true, weekdays = 0).scene(2, 10))
        assertFalse(WallpaperArtSchedule(dayArt = GalleryArt.ALL).valid())
        assertNull(WallpaperArtSchedule(enabled = true).scene(2, 24))
    }
}
