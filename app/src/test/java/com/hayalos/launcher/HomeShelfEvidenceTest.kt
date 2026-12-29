package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HomeShelfEvidenceTest {
    @Test fun initialBaselineAndExactObservedIds(){
        val a=HomeShelfEvidence.fingerprint("source","one","movie")!!
        val b=HomeShelfEvidence.fingerprint("source","two","movie")!!
        val otherSource=HomeShelfEvidence.fingerprint("other","one","movie")!!
        assertNotEquals(a,b);assertNotEquals(a,otherSource)
        val initial=HomeShelfEvidence.observe(null,setOf(a),1000)
        assertTrue(initial.newIds.isEmpty())
        val later=HomeShelfEvidence.observe(initial.updated,setOf(a,b),2000)
        assertEquals(setOf(b),later.newIds)
        assertEquals(later.updated,HomeShelfEvidence.decode(HomeShelfEvidence.encode(later.updated)))
        val expired=HomeShelfEvidence.observe(later.updated,setOf(a,b),2000+HomeShelfEvidence.WINDOW_MS)
        assertTrue(expired.newIds.isEmpty())
    }
    @Test fun noUnboundedOrCorruptTracking(){
        val over=(0..HomeShelfEvidence.MAX_IDS).map{"id"+it}.toSet()
        assertTrue(HomeShelfEvidence.observe(null,over,1000).updated.saturated)
        assertTrue(HomeShelfEvidence.decode("corrupt")!!.saturated)
        assertNull(HomeShelfEvidence.fingerprint("s","","movie"))
    }
    @Test fun labelsDoNotConfuseArtworkWithPlayback(){
        val p=MediaShelfStatusPolicy
        assertEquals("Yeni",p.label(false,false,0,0,newlyObserved=true)?.text)
        assertNull(p.artworkFailure(null,false))
        assertEquals("Görsel yüklenemedi",p.artworkFailure(null,true)?.description)
        val recording=p.label(false,false,0,0,recording=true)
        assertEquals("● Kayıt · !",p.artworkFailure(recording,true)?.text)
    }
}
