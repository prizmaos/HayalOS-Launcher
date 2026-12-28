package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayCastCaptureIndicatorPolicyTest{
    @Test fun labelsOnlyForRealActiveStates(){
        assertTrue(HayCastCaptureIndicatorPolicy.actions(false,false).isEmpty())
        assertEquals(listOf(HayCastCaptureIndicatorPolicy.Action.RECORDING),HayCastCaptureIndicatorPolicy.actions(true,false))
        assertEquals(listOf(HayCastCaptureIndicatorPolicy.Action.SHARING),HayCastCaptureIndicatorPolicy.actions(false,true))
        assertEquals(listOf(HayCastCaptureIndicatorPolicy.Action.RECORDING,HayCastCaptureIndicatorPolicy.Action.SHARING),HayCastCaptureIndicatorPolicy.actions(true,true))
    }
}
