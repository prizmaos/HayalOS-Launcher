package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class ContextualVoicePolicyTest {
    @Test fun playerAndSettingsAreSearchOnly(){
        val player=ContextualVoicePolicy.resolve(ContextualVoicePolicy.Area.PLAYER,"Kanal ara TRT Haber",false)
        assertEquals("search",player?.target)
        assertEquals("trt haber",player?.query)
        assertNull(ContextualVoicePolicy.resolve(ContextualVoicePolicy.Area.SETTINGS,"Ayarlarda bildirim ara",false))
        val settings=ContextualVoicePolicy.resolve(ContextualVoicePolicy.Area.SETTINGS,"Ayarlarda bildirim ara",true)
        assertEquals("bildirim",settings?.query)
        assertEquals("search",settings?.target)
    }
    @Test fun castNavigatesOnlyToKnownSections(){
        assertEquals("pair",ContextualVoicePolicy.resolve(ContextualVoicePolicy.Area.CAST,"QR kod göster",true)?.target)
        assertEquals("devices",ContextualVoicePolicy.resolve(ContextualVoicePolicy.Area.CAST,"Cihazlar aç",true)?.target)
        assertNull(ContextualVoicePolicy.resolve(ContextualVoicePolicy.Area.CAST,"Cihazlar aç",false))
        assertNull(ContextualVoicePolicy.resolve(ContextualVoicePolicy.Area.CAST,"Kayıt başlat",true))
        assertNull(ContextualVoicePolicy.resolve(ContextualVoicePolicy.Area.CAST,"Cihazları sil",true))
        assertNull(ContextualVoicePolicy.resolve(ContextualVoicePolicy.Area.PLAYER,"   ",true))
        assertNull(ContextualVoicePolicy.resolve(ContextualVoicePolicy.Area.PLAYER,"a".repeat(101),true))
    }
}
