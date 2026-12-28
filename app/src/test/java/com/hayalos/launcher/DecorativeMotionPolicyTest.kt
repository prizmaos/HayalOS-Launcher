package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class DecorativeMotionPolicyTest {
    @Test fun motionOnlyWhenAllConditionsAllowIt() {
        assertTrue(DecorativeMotionPolicy.enabled(true, false, false))
        assertFalse(DecorativeMotionPolicy.enabled(false, false, false))
        assertFalse(DecorativeMotionPolicy.enabled(true, true, false))
        assertFalse(DecorativeMotionPolicy.enabled(true, false, true))
    }
    @Test fun disabledMotionPreservesStaticValuesAndInactiveDecorations() {
        assertFalse(DecorativeMotionPolicy.animate(false, true))
        assertFalse(DecorativeMotionPolicy.animate(true, false))
        assertTrue(DecorativeMotionPolicy.animate(true, true))
    }
}
