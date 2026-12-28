package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HomeLayoutLockPolicyTest {
    @Test fun normalEditsAreBlockedButExplicitResetRemainsAvailable() {
        assertTrue(HomeLayoutLockPolicy.canEdit(false,false))
        assertFalse(HomeLayoutLockPolicy.canEdit(true,false))
        assertTrue(HomeLayoutLockPolicy.canEdit(true,true))
    }
    @Test fun profileCannotUnlockOwnerLayout() {
        assertTrue(HomeLayoutLockPolicy.canToggle("MAIN"))
        assertFalse(HomeLayoutLockPolicy.canToggle("CHILD"))
        assertFalse(HomeLayoutLockPolicy.canToggle("GUEST"))
    }
}
