package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class LauncherSystemPolicyTest {
    @Test fun restrictedProfileCannotManageOwnerLibraryOrOpenHiddenApp() {
        assertTrue(LauncherProfilePolicy.owner(HayalProfile.MAIN,false))
        assertFalse(LauncherProfilePolicy.owner(HayalProfile.MAIN,true))
        assertFalse(LauncherProfilePolicy.owner(HayalProfile.CHILD,false))
        assertFalse(LauncherProfilePolicy.owner(HayalProfile.GUEST,false))
        assertFalse(LauncherProfilePolicy.mayOpenRestrictedApp(HayalProfile.CHILD,true,true))
        assertFalse(LauncherProfilePolicy.mayOpenRestrictedApp(HayalProfile.CHILD,false,false))
        assertTrue(LauncherProfilePolicy.mayOpenRestrictedApp(HayalProfile.CHILD,false,true))
        assertTrue(LauncherProfilePolicy.mayOpenRestrictedApp(HayalProfile.GUEST,false,true))
    }
    @Test fun layoutKeysAreProfileAndThemeScopedWithoutGuestPersistence() {
        val first=LauncherProfilePolicy.layoutKey(HayalProfile.MAIN,"midnight","list_mode")
        val next=LauncherProfilePolicy.layoutKey(HayalProfile.MAIN,"terra","list_mode")
        val child=LauncherProfilePolicy.layoutKey(HayalProfile.CHILD,"midnight","list_mode")
        assertNotEquals(first,next);assertNotEquals(first,child)
        assertNull(LauncherProfilePolicy.layoutKey(HayalProfile.GUEST,"midnight","list_mode"))
        assertNull(LauncherProfilePolicy.layoutKey(HayalProfile.MAIN,"../bad","list_mode"))
        assertNull(LauncherProfilePolicy.layoutKey(HayalProfile.MAIN,"midnight","arbitrary"))
    }
    @Test fun childHistoryIsBoundedAndRejectsClockFutureAndMalformedIdentifiers() {
        val now=40L*24*60*60*1000
        val entries=(1..80).associate{"app.test$it" to now-it}.toMutableMap()
        entries["future"]=now+1;entries["bad/identifier"]=now;entries["expired"]=1
        val actual=LauncherProfilePolicy.normalizeChildHistory(entries,now)
        assertEquals(64,actual.size);assertEquals("app.test1",actual.keys.first())
        assertFalse("future" in actual);assertFalse("bad/identifier" in actual);assertFalse("expired" in actual)
    }
    @Test fun settingStatusFiltersActualRowValuesWithoutGuessingFromDescriptions() {
        assertTrue(SettingsStatusScope.ON.matches("Açık"))
        assertFalse(SettingsStatusScope.ON.matches("Açıklama"))
        assertTrue(SettingsStatusScope.BLOCKED.matches("Ön koşul"))
        assertFalse(SettingsStatusScope.READY.matches("Ön koşul"))
        assertTrue(SettingsStatusScope.READY.matches("Aç"))
        assertTrue(SettingsStatusScope.OFF.matches("Kapalı"))
    }
    @Test fun actualScheduleDependenciesDoNotBlockManualUpdateOrBackup() {
        val disabled=SettingsDependencyPolicy.Facts(true,true,true,true,true,false,false)
        assertNotNull(SettingsDependencyPolicy.blockReason(12,"Güncelleme kontrol sıklığı",disabled))
        assertNotNull(SettingsDependencyPolicy.blockReason(12,"Uygulama açılışında kontrol",disabled))
        assertNull(SettingsDependencyPolicy.blockReason(12,"Güncelleme Merkezi",disabled))
        assertNotNull(SettingsDependencyPolicy.blockReason(13,"Yedekleme sıklığı",disabled))
        assertNull(SettingsDependencyPolicy.blockReason(13,"Şimdi yedekle",disabled))
        assertNull(SettingsDependencyPolicy.blockReason(12,"Güncelleme kontrol sıklığı",disabled.copy(automaticUpdates=true)))
    }
    @Test fun usageRowsAggregateEligiblePackagesAndNeverExposeUnknownOrHiddenApps() {
        val from=1000L;val until=2000L
        val rows=AppUsageReportPolicy.rows(listOf(
            AppUsageReportPolicy.Sample("a",100,1500),AppUsageReportPolicy.Sample("a",150,1700),
            AppUsageReportPolicy.Sample("b",500,2200),AppUsageReportPolicy.Sample("hidden",999,1600),
            AppUsageReportPolicy.Sample("malformed",-20,1500),AppUsageReportPolicy.Sample("empty",0,900)
        ),mapOf("a" to "A","b" to "B","malformed" to "X","empty" to "Empty"),from,until)
        val sorted=AppUsageReportPolicy.sorted(rows,AppUsageReportPolicy.Sort.DURATION)
        assertEquals(listOf("b","a"),sorted.map{it.pkg})
        assertEquals(250L,sorted.last().duration)
        assertEquals(1700L,sorted.last().last)
        assertEquals(0L,sorted.first().last)
        assertEquals(Long.MAX_VALUE,AppUsageReportPolicy.add(Long.MAX_VALUE-1,5))
    }
    @Test fun impactCountsDetectValuesButNeverRevealProtectedFields() {
        val before=mapOf<String,Any>("same" to 1,"changed" to "old","removed" to true,"profile" to "MAIN","pin_hash" to "x","child_allowed" to setOf("a"))
        val after=mapOf<String,Any>("same" to 1,"changed" to "new","added" to 4L,"profile" to "GUEST","pin_hash" to "y","child_allowed" to setOf("b"),"child_block_games" to false)
        val counts=BackupImpactPolicy.compare(before,after,HayalBackup::isSensitiveKey)
        assertEquals(BackupImpactPolicy.Counts(1,1,1,1),counts)
        assertFalse(counts.toString().contains("profile"))
        assertTrue(HayalBackup.isSensitiveKey("profile"))
        assertTrue(HayalBackup.isSensitiveKey("child_allowed"))
        assertTrue(HayalBackup.isSensitiveKey("child_block_games"))
        assertFalse(HayalBackup.isSensitiveKey("remote_profile"))
        assertFalse(HayalBackup.keysToRemoveForRestore(before.keys).contains("profile"))
    }
    @Test fun maintenanceHistoryBoundsAndDeltasOnlyCompareRealCompleteSamples() {
        fun sample(at:Long,bytes:Long,partial:Boolean=false)=LocalMaintenanceHistoryPolicy.Sample(
            at,100,1000,bytes,partial,0,true,mapOf("books" to LocalMaintenanceHistoryPolicy.Measurement(bytes,partial)))
        val prior=sample(10,100)
        val next=sample(20,145)
        assertEquals(45L,LocalMaintenanceHistoryPolicy.categoryDelta(next,prior,"books"))
        assertNull(LocalMaintenanceHistoryPolicy.categoryDelta(next,sample(11,110,true),"books"))
        assertNull(LocalMaintenanceHistoryPolicy.categoryDelta(prior,next,"books"))
        assertEquals(0L,LocalMaintenanceHistoryPolicy.freeDelta(next,prior))
        val failed=LocalMaintenanceHistoryPolicy.Sample(30,null,null,null,true,0,false,emptyMap())
        assertNull(LocalMaintenanceHistoryPolicy.freeDelta(failed,prior))
        val stored=(1L..20L).map{sample(it,it)}
        val result=LocalMaintenanceHistoryPolicy.append(stored,sample(21,21),21)
        assertEquals(14,result.size)
        assertEquals(21L,result.first().at)
        assertFalse(LocalMaintenanceHistoryPolicy.Sample(10,100,20,0,false,0,true,emptyMap()).valid(20))
    }
}
