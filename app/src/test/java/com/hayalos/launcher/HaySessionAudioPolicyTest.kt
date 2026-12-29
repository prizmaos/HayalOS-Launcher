package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HaySessionAudioPolicyTest {
    @Test fun fftUsesActualSignedPairMagnitudes(){
        val silent=ByteArray(128)
        assertTrue(HaySessionAudioPolicy.bands(silent).all{it==0f})
        val one=ByteArray(128);one[2]=127;one[3]=127
        val bins=HaySessionAudioPolicy.bands(one)
        assertEquals(12,bins.size)
        assertTrue(bins.first()>.9f)
        assertTrue(bins.drop(1).all{it==0f})
    }
    @Test fun amplitudeIsUnsignedCentered(){
        assertEquals(0f,HaySessionAudioPolicy.level(ByteArray(64){128.toByte()}),.001f)
        assertEquals(1f,HaySessionAudioPolicy.level(ByteArray(64)),.001f)
    }
    @Test fun captureIsExplicitLocalForegroundAndSessionScoped(){
        assertTrue(HaySessionAudioPolicy.captureAllowed(true,true,true,true,8))
        assertFalse(HaySessionAudioPolicy.captureAllowed(true,true,true,true,0))
        assertFalse(HaySessionAudioPolicy.captureAllowed(true,false,true,true,8))
        assertFalse(HaySessionAudioPolicy.captureAllowed(false,true,true,true,8))
        assertFalse(HaySessionAudioPolicy.captureAllowed(true,true,true,false,8))
    }
    @Test fun onlyRealSupportedChannelCount(){
        assertFalse(HaySessionAudioPolicy.limiterAllowed(true,true,true,0,2))
        assertFalse(HaySessionAudioPolicy.limiterAllowed(true,true,true,4,0))
        assertTrue(HaySessionAudioPolicy.limiterAllowed(true,true,true,4,2))
    }
}
