package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class AppLaunchOutcomeTest {
    @Test fun noSuccessfulLaunchRecovery() {
        assertFalse(AppLaunchOutcome.REQUESTED.canRecover)
        assertTrue(AppLaunchOutcome.NO_ENTRY.canRecover)
        assertTrue(AppLaunchOutcome.BLOCKED.canRecover)
        assertTrue(AppLaunchOutcome.FAILED.canRecover)
        assertEquals(4,AppLaunchOutcome.values().map{it.title}.distinct().size)
    }
}
