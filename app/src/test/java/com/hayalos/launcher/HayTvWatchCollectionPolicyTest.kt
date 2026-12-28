package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvWatchCollectionPolicyTest {
    private val p = HayTvWatchCollectionPolicy
    private val id = "00000000-0000-0000-0000-000000000001"
    private val a = p.contentKey("src", "m3u", "https://example.invalid/catalog", "user", "movie", "film-1")!!
    private val b = p.contentKey("src", "m3u", "https://example.invalid/catalog", "user", "series", "film-1")!!
    @Test fun stableReferenceIsOpaqueAndSourceScoped() {
        assertEquals(64,a.length)
        assertNotEquals(a,b)
        assertNotEquals(a,p.contentKey("src", "m3u", "https://example.invalid/other", "user", "movie","film-1"))
        assertNotEquals(a,p.contentKey("src", "m3u", "https://example.invalid/catalog", "other", "movie","film-1"))
        assertNull(p.contentKey("src", "m3u", "https://example.invalid/catalog", "user", "radio","film-1"))
        assertNull(p.contentKey("src", "m3u", "https://example.invalid/catalog", "user", "movie",""))
    }
    @Test fun validatesRecordAndUniqueNamesAndBoundaries() {
        val record=HayTvWatchCollectionPolicy.Collection(id,"Aile filmleri",listOf(a,b))
        assertTrue(p.valid(listOf(record)))
        assertFalse(p.valid(listOf(record.copy(items=listOf(a,a)))))
        assertFalse(p.valid(listOf(record.copy(name=""))))
        assertFalse(p.valid(listOf(record.copy(items=listOf("http://example.invalid")))))
        assertFalse(p.valid(listOf(record,record.copy(id="00000000-0000-0000-0000-000000000002",name="AİLE FİLMLERİ"))))
        assertEquals(null,p.add(record,a))
        assertEquals(listOf(a),p.remove(record,b)?.items)
        assertEquals(null,p.remove(record,"bogus"))
    }
    @Test fun normalizedTurkishSearchMatchesAccents() {
        assertTrue(p.matches("İstanbul Çiçekleri", "istanbul cicek"))
        assertFalse(p.matches("İstanbul Çiçekleri", "ankara"))
    }
    @Test fun renamePreservesItemIdentityAndRejectsInvalidName() {
        val record = HayTvWatchCollectionPolicy.Collection(id, "Aile filmleri", listOf(a,b))
        assertEquals(record.copy(name="Hafta sonu"), p.rename(record, " Hafta sonu "))
        assertNull(p.rename(record, ""))
        assertNull(p.rename(record, "a".repeat(p.MAX_NAME + 1)))
        assertNull(p.rename(record, "a\nb"))
    }
    @Test fun moveChangesOnlyPositionAndRejectsEdges() {
        val record = HayTvWatchCollectionPolicy.Collection(id, "Aile filmleri", listOf(a,b))
        assertEquals(record.copy(items=listOf(b,a)), p.move(record,a,1))
        assertEquals(record.copy(items=listOf(b,a)), p.move(record,b,-1))
        assertNull(p.move(record,a,-1))
        assertNull(p.move(record,b,1))
        assertNull(p.move(record,a,2))
        assertNull(p.move(record,"missing",1))
    }
}
