package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayCastGuestPolicyTest {
    @Test fun guestExpiryUsesWallAndMonotonicTimeAndFailsOnClockRollback() {
        val window = requireNotNull(HayCastGuestPolicy.create(15, 100_000L, 10_000L))
        assertEquals(900_000L, HayCastGuestPolicy.remainingMillis(window, 100_000L, 10_000L))
        assertEquals(600_000L, HayCastGuestPolicy.remainingMillis(window, 200_000L, 310_000L))
        assertEquals(0L, HayCastGuestPolicy.remainingMillis(window, 99_999L, 11_000L))
        assertEquals(0L, HayCastGuestPolicy.remainingMillis(window, 100_001L, 9_999L))
        assertEquals(0L, HayCastGuestPolicy.remainingMillis(window, 1_000_000L, 10_001L))
        assertEquals(0L, HayCastGuestPolicy.remainingMillis(window, 100_001L, 910_000L))
    }

    @Test fun rejectsUnsupportedDurationsAndOverflow() {
        listOf(-1,0,14,16,999).forEach { assertNull(HayCastGuestPolicy.create(it,1,1)) }
        assertNull(HayCastGuestPolicy.create(120,Long.MAX_VALUE,1))
        assertNull(HayCastGuestPolicy.create(15,1,Long.MAX_VALUE))
        assertTrue(HayCastGuestPolicy.allowedMinutes.all { HayCastGuestPolicy.create(it,1,1)!=null })
    }

    @Test fun onlyBasicRemoteRoutesAndActionsAllowed() {
        listOf("/status","/command","/disconnect").forEach { assertTrue(HayCastGuestPolicy.allowsPath(it)) }
        listOf("/text","/tap","/swipe","/screen","/notification-summary","/transfer/status").forEach { assertFalse(HayCastGuestPolicy.allowsPath(it)) }
        listOf("up","down","ok","back","home","vol_up","vol_down","digit_0","digit_9").forEach { assertTrue(HayCastGuestPolicy.allowsAction(it)) }
        listOf("power","menu","quick_settings","apps","open_haybook","axis_l_1_1","digit_10","__proto__").forEach { assertFalse(HayCastGuestPolicy.allowsAction(it)) }
    }
}
