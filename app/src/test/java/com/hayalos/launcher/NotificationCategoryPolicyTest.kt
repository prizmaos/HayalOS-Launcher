package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test

class NotificationCategoryPolicyTest{
    @Test fun appReportedCategoriesOnlyAndUnknownFallback(){
        val p=NotificationCategoryPolicy
        assertEquals(NotificationCategoryPolicy.Group.COMMUNICATION,p.classify("msg"))
        assertEquals(NotificationCategoryPolicy.Group.COMMUNICATION,p.classify("email"))
        assertEquals(NotificationCategoryPolicy.Group.CALL,p.classify("call"))
        assertEquals(NotificationCategoryPolicy.Group.REMINDER,p.classify("alarm"))
        assertEquals(NotificationCategoryPolicy.Group.SYSTEM,p.classify("err"))
        assertEquals(NotificationCategoryPolicy.Group.OTHER,p.classify("claimed-critical"))
        assertEquals(NotificationCategoryPolicy.Group.OTHER,p.classify(null))
    }
    @Test fun actualGroupsIntersectExistingList(){
        val values=listOf(NotificationCategoryPolicy.Group.CALL to "a",NotificationCategoryPolicy.Group.OTHER to "b",NotificationCategoryPolicy.Group.CALL to "c")
        assertEquals(listOf("a","c"),NotificationCategoryPolicy.filter(values,NotificationCategoryPolicy.Group.CALL){it.first}.map{it.second})
        assertEquals(values,NotificationCategoryPolicy.filter(values,null){it.first})
        assertTrue(NotificationCategoryPolicy.filter(values,NotificationCategoryPolicy.Group.SYSTEM){it.first}.isEmpty())
    }
    @Test fun unknownPreferenceNamesAreNotSpecialPermissions(){
        assertEquals(setOf(NotificationCategoryPolicy.Group.CALL),NotificationCategoryPolicy.decode(setOf("CALL","not-a-group")))
        assertTrue(NotificationCategoryPolicy.decode(emptySet()).isEmpty())
    }
}
