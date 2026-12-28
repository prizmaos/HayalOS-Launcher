package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvHistoryScopeTest {
    @Test fun existingMainKeysRemainCompatibleAndChildUsesDifferentKeys() {
        assertEquals("recent_entries_ordered", HayTvHistoryScope.recentKey("MAIN"))
        assertEquals("last_successful_entry", HayTvHistoryScope.lastKey("MAIN"))
        assertEquals("home_watch_history_v1", HayTvHistoryScope.historyKey("MAIN"))
        assertEquals("resume_source_item", HayTvHistoryScope.resumeKey("MAIN", "source", "item"))
        assertNotEquals(HayTvHistoryScope.recentKey("MAIN"), HayTvHistoryScope.recentKey("CHILD"))
        assertNotEquals(HayTvHistoryScope.lastKey("MAIN"), HayTvHistoryScope.lastKey("CHILD"))
        assertNotEquals(HayTvHistoryScope.historyKey("MAIN"), HayTvHistoryScope.historyKey("CHILD"))
        assertNotEquals(HayTvHistoryScope.resumeKey("MAIN","source","item"), HayTvHistoryScope.resumeKey("CHILD","source","item"))
    }

    @Test fun guestAndUnknownProfileHaveNoPersistentKeys() {
        for (profile in listOf("GUEST", "", "unknown")) {
            assertNull(HayTvHistoryScope.recentKey(profile))
            assertNull(HayTvHistoryScope.lastKey(profile))
            assertNull(HayTvHistoryScope.historyKey(profile))
            assertNull(HayTvHistoryScope.resumeKey(profile,"source","item"))
            assertFalse(HayTvHistoryScope.mayReadDeviceHistory(profile))
        }
        assertTrue(HayTvHistoryScope.mayReadDeviceHistory("MAIN"))
        assertFalse(HayTvHistoryScope.mayReadDeviceHistory("CHILD"))
    }

    @Test fun childResumeKeysAreHashScopedAndUnambiguous() {
        val a = HayTvHistoryScope.resumeKey("CHILD", "a_b", "c")!!
        val b = HayTvHistoryScope.resumeKey("CHILD", "a", "b_c")!!
        assertNotEquals(a,b)
        assertTrue(a.matches(Regex("child_resume_v2_[0-9a-f]{64}")))
        assertEquals(a,HayTvHistoryScope.resumeKey("CHILD","a_b","c"))
        assertNull(HayTvHistoryScope.resumeKey("CHILD","","item"))
        assertNull(HayTvHistoryScope.resumeKey("MAIN","source",""))
    }
}
