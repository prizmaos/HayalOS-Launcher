package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationCenterPolicyBurstTest {

    private data class Item(val key: String, val pkg: String, val category: String)

    @Test
    fun collapsesOnlyConsecutiveSamePackageAndCategoryAlerts() {
        val rows = listOf(
            Item("1", "com.chat", "COMMUNICATION"),
            Item("2", "com.chat", "COMMUNICATION"),
            Item("3", "com.chat", "CALL"),
            Item("4", "com.sys", "SYSTEM"),
            Item("5", "com.chat", "COMMUNICATION")
        )
        val groups = NotificationCenterPolicy.groupConsecutive(
            rows,
            packageOf = { it.pkg },
            categoryOf = { it.category },
            keyOf = { it.key }
        )
        assertEquals(4, groups.size)
        assertEquals(2, groups[0].count)
        assertEquals("1", groups[0].head.key)
        assertEquals(1, groups[1].count)
        assertEquals(1, groups[2].count)
        assertEquals(1, groups[3].count)
    }

    @Test
    fun returnsEmptyForEmptyInput() {
        val groups = NotificationCenterPolicy.groupConsecutive(
            emptyList<Item>(),
            packageOf = { it.pkg },
            categoryOf = { it.category },
            keyOf = { it.key }
        )
        assertEquals(0, groups.size)
    }
}
