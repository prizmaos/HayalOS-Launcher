package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class NotificationThemeSizePolicyTest {
    @Test fun themeKeysDoNotOverlap() {
        assertNotEquals(NotificationThemeSizePolicy.key("midnight"), NotificationThemeSizePolicy.key("skin-nature"))
    }
    @Test fun oldAndCorruptValuesUseStandardWidth() {
        for (value in listOf(-1, 0, 429, Int.MAX_VALUE)) {
            assertEquals(430, NotificationThemeSizePolicy.normalize(value))
        }
    }
    @Test fun choicesCycleThroughBoundedSizes() {
        assertEquals(540, NotificationThemeSizePolicy.next(430))
        assertEquals(330, NotificationThemeSizePolicy.next(540))
        assertEquals(430, NotificationThemeSizePolicy.next(330))
        assertEquals(540, NotificationThemeSizePolicy.next(77))
    }
}
