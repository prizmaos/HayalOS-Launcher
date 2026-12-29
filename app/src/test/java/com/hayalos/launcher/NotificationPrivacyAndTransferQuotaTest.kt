package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class NotificationPrivacyAndTransferQuotaTest{
    @Test fun restrictedProfilesAndSecretNeverProduceHeadsUp(){
        val p=NotificationPrivacyPolicy
        assertFalse(p.headsUpAllowed(false,NotificationPrivacyPolicy.Visibility.PUBLIC,NotificationPrivacyPolicy.PreviewMode.FULL))
        assertFalse(p.headsUpAllowed(true,NotificationPrivacyPolicy.Visibility.SECRET,NotificationPrivacyPolicy.PreviewMode.FULL))
        assertFalse(p.headsUpAllowed(true,NotificationPrivacyPolicy.Visibility.PUBLIC,NotificationPrivacyPolicy.PreviewMode.HIDDEN))
        assertTrue(p.headsUpAllowed(true,NotificationPrivacyPolicy.Visibility.PRIVATE,NotificationPrivacyPolicy.PreviewMode.APP_ONLY))
        val masked=p.headsUp(NotificationPrivacyPolicy.Visibility.PRIVATE,NotificationPrivacyPolicy.PreviewMode.FULL,false,"name","secret")
        assertEquals("",masked.body);assertFalse(masked.imageAllowed);assertNotEquals("name",masked.title)
        val title=p.headsUp(NotificationPrivacyPolicy.Visibility.PUBLIC,NotificationPrivacyPolicy.PreviewMode.TITLE_ONLY,false,"name","body")
        assertEquals("name",title.title);assertFalse(title.imageAllowed);assertEquals("",title.body)
        assertFalse(p.center(NotificationPrivacyPolicy.Visibility.SECRET,false,"secret","secret").imageAllowed)
    }
    @Test fun duplicateCategoryModeChoosesMostRestrictiveAndUserPriorityIsStable(){
        val mode=NotificationPrivacyPolicy.decode(setOf("CALL:APP_ONLY","CALL:TITLE_ONLY","OTHER:FULL","bad"))
        assertEquals(mapOf(NotificationCategoryPolicy.Group.CALL to NotificationPrivacyPolicy.PreviewMode.APP_ONLY),mode)
        val rows=listOf(NotificationCategoryPolicy.Group.OTHER,NotificationCategoryPolicy.Group.PROMOTION,NotificationCategoryPolicy.Group.CALL)
        assertEquals(listOf(NotificationCategoryPolicy.Group.PROMOTION,NotificationCategoryPolicy.Group.OTHER,NotificationCategoryPolicy.Group.CALL),
            NotificationPresentationPolicy.order(rows,true,setOf(NotificationCategoryPolicy.Group.PROMOTION)){it})
    }
    @Test fun criticalFindingRequiresActualLocalEvidence(){
        assertNull(NotificationCriticalPolicy.actual(null,null))
        assertNull(NotificationCriticalPolicy.actual(false,NotificationCriticalPolicy.LOW_STORAGE_BYTES))
        assertEquals("perf",NotificationCriticalPolicy.actual(true,null)?.route)
        assertEquals("storage_overview",NotificationCriticalPolicy.actual(false,0)?.route)
        assertNull(NotificationCriticalPolicy.actual(false,-1))
    }
    @Test fun onlyScopedTransferPayloadHasHardQuota(){
        assertTrue("transfer_payloads" in StorageCategoryQuota.integratedCategories)
        assertFalse("transfers" in StorageCategoryQuota.integratedCategories)
        assertTrue(StorageCategoryQuotaPolicy.permits(1000,400,500,100))
        assertFalse(StorageCategoryQuotaPolicy.permits(1000,400,500,101))
        assertFalse(StorageCategoryQuotaPolicy.permits(1000,null,500,1))
    }
}
