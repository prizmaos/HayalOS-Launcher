package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test

class NotificationPhoneLeaseTest {
    @Test fun snapshotIsOneUseAndExpires(){
        val lease=NotificationPhoneLease<String>()
        val first=lease.issue(listOf("a" to false),100)
        val row=first.rows.single()
        assertNull(lease.take("bad",row.id,101))
        assertEquals("a",lease.take(first.token,row.id,101)?.value)
        assertNull(lease.take(first.token,row.id,102))
        val second=lease.issue(listOf("b" to true),200)
        assertNull(lease.take(second.token,second.rows.single().id,200+NotificationPhoneLease.TTL_MS))
    }
    @Test fun distinctDevicesAndReissueInvalidateOldIds(){
        val a=NotificationPhoneLease<String>();val b=NotificationPhoneLease<String>()
        val sa=a.issue(listOf("same" to false),100);val sb=b.issue(listOf("same" to false),100)
        assertNotEquals(sa.rows.single().id,sb.rows.single().id)
        assertNull(b.take(sa.token,sa.rows.single().id,101))
        a.clear()
        assertNull(a.take(sa.token,sa.rows.single().id,101))
    }
    @Test fun scopeRequiresExplicitOwnerLocalGrant(){
        assertTrue(NotificationPhoneLease.grantAllowed(true,true,false,true))
        assertFalse(NotificationPhoneLease.grantAllowed(true,true,false,false))
        assertFalse(NotificationPhoneLease.grantAllowed(true,false,false,true))
        assertFalse(NotificationPhoneLease.grantAllowed(true,true,true,true))
        assertFalse(NotificationPhoneLease.grantAllowed(false,true,false,true))
    }
    @Test fun limitsAndNoClockRollback(){
        val lease=NotificationPhoneLease<Int>()
        val snapshot=lease.issue((1..100).map{it to false},100)
        assertEquals(60,snapshot.rows.size)
        assertNull(lease.take(snapshot.token,snapshot.rows.first().id,99))
    }
}
