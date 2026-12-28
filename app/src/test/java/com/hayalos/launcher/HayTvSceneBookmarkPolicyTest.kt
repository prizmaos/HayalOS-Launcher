package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test
import com.hayalos.launcher.HayTvSceneBookmarkPolicy.Bookmark
import com.hayalos.launcher.HayTvSceneBookmarkPolicy.Playback
import com.hayalos.launcher.HayTvSceneBookmarkPolicy.Scope

class HayTvSceneBookmarkPolicyTest {
    private val policy = HayTvSceneBookmarkPolicy
    private val key = policy.mediaKey("source", "episode", "episode")!!
    private val scope = Scope(key, Any())
    private val playback = Playback(scope, 12_500L, 120_000L)

    @Test fun opaqueIdentitySeparatesSourceContentAndKind() {
        assertTrue(key.matches(Regex("[0-9a-f]{64}")))
        assertEquals(key, policy.mediaKey("source", "episode", "episode"))
        assertNotEquals(key, policy.mediaKey("different", "episode", "episode"))
        assertNotEquals(key, policy.mediaKey("source", "episode", "movie"))
        assertNotEquals(policy.mediaKey("a", "bc", "movie"), policy.mediaKey("ab", "c", "movie"))
        for (kind in listOf("live", "series", "radio")) assertNull(policy.mediaKey("source", "item", kind))
        assertNull(policy.mediaKey("external-share", "item", "movie"))
        assertNull(policy.mediaKey("source", "", "movie"))
    }

    @Test fun capturedTimeIsStableAndStaleOrEndedDraftRejected() {
        val mark = policy.create(playback, playback.copy(positionMs = 25_000L), "  Açılış  ")!!
        assertEquals(12_500L, mark.positionMs)
        assertEquals("Açılış", mark.note)
        assertNull(policy.create(playback, playback.copy(scope = Scope(key, Any())), "new preparation"))
        assertNull(policy.create(playback, playback.copy(durationMs = 60_000L), "changed length"))
        assertNull(policy.create(playback.copy(positionMs = playback.durationMs), playback, "end"))
        assertNull(policy.create(playback, playback, "unsafe\ncontrol"))
        assertNull(policy.create(playback, playback, "a".repeat(policy.MAX_NOTE + 1)))
    }

    @Test fun jumpChecksDurationIdentityAndBoundsButWorksAtNaturalEnd() {
        val mark = policy.create(playback, playback, "")!!
        assertTrue(policy.canJump(mark, playback.copy(positionMs = playback.durationMs)))
        assertFalse(policy.canJump(mark, playback.copy(durationMs = 60_000L)))
        assertFalse(policy.canJump(mark, playback.copy(scope = Scope(policy.mediaKey("other","item","movie")!!,Any()))))
        assertFalse(policy.canJump(mark, playback.copy(positionMs = -1)))
        assertFalse(policy.canJump(mark.copy(positionMs = mark.durationMs), playback))
    }

    @Test fun storageLimitsAndAccidentalDuplicateAreRejected() {
        val mark = policy.create(playback, playback, "")!!
        assertTrue(policy.canAdd(emptyList(), mark))
        assertFalse(policy.canAdd(listOf(mark), mark.copy(positionMs = mark.positionMs + 999)))
        assertTrue(policy.canAdd(listOf(mark), mark.copy(positionMs = mark.positionMs + 1000)))
        val full = (0 until policy.MAX_PER_CONTENT).map { mark.copy(positionMs = it * 1000L) }
        assertFalse(policy.canAdd(full, mark.copy(positionMs = 100_000L)))
        val total = (0 until policy.MAX_TOTAL).map { i ->
            Bookmark(policy.mediaKey("source", "item$i", "movie")!!, 0, 120_000, "")
        }
        assertFalse(policy.canAdd(total, mark))
        assertEquals("01:01:01", policy.timestamp(3_661_000))
    }
}
