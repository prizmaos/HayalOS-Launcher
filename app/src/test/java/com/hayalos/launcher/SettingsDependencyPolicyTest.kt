package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class SettingsDependencyPolicyTest {
    private val ready=SettingsDependencyPolicy.Facts(true,true,true,true,true)
    @Test fun disabledModuleBlocksOnlyRelatedRows(){
        val f=ready.copy(player=false,cast=false)
        assertNotNull(SettingsDependencyPolicy.blockReason(21,"Player tasarımı",f))
        assertNotNull(SettingsDependencyPolicy.blockReason(18,"HayCast • Telefon bağlantısı",f))
        assertNotNull(SettingsDependencyPolicy.blockReason(10,"Player odak modu",f))
        assertNull(SettingsDependencyPolicy.blockReason(14,"Modül merkezi",f))
        assertNull(SettingsDependencyPolicy.blockReason(10,"Bildirim kartı süresi",f))
    }
    @Test fun bodyAndMasterPreferenceAreSeparate(){
        assertNotNull(SettingsDependencyPolicy.blockReason(10,"Bildirim metin satır sınırı",ready.copy(previewBody=false)))
        assertNotNull(SettingsDependencyPolicy.blockReason(10,"Bildirim kartı süresi",ready.copy(headsUp=false)))
        assertNull(SettingsDependencyPolicy.blockReason(10,"Ekran üstü bildirim kartı",ready.copy(headsUp=false)))
    }
    @Test fun driveConfigurationDoesNotBlockLocalBackups(){
        val f=ready.copy(driveConfigured=false)
        assertNotNull(SettingsDependencyPolicy.blockReason(13,"Drive’a şifreli yedek yükle",f))
        assertNull(SettingsDependencyPolicy.blockReason(13,"Yedekten geri yükle",f))
        assertNull(SettingsDependencyPolicy.blockReason(13,"Drive’a şifreli yedek yükle",ready))
    }
}
