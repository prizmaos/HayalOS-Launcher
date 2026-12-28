package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test

class HayTvNextEpisodePolicyTest {
    private val p = HayTvNextEpisodePolicy
    private val a = HayTvNextEpisodePolicy.Ref("one","series","1")
    private val b = HayTvNextEpisodePolicy.Ref("one","series","2")
    private val another = HayTvNextEpisodePolicy.Ref("two","series","2")
    private val c = HayTvNextEpisodePolicy.Ref("one","series","3")
    private val mixed = listOf(a, another, b, c)
    private fun offer() = p.offer(a, mixed, 7, "MAIN", 1000L, 10, emptySet())!!
    @Test fun fallbackSeriesIdentityMatchesParent() {
        assertEquals("abc",p.seriesIdentity("stremio:series:abc",""))
        assertEquals("42",p.seriesIdentity("42",""))
        assertEquals("explicit",p.seriesIdentity("stremio:series:abc","explicit"))
    }
    @Test fun respectsActualSeriesOrderAndNeverWraps() {
        assertEquals(b, offer().next)
        assertNull(p.offer(c,mixed,7,"MAIN",1000,10,emptySet()))
        assertNull(p.offer(a,listOf(a,b,b),7,"MAIN",1000,10,emptySet()))
        assertNull(p.offer(a,mixed,7,"MAIN",1000,10,setOf(b.key)))
    }
    @Test fun countdownIsBoundedAndMonotonic() {
        val o = offer()
        assertEquals(11000L,o.deadline)
        assertEquals(10,p.remaining(o,1000))
        assertEquals(1,p.remaining(o,10001))
        assertEquals(0,p.remaining(o,11000))
        assertEquals(10,p.normalizedDelay(-1))
        assertEquals(5,p.nextDelay(20))
    }
    @Test fun freshStateMustMatchOfferAndTarget() {
        val o=offer()
        fun current(g:Int=7,profile:String="MAIN", ended:Boolean=true, available:Boolean=true, locks:Set<String> = emptySet(), refs:List<HayTvNextEpisodePolicy.Ref> = mixed, ref:HayTvNextEpisodePolicy.Ref?=a) =
            p.resolve(o,ref,refs,g,profile,ended,available,locks)
        assertEquals(b,current())
        assertNull(current(g=8))
        assertNull(current(profile="CHILD"))
        assertNull(current(ended=false))
        assertNull(current(available=false))
        assertNull(current(locks=setOf(b.key)))
        assertNull(current(refs=listOf(a,c)))
        assertNull(current(ref=another))
    }
}
