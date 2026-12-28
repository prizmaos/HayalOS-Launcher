package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test

class HayCastInvitationPolicyTest{
    @Test fun wallClockRollbackCannotExtendInvitation(){
        val w=HayCastInvitationPolicy.create("fresh",1000,2000,600_000)!!
        assertEquals(600L,HayCastInvitationPolicy.remainingSeconds(w,1000,2000))
        assertEquals(1L,HayCastInvitationPolicy.remainingSeconds(w,1000,601999))
        assertEquals(0L,HayCastInvitationPolicy.remainingSeconds(w,1000,602000))
        assertTrue(HayCastInvitationPolicy.accepts(w,"fresh",1000,2000))
        assertFalse(HayCastInvitationPolicy.accepts(w,"fresh",900,602000))
    }
    @Test fun oldCodeRejectedAfterLocalRenewalAndInvalidClockRejected(){
        val old=HayCastInvitationPolicy.create("old",100,100,600_000)!!
        val fresh=HayCastInvitationPolicy.create("new",150,150,600_000)!!
        assertTrue(HayCastInvitationPolicy.accepts(old,"old",149,149))
        assertFalse(HayCastInvitationPolicy.accepts(fresh,"old",150,150))
        assertTrue(HayCastInvitationPolicy.accepts(fresh,"new",150,150))
        assertFalse(HayCastInvitationPolicy.accepts(fresh,"new",149,149))
        assertNull(HayCastInvitationPolicy.create("new",Long.MAX_VALUE,0,600_000))
    }
}
