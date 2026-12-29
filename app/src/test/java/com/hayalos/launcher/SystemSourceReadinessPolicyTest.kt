package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class SystemSourceReadinessPolicyTest{
    @Test fun restrictedRoutesNeverOpenOwnerPages(){
        val child=HayalProfile.CHILD;val guest=HayalProfile.GUEST
        for(route in listOf("haytv","haycast","notif","nowplaying","update","permissions","wallpaper","modules","storage_overview","advanced_security")){
            assertEquals("restricted_home",RestrictedLauncherNavigation.page(child,route,false,true))
            assertEquals("restricted_home",RestrictedLauncherNavigation.page(guest,route,false,false))
        }
        assertEquals("haybook",RestrictedLauncherNavigation.page(child,"haybook",false,true))
        assertEquals("restricted_home",RestrictedLauncherNavigation.page(guest,"haybook",false,true))
        assertEquals("apps",RestrictedLauncherNavigation.page(child,"search",false,true))
        assertEquals("guest_expired",RestrictedLauncherNavigation.page(guest,"apps",true,false))
        assertEquals("update",RestrictedLauncherNavigation.page(HayalProfile.MAIN,"update",false,false))
    }
    @Test fun diagnosisActionsAreEvidenceBased(){
        val p=HayalTroubleshootPolicy
        assertTrue(p.actions(HayalTroubleshootPolicy.Topic.CAST,HayalTroubleshootPolicy.Snapshot()).isEmpty())
        assertEquals("haycast",p.actions(HayalTroubleshootPolicy.Topic.CAST,HayalTroubleshootPolicy.Snapshot(paired=0)).single().route)
        assertEquals("storage_overview",p.actions(HayalTroubleshootPolicy.Topic.STORAGE,HayalTroubleshootPolicy.Snapshot(freeMb=100)).single().route)
        assertEquals("permissions",p.actions(HayalTroubleshootPolicy.Topic.NOTIFICATIONS,HayalTroubleshootPolicy.Snapshot(notificationAllowed=true,listenerConnected=false)).single().route)
        assertTrue(p.actions(HayalTroubleshootPolicy.Topic.SYSTEM,HayalTroubleshootPolicy.Snapshot(lowMemory=false,safeMode=false,crashCount=0)).isEmpty())
    }
    @Test fun layoutSamplesNeverInventUnknownSectionsOrValues(){
        val p=HayalSectionMeasurementPolicy
        val samples=listOf(HayalSectionMeasurementPolicy.Sample("apps",4,25),HayalSectionMeasurementPolicy.Sample("apps",1,9),HayalSectionMeasurementPolicy.Sample("apps",2,11),HayalSectionMeasurementPolicy.Sample("settings",3,18),HayalSectionMeasurementPolicy.Sample("secret",4,1),HayalSectionMeasurementPolicy.Sample("apps",5,-4))
        val valid=p.bound(samples,5)
        assertEquals(4,valid.size)
        assertEquals(HayalSectionMeasurementPolicy.Summary(3,25,11),p.summarize(valid,"apps"))
        assertNull(p.summarize(valid,"home"))
    }
    @Test fun safeSelectionAndDayCondition(){
        val diff=mapOf<String,Pair<Any,Any>>("glass" to (0 to 1),"wClock" to (false to true))
        assertEquals(mapOf("glass" to 1),LauncherSceneStore.selectedValues(diff,setOf("glass")))
        assertNull(LauncherSceneStore.selectedValues(diff,setOf("pin_hash")))
        assertTrue(LauncherSceneStore.validDay("weekdays",java.util.Calendar.MONDAY))
        assertFalse(LauncherSceneStore.validDay("weekdays",java.util.Calendar.SATURDAY))
        assertTrue(LauncherSceneStore.validDay("weekend",java.util.Calendar.SUNDAY))
    }
    @Test fun quotaFailClosedAndKnownSourcePaths(){
        val p=StorageCategoryQuotaPolicy
        assertFalse(p.permits(100,null,0,1))
        assertFalse(p.permits(100,95,4,2))
        assertTrue(p.permits(100,95,4,1))
        assertTrue(p.permits(0,null,0,1))
        assertEquals("https://raw.githubusercontent.com/Example/catalog/main/content/",CatalogSourcePolicy.base(" Example/catalog "))
        assertNull(CatalogSourcePolicy.base("https://example.com/Catalog"))
        assertNull(CatalogSourcePolicy.base("user/../secret"))
        assertNull(CatalogSourcePolicy.base("user/repo?token=abc"))
    }
}
