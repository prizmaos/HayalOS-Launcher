package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationReadSyncPolicyTest {

    @Test
    fun hashesKeysWithoutLeakingRawText() {
        val raw = "0|com.example.chat|1234|secret-message|10001"
        val hash = NotificationReadSyncPolicy.hashKey(raw)
        assertEquals(64, hash.length)
        assertFalse(hash.contains("chat"))
        assertFalse(hash.contains("secret"))
        assertEquals(hash, NotificationReadSyncPolicy.hashKey(raw))
        assertNotEquals(hash, NotificationReadSyncPolicy.hashKey(raw + "x"))
    }

    @Test
    fun mergesDeterministicallyUsingLastWriteWinsAndReadTieBreak() {
        val h1 = NotificationReadSyncPolicy.hashKey("k1")
        val h2 = NotificationReadSyncPolicy.hashKey("k2")
        val h3 = NotificationReadSyncPolicy.hashKey("k3")

        val local = listOf(
            NotificationReadSyncPolicy.Entry(h1, read = false, updatedAt = 100L),
            NotificationReadSyncPolicy.Entry(h2, read = true, updatedAt = 300L),
            NotificationReadSyncPolicy.Entry(h3, read = false, updatedAt = 200L)
        )
        val remote = listOf(
            NotificationReadSyncPolicy.Entry(h1, read = true, updatedAt = 150L),
            NotificationReadSyncPolicy.Entry(h2, read = false, updatedAt = 250L),
            NotificationReadSyncPolicy.Entry(h3, read = true, updatedAt = 200L)
        )

        val merged = NotificationReadSyncPolicy.merge(local, remote).associateBy { it.keyHash }
        assertTrue(merged.getValue(h1).read)
        assertTrue(merged.getValue(h2).read)
        assertTrue("Exact timestamp tie should prefer read=true", merged.getValue(h3).read)
    }

    @Test
    fun appliesMergedStatesOnlyToMatchingActiveKeys() {
        val merged = listOf(
            NotificationReadSyncPolicy.Entry(NotificationReadSyncPolicy.hashKey("a"), read = true, updatedAt = 10L),
            NotificationReadSyncPolicy.Entry(NotificationReadSyncPolicy.hashKey("b"), read = false, updatedAt = 10L)
        )
        val next = NotificationReadSyncPolicy.applyToReadKeys(
            activeKeys = listOf("a", "b", "c"),
            currentReadKeys = setOf("b", "c"),
            merged = merged
        )
        assertEquals(setOf("a", "c"), next)
    }

    @Test
    fun encodesAndStrictlyRejectsMalformedPayloads() {
        val entries = listOf(
            NotificationReadSyncPolicy.Entry(NotificationReadSyncPolicy.hashKey("n1"), read = true, updatedAt = 5000L),
            NotificationReadSyncPolicy.Entry(NotificationReadSyncPolicy.hashKey("n2"), read = false, updatedAt = 4000L)
        )
        val wire = NotificationReadSyncPolicy.encode(entries)
        assertEquals(entries, NotificationReadSyncPolicy.decode(wire))

        assertNull(NotificationReadSyncPolicy.decode("not-a-hash|1|100"))
        assertNull(NotificationReadSyncPolicy.decode("${NotificationReadSyncPolicy.hashKey("n1")}|2|100"))
        assertNull(NotificationReadSyncPolicy.decode("${NotificationReadSyncPolicy.hashKey("n1")}|1|-5"))
        assertNull(NotificationReadSyncPolicy.decode("x".repeat(NotificationReadSyncPolicy.MAX_PAYLOAD_BYTES + 1)))
    }
}
