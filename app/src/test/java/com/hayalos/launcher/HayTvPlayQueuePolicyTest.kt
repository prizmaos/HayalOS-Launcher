package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayTvPlayQueuePolicyTest {
    private fun key(n:Int)=n.toString(16).padStart(64,'0')
    @Test fun optInAndDistinctBound(){
        val empty=HayTvPlayQueuePolicy.State()
        assertFalse(empty.enabled)
        assertFalse(empty.autoNext)
        assertNull(HayTvPlayQueuePolicy.add(empty,key(1)))
        val enabled=empty.copy(enabled=true)
        val one=HayTvPlayQueuePolicy.add(enabled,key(1))!!
        assertNull(HayTvPlayQueuePolicy.add(one,key(1)))
        assertFalse(HayTvPlayQueuePolicy.valid(one.copy(keys=listOf("content://private"))))
    }
    @Test fun moveAndStrictNext(){
        val state=HayTvPlayQueuePolicy.State(true,true,listOf(key(1),key(2),key(3)))
        assertEquals(key(2),HayTvPlayQueuePolicy.next(state,key(1)))
        assertNull(HayTvPlayQueuePolicy.next(state.copy(autoNext=false),key(1)))
        assertNull(HayTvPlayQueuePolicy.next(state,key(3)))
        assertEquals(listOf(key(2),key(1),key(3)),HayTvPlayQueuePolicy.move(state,key(2),-1)?.keys)
        assertEquals(state.keys,HayTvPlayQueuePolicy.move(state,key(1),1)?.let{HayTvPlayQueuePolicy.move(it,key(1),-1)?.keys})
    }
    @Test fun fingerprintChangesAndNeverContainsURI(){
        val a=HayTvPlayQueuePolicy.fingerprint("film",listOf("source","https://u:p@host/a","m1"))!!
        val b=HayTvPlayQueuePolicy.fingerprint("film",listOf("source","https://u:p@host/b","m1"))!!
        assertNotEquals(a,b)
        assertTrue(a.matches(Regex("[a-f0-9]{64}")))
        assertNull(HayTvPlayQueuePolicy.fingerprint("unknown",listOf("x")))
    }
    @Test fun changedQueueOrGenerationStopsAdvance(){
        val state=HayTvPlayQueuePolicy.State(true,true,listOf(key(1),key(2)))
        assertTrue(HayTvPlayQueuePolicy.canAdvance(state,state,key(1),key(1),7,7,true))
        assertFalse(HayTvPlayQueuePolicy.canAdvance(state,state,key(1),key(1),7,8,true))
        assertFalse(HayTvPlayQueuePolicy.canAdvance(state,state.copy(keys=state.keys.reversed()),key(1),key(1),7,7,true))
        assertFalse(HayTvPlayQueuePolicy.canAdvance(state,state,key(1),key(1),7,7,false))
    }
}
