package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class FocusCuePolicyTest {
    @Test fun cuesRequireVisibleNewForegroundFocusAndOptIn(){
        assertTrue(FocusCuePolicy.canEmit(true,true,true,500,0))
        assertFalse(FocusCuePolicy.canEmit(false,true,true,500,0))
        assertFalse(FocusCuePolicy.canEmit(true,false,true,500,0))
        assertFalse(FocusCuePolicy.canEmit(true,true,false,500,0))
    }
    @Test fun rateLimitAndClockReversal(){
        assertFalse(FocusCuePolicy.canEmit(true,true,true,199,100))
        assertTrue(FocusCuePolicy.canEmit(true,true,true,250,100))
        assertFalse(FocusCuePolicy.canEmit(true,true,true,50,100))
    }
}
