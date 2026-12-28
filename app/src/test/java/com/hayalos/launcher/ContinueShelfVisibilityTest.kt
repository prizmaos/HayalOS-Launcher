package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class ContinueShelfVisibilityTest {
    @Test fun providerAndIptvIdentitiesAreDistinctAndStable() {
        val providerA = ContinueShelfVisibility.identity("tv:42","app.a","","")
        assertNotEquals(providerA, ContinueShelfVisibility.identity("tv:42","app.b","",""))
        val iptv = ContinueShelfVisibility.identity("watch:42","","source","42")
        assertEquals(iptv, ContinueShelfVisibility.identity("different","","source","42"))
        assertNotEquals(iptv, ContinueShelfVisibility.identity("watch:42","","source2","42"))
        assertTrue(iptv.matches(Regex("[0-9a-f]{64}")))
    }

    @Test fun hidingOneEntryDoesNotRemoveOtherEntriesOrChangeOriginalList() {
        val a = MosaicMediaEntry("tv:42","One","","","app.a","tv",0L)
        val b = MosaicMediaEntry("tv:42","Two","","","app.b","tv",0L)
        val list = listOf(a,b)
        val hidden = ContinueShelfVisibility.hide(emptySet(), ContinueShelfVisibility.identity(a))
        assertEquals(listOf(b), ContinueShelfVisibility.visible(list,hidden))
        assertEquals(list, ContinueShelfVisibility.visible(list,emptySet()))
        assertEquals(2,list.size)
    }

    @Test fun invalidOrExcessHiddenKeysCannotGrowStorage() {
        val max = (1..ContinueShelfVisibility.MAX_HIDDEN).map { ContinueShelfVisibility.identity(it.toString(),"p","","") }.toSet()
        assertEquals(max, ContinueShelfVisibility.hide(max,ContinueShelfVisibility.identity("additional","p","","")))
        assertTrue(ContinueShelfVisibility.normalize(listOf("private url", "bad")).isEmpty())
        assertEquals(max, ContinueShelfVisibility.normalize(max + ContinueShelfVisibility.identity("additional","p","","")))
    }
}
