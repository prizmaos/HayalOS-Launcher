package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class HayBookOwnerFamilyAndProtectedProgressTest{
    private val a="00000000-0000-0000-0000-000000000001"
    private val b="00000000-0000-0000-0000-000000000002"
    @Test fun sharedOwnerListRequiresExistingReferenceAndExplicitMark(){
        val p=HayBookOwnerFamilyPolicy.Plan("2026-12-28")
        assertNull(HayBookOwnerFamilyPolicy.toggle(p,a,emptySet()))
        assertNull(HayBookOwnerFamilyPolicy.toggle(p,"../book",setOf("../book")))
        val added=HayBookOwnerFamilyPolicy.toggle(p,a,setOf(a))!!
        assertEquals(setOf(a),added.selected)
        assertEquals(0,HayBookOwnerFamilyPolicy.progress(added,setOf(a)))
        assertNull(HayBookOwnerFamilyPolicy.mark(added,b,setOf(b),true))
        val marked=HayBookOwnerFamilyPolicy.mark(added,a,setOf(a),true)!!
        assertEquals(1,HayBookOwnerFamilyPolicy.progress(marked,setOf(a)))
        assertEquals(0,HayBookOwnerFamilyPolicy.progress(marked,emptySet()))
        val next=HayBookOwnerFamilyPolicy.normalizeWeek(marked,"2027-01-04")!!
        assertEquals(setOf(a),next.selected)
        assertTrue(next.marked.isEmpty())
        assertEquals("2026-12-28",HayBookOwnerFamilyPolicy.week(LocalDate.of(2026,12,30)))
    }
    @Test fun protectedEnvelopeBoundsAndPasswordPolicy(){
        assertEquals(75,HayBookProtectedProgressCodec.MIN_BYTES)
        assertEquals(4_000_074,HayBookProtectedProgressCodec.MAX_BYTES)
        assertFalse(HayBookProtectedProgressCodec.sizeValid(74))
        assertFalse(HayBookProtectedProgressCodec.sizeValid(4_000_075))
        assertTrue(HayBookProtectedProgressCodec.isProtectedName("HayBook-ilerleme.HAYSECURE"))
        assertFalse(HayBookProtectedProgressCodec.isProtectedName("HayBook-ilerleme.bin"))
        assertTrue(HayBookProtectedProgressCodec.isProtectedName("HayBook-ilerleme.haysecure ."))
        assertTrue(HayBookProtectedProgressCodec.isProtectedName("a".repeat(110)+".haysecure"+".bin"))
        assertFalse(HayBookProtectedProgressCodec.validPassword("short".toCharArray()))
        assertTrue(HayBookProtectedProgressCodec.validPassword("book-club-passphrase".toCharArray()))
    }
}
