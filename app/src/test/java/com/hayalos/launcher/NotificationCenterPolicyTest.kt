package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class NotificationCenterPolicyTest {
    private data class Row(val key: String, val pkg: String, val version: Int = 1)
    private val a = Row("a", "one")
    private val b = Row("b", "one")
    private val c = Row("c", "two")
    private val rows = listOf(a, b, c)

    @Test fun packageAndReadFiltersIntersectAndRetainInputOrder() {
        fun select(pkg: String?, mode: NotificationCenterPolicy.ReadFilter) =
            NotificationCenterPolicy.filter(rows, pkg, mode, { it.pkg }, { it.key }, { it in setOf("b", "c") })
        assertEquals(listOf(a), select("one", NotificationCenterPolicy.ReadFilter.UNREAD))
        assertEquals(listOf(b), select("one", NotificationCenterPolicy.ReadFilter.READ))
        assertEquals(listOf(b, c), select(null, NotificationCenterPolicy.ReadFilter.READ))
        assertEquals(rows, select(null, NotificationCenterPolicy.ReadFilter.ALL))
        assertEquals(emptyList<Row>(), select("unknown", NotificationCenterPolicy.ReadFilter.ALL))
    }

    @Test fun markUnreadOnlyChangesKnownReadFlag() {
        val store = NotificationStateStore(initialReadKeys = setOf("a", "b"))
        assertTrue(store.markUnread("a"))
        assertFalse(store.isRead("a"))
        assertTrue(store.isRead("b"))
        assertFalse(store.markUnread("unknown"))
    }

    @Test fun staleQueueIsRecheckedAndNewestSnapshotWins() {
        val updated = a.copy(version = 2)
        val eligible = setOf(updated, c)
        assertEquals(listOf(updated, c), NotificationCenterPolicy.reconcileQueue(
            listOf(a, b), listOf(updated, c), { it.key }, { it in eligible }
        ))
        assertEquals(emptyList<Row>(), NotificationCenterPolicy.reconcileQueue(
            listOf(a, b), emptyList<Row>(), { it.key }, { false }
        ))
    }

    @Test fun queueRetainsOnlyLastTwentyCurrentDistinctNotices() {
        val many = (1..35).map { Row(it.toString(), "app") }
        assertEquals(many.takeLast(20), NotificationCenterPolicy.reconcileQueue(
            many.take(10), many.drop(10), { it.key }, { true }
        ))
    }
    @Test fun timeFilterRejectsFutureAndInvalidTimestampAndIncludesBoundary() {
        val now=100_000_000L
        assertTrue(NotificationCenterPolicy.inTimeWindow(now-3_600_000L,now,1L))
        assertFalse(NotificationCenterPolicy.inTimeWindow(now-3_600_001L,now,1L))
        assertFalse(NotificationCenterPolicy.inTimeWindow(now+1,now,null))
        assertFalse(NotificationCenterPolicy.inTimeWindow(0,now,null))
        assertTrue(NotificationCenterPolicy.inTimeWindow(1,now,null))
    }

    @Test fun sourceGroupingPreservesNewestGroupAndOrderWithinGroup() {
        assertEquals(listOf(a,b,c),NotificationCenterPolicy.groupBySource(listOf(a,c,b)){it.pkg})
    }

    @Test fun metadataRetentionOnlyAllowsExplicitSupportedDurations() {
        assertEquals(0,NotificationCenterPolicy.cacheHours(-1))
        assertEquals(0,NotificationCenterPolicy.cacheHours(72))
        assertEquals(24,NotificationCenterPolicy.cacheHours(24))
        assertEquals(168,NotificationCenterPolicy.cacheHours(168))
    }
}
