package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class NotificationPresentationPolicyTest {
    @Test fun precedenceIsOptInAndStable(){
        val rows=listOf(NotificationCategoryPolicy.Group.OTHER,NotificationCategoryPolicy.Group.CALL,NotificationCategoryPolicy.Group.REMINDER,NotificationCategoryPolicy.Group.SYSTEM)
        assertEquals(rows,NotificationPresentationPolicy.order(rows,false){it})
        assertEquals(listOf(rows[1],rows[2],rows[3],rows[0]),NotificationPresentationPolicy.order(rows,true){it})
    }
    @Test fun feedbackRequiresOwnerAndNormalInterruption(){
        assertFalse(NotificationPresentationPolicy.feedback(true,false,true,true))
        assertFalse(NotificationPresentationPolicy.feedback(true,true,false,true))
        assertFalse(NotificationPresentationPolicy.feedback(true,true,true,false))
        assertTrue(NotificationPresentationPolicy.feedback(true,true,true,true))
    }
}
