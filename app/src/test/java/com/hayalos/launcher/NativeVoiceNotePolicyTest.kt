package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class NativeVoiceNotePolicyTest {
    @Test fun normalizeKeepsRealTextOnly(){
        assertNull(NativeVoiceNotePolicy.clean("  \n "))
        assertEquals("Merhaba\nDünya",NativeVoiceNotePolicy.clean("  Merhaba\nDünya  "))
        assertNull(NativeVoiceNotePolicy.clean("x".repeat(1001)))
        assertNull(NativeVoiceNotePolicy.clean("bad\u0000text"))
    }
    @Test fun feedbackPolicyNeverBypassesQuietModes(){
        assertTrue(NotificationPresentationPolicy.vibration(true,true,true,true))
        assertFalse(NotificationPresentationPolicy.vibration(true,true,true,false))
        assertFalse(NotificationPresentationPolicy.vibration(true,false,true,true))
        assertFalse(NotificationPresentationPolicy.vibration(true,true,false,true))
    }
    @Test fun contextualCommandsAreExact(){
        assertEquals("haybook",NativeVoicePolicy.resolve("Kitaplık aç",false,emptyMap())?.target)
        assertEquals("haytv",NativeVoicePolicy.resolve("Oynatıcı aç",false,emptyMap())?.target)
        assertNull(NativeVoicePolicy.resolve("İzinler aç",false,emptyMap()))
        assertNull(NativeVoicePolicy.resolve("Uygulama kaldır",true,emptyMap()))
    }
}
