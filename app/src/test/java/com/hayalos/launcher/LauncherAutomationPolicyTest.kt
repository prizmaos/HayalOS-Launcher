package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class LauncherAutomationPolicyTest {
    @Test fun guestDeadlineExpiresAndClockRollbackCannotExtendIt(){
        val start=1000L;val end=GuestSessionPolicy.expiry(start,15)
        assertEquals(901000L,end)
        assertFalse(GuestSessionPolicy.expired(start,end,end-1))
        assertTrue(GuestSessionPolicy.expired(start,end,end))
        assertTrue(GuestSessionPolicy.expired(start,end,start-1))
        assertFalse(GuestSessionPolicy.expired(start,0L,Long.MAX_VALUE))
        assertEquals(0L,GuestSessionPolicy.expiry(start,19))
    }
    @Test fun boundedSceneAllowlistRejectsSecretsAndStableThemeIdsSurviveReorder(){
        val values=mapOf<String,Any>("theme" to 1,"glass" to 2,"appIconSize" to 3,"focusGrow" to 8,"pin_hash" to "secret","module.news" to true,"wClock" to true)
        val snapshot=LauncherSceneStore.normalize(values,listOf("a","b"))
        assertEquals(mapOf("theme" to "b","glass" to 2,"appIconSize" to 3,"wClock" to true),snapshot)
        assertEquals(0,LauncherSceneStore.resolve(snapshot,listOf("b","a"))["theme"])
        assertFalse(LauncherSceneStore.resolve(snapshot,listOf("a")).containsKey("theme"))
    }
    @Test fun dailySceneOnlyOnceAtChosenHour(){
        assertTrue(LauncherSceneStore.shouldApply(20,20,"2026-363","2026-362"))
        assertFalse(LauncherSceneStore.shouldApply(20,20,"2026-363","2026-363"))
        assertFalse(LauncherSceneStore.shouldApply(20,21,"2026-363",null))
        assertFalse(LauncherSceneStore.shouldApply(25,25,"2026-363",null))
    }
    @Test fun quotaAccountsForExistingAndTemporaryBytesWithoutOverflow(){
        assertTrue(CatalogMaintenancePolicy.permits(8L,5L,3L))
        assertFalse(CatalogMaintenancePolicy.permits(8L,5L,4L))
        assertFalse(CatalogMaintenancePolicy.permits(Long.MAX_VALUE,Long.MAX_VALUE,1L))
        assertTrue(CatalogMaintenancePolicy.permits(0L,Long.MAX_VALUE,1L))
        assertFalse(CatalogMaintenancePolicy.permits(8L,-1L,1L))
        assertFalse(CatalogMaintenancePolicy.due(0,0,1000))
        assertTrue(CatalogMaintenancePolicy.due(1,0,1000))
        assertFalse(CatalogMaintenancePolicy.due(1,100,1000))
    }
}
