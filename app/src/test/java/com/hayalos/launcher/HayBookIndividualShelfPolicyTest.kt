package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookIndividualShelfPolicyTest{
    @Test fun perShelfSizeChangesOnlySelectedShelfAndKeepsGlobalDefault(){
        val original=HayBookShelfLayoutPrefs(width=85,height=115)
        val edited=original.withSize("favorites",HayBookShelfDimensions(115,85))
        assertEquals(HayBookShelfDimensions(115,85),edited.size("favorites"))
        assertEquals(HayBookShelfDimensions(85,115),edited.size("recent"))
        assertEquals(85,edited.width)
        assertEquals(115,edited.height)
        assertEquals(4,edited.effective("favorites").columns(5,true))
        assertEquals(6,edited.effective("recent").columns(5,true))
        assertEquals(2,edited.effective("favorites").columns(2,false))
        assertEquals(edited.heightFactor(),edited.effective("recent").heightFactor(),.001f)
        assertEquals(.85f,edited.effective("favorites").heightFactor(),.001f)
        assertTrue(edited.valid())
        assertEquals(original,edited.withSize("favorites",null))
    }
    @Test fun explicitSizeRemainsIndependentAfterGlobalEditAndCanInheritAgain(){
        val edited=HayBookShelfLayoutPrefs().withSize("catalog",HayBookShelfDimensions(100,100))
            .copy(width=115,height=85,flatBooks=true)
        assertEquals(HayBookShelfDimensions(100,100),edited.size("catalog"))
        assertEquals(HayBookShelfDimensions(115,85),edited.size("ready"))
        assertTrue(edited.effective("catalog").flatBooks)
        assertEquals(HayBookShelfDimensions(115,85),edited.withSize("catalog",null).size("catalog"))
        assertTrue(edited.withSize("catalog",null).flatBooks)
        assertFalse(HayBookShelfLayoutPrefs().withSize("catalog",HayBookShelfDimensions(77,100)).dimensions.containsKey("catalog"))
    }
    @Test fun boundedPersistenceRoundTripAndInvalidDraftsAreRejected(){
        val p=HayBookShelfLayoutPrefs().withSize("short",HayBookShelfDimensions(85,100))
            .withSize("recent",HayBookShelfDimensions(115,85))
        assertEquals("recent:115:85,short:85:100",p.encodeDimensions())
        assertEquals(p.dimensions,HayBookShelfLayoutPrefs.decodeDimensions(p.encodeDimensions()))
        assertEquals(emptyMap<String,HayBookShelfDimensions>(),HayBookShelfLayoutPrefs.decodeDimensions(""))
        listOf("bad:100:100","recent:100:100,recent:85:115","recent:0:100","recent:100:500","recent:0100:100","recent:100:100,","recent:100","a".repeat(257)).forEach{
            assertNull(it,HayBookShelfLayoutPrefs.decodeDimensions(it))
        }
        assertFalse(p.copy(dimensions=mapOf("foreign" to HayBookShelfDimensions(100,100))).valid())
        assertFalse(p.copy(dimensions=mapOf("recent" to HayBookShelfDimensions(999,100))).valid())
        assertEquals(p,p.withSize("foreign",HayBookShelfDimensions(100,100)))
        assertEquals(p,p.withSize("recent",HayBookShelfDimensions(999,100)))
        assertEquals(9,HayBookShelfLayoutPrefs.SECTION_LABELS.size)
    }
    @Test fun realLocalShelfKeysRemainBounded(){
        assertEquals("recent",HayBookShelfLayoutPrefs.localSection("Okumaya Devam Et"))
        assertEquals("popular",HayBookShelfLayoutPrefs.localSection("En Çok Okunan"))
        assertEquals("favorites",HayBookShelfLayoutPrefs.localSection("Favoriler"))
        assertEquals("children",HayBookShelfLayoutPrefs.localSection("Çevrimdışı Türkçe masallar"))
        assertEquals("short",HayBookShelfLayoutPrefs.localSection("Kısa okuma seçkisi"))
        assertEquals("ready",HayBookShelfLayoutPrefs.localSection("İndirilenler"))
        assertEquals("",HayBookShelfLayoutPrefs.localSection("unknown"))
    }
}
