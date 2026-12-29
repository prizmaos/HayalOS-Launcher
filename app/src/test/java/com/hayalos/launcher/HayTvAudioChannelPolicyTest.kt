package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvAudioChannelPolicyTest {
    @Test fun channelLayoutUsesOnlyDeclaredChannelCount(){
        val policy=HayTvAudioChannelPolicy
        assertEquals(HayTvAudioChannelPolicy.Layout.MONO,policy.layout(1))
        assertEquals(HayTvAudioChannelPolicy.Layout.STEREO,policy.layout(2))
        assertEquals(HayTvAudioChannelPolicy.Layout.MULTI,policy.layout(6))
        assertEquals(HayTvAudioChannelPolicy.Layout.UNKNOWN,policy.layout(-1))
        assertEquals(HayTvAudioChannelPolicy.Layout.UNKNOWN,policy.layout(0))
        assertEquals("6 kanal • çok kanallı giriş",policy.label(6))
        assertEquals("Kanal sayısı bilinmiyor",policy.label(-1))
    }
    @Test fun automaticCapsOnlyWhenMatchingSupportedInputExists(){
        val policy=HayTvAudioChannelPolicy
        assertFalse(policy.canPrefer(2,listOf(-1,6,8)))
        assertTrue(policy.canPrefer(2,listOf(2,6)))
        assertTrue(policy.canPrefer(2,listOf(1)))
        assertFalse(policy.canPrefer(1,listOf(2,6)))
        assertTrue(policy.canPrefer(1,listOf(1,6)))
        assertFalse(policy.canPrefer(0,listOf(1)))
        assertFalse(policy.canPrefer(6,listOf(6)))
    }
    @Test fun filterNeverTreatsUnknownAsStereo(){
        val policy=HayTvAudioChannelPolicy
        assertFalse(policy.matches(HayTvAudioChannelPolicy.Layout.STEREO,-1))
        assertTrue(policy.matches(HayTvAudioChannelPolicy.Layout.UNKNOWN,-1))
        assertTrue(policy.matches(null,0))
        assertFalse(policy.matches(HayTvAudioChannelPolicy.Layout.MULTI,2))
    }
}
