package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppDetailFactsTest {
    @Test fun countsOnlyGrantedBitAndUniqueVisiblePermissions() {
        assertEquals(
            AppDetailFacts.PermissionCounts(3, 2),
            AppDetailFacts.permissionCounts(
                arrayOf("camera", "location", "audio", "camera", ""),
                intArrayOf(2, 0, 3, 2, 2), 2
            )
        )
    }

    @Test fun distinguishesNoPermissionsFromMissingOrMismatchedFlags() {
        assertEquals(AppDetailFacts.PermissionCounts(0, 0), AppDetailFacts.permissionCounts(null, null, 2))
        assertNull(AppDetailFacts.permissionCounts(arrayOf("camera"), null, 2))
        assertNull(AppDetailFacts.permissionCounts(arrayOf("camera"), intArrayOf(2, 0), 2))
        assertNull(AppDetailFacts.permissionCounts(null, intArrayOf(2), 2))
    }
}
