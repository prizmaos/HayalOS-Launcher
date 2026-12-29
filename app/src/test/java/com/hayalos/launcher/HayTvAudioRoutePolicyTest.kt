package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvAudioRoutePolicyTest {
    private val a="a".repeat(64)
    private val b="b".repeat(64)
    @Test fun rememberedOutputMustBeUniqueAndStable(){
        val one=HayTvAudioRoutePolicy.Device(1,9,a)
        val other=HayTvAudioRoutePolicy.Device(2,9,b)
        assertEquals(one,HayTvAudioRoutePolicy.remembered(a,listOf(one,other)))
        assertNull(HayTvAudioRoutePolicy.remembered(a,listOf(one,one.copy(id=3))))
        assertNull(HayTvAudioRoutePolicy.remembered(a,listOf(other)))
        assertNull(HayTvAudioRoutePolicy.remembered("",listOf(one)))
    }
    @Test fun immediateChoiceMustMatchExactCurrentDevice(){
        val one=HayTvAudioRoutePolicy.Device(7,8,a)
        assertEquals(one,HayTvAudioRoutePolicy.exact(one,listOf(one)))
        assertNull(HayTvAudioRoutePolicy.exact(one,listOf(one.copy(stable=b))))
        assertNull(HayTvAudioRoutePolicy.exact(one,listOf(one,one.copy())))
        assertNull(HayTvAudioRoutePolicy.exact(one,listOf(one.copy(id=8))))
    }
    @Test fun noRawDeviceAddressesAreEligibleAsStorageKeys(){
        assertTrue(HayTvAudioRoutePolicy.validKey(a))
        assertFalse(HayTvAudioRoutePolicy.validKey("00:12:34:AB:CD:EF"))
        assertFalse(HayTvAudioRoutePolicy.validKey(""))
    }
}
