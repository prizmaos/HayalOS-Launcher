package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class AppLaunchAnimationTest {
    @Test fun offOrReducedMotionDoesNotDecorate(){
        assertNull(AppLaunchAnimation.effect(ThemeMenuTransitionPolicy.Config(),true))
        assertNull(AppLaunchAnimation.effect(ThemeMenuTransitionPolicy.Config(ThemeMenuTransitionPolicy.Mode.FADE),false))
    }
    @Test fun allSelectedModesAndDurationsAreDistinct(){
        for(ms in listOf(150,250,350)){
            assertEquals("fade:$ms",AppLaunchAnimation.effect(ThemeMenuTransitionPolicy.Config(ThemeMenuTransitionPolicy.Mode.FADE,duration=ms),true))
            assertEquals("depth:$ms",AppLaunchAnimation.effect(ThemeMenuTransitionPolicy.Config(ThemeMenuTransitionPolicy.Mode.DEPTH,duration=ms),true))
            for(direction in ThemeMenuTransitionPolicy.Direction.entries){
                assertEquals(direction.name.lowercase(java.util.Locale.ROOT)+":"+ms,AppLaunchAnimation.effect(ThemeMenuTransitionPolicy.Config(ThemeMenuTransitionPolicy.Mode.SLIDE,direction,ms),true))
            }
        }
    }
}
