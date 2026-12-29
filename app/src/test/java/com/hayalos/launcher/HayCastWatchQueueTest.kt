package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayCastWatchQueueTest {
    @Test fun verifiedPerSenderQueueNeverDispatchesBeforeOwnerSelection() {
        var now=1000L;var serial=0
        val queue=HayCastWatchQueue({now},{"00000000-0000-0000-0000-"+(++serial).toString().padStart(12,'0')})
        val a=HayCastWatchGrant();val b=HayCastWatchGrant()
        val sent=mutableListOf<String>()
        fun active(grant:HayCastWatchGrant)=grant===a||grant===b
        val first=queue.propose(a,"https://example.test/media.mp4","Video A",{true})
        assertEquals(HayCastWatchQueue.Status.PENDING,first.first)
        assertTrue(sent.isEmpty())
        assertEquals(HayCastWatchQueue.Status.DENIED,queue.status(b,first.second!!,{true}))
        assertEquals(HayCastWatchQueue.Status.RATE_LIMIT,queue.propose(a,"https://example.test/second.mp4","",{true}).first)
        now+=3000
        val second=queue.propose(b,"https://example.test/second.mp4","Video B",{true})
        assertEquals(HayCastWatchQueue.Status.PENDING,second.first)
        assertTrue(queue.move(second.second!!,-1,{true},::active))
        assertEquals(second.second,queue.ownerPending({true},::active).first().id)
        assertFalse(queue.select(first.second!!,{false},::active){sent.add(it);true})
        assertTrue(sent.isEmpty())
        assertFalse(queue.select(first.second!!,{true},::active){false})
        assertEquals(HayCastWatchQueue.Status.PENDING,queue.status(a,first.second!!,{true}))
        assertTrue(queue.select(first.second!!,{true},::active){sent.add(it);true})
        assertEquals(listOf("https://example.test/media.mp4"),sent)
        assertEquals(HayCastWatchQueue.Status.SELECTED,queue.status(a,first.second!!,{true}))
        assertFalse(queue.select(first.second!!,{true},::active){sent.add(it);true})
        queue.revoke(b)
        assertTrue(queue.ownerPending({true},::active).isEmpty())
    }

    @Test fun expiresAndRejectsUnsafeEndpointBeforeAnyDispatch() {
        var now=1000L;var serial=0
        val queue=HayCastWatchQueue({now},{"00000000-0000-0000-0000-"+(++serial).toString().padStart(12,'0')})
        val grant=HayCastWatchGrant()
        listOf("file:///private/movie.mp4","http://user:pass@example.test/v","http://127.0.0.1/admin","http://169.254.169.254/latest/meta-data","https://example.test/a b","https://example.test:99999/v").forEach{url->
            assertNull(HayCastWatchQueue.validEndpoint(url))
        }
        val made=queue.propose(grant,"https://example.test/video.m3u8","",{true})
        now+=HayCastWatchQueue.TTL_MS
        assertEquals(HayCastWatchQueue.Status.EXPIRED,queue.status(grant,made.second!!,{true}))
        assertFalse(queue.select(made.second!!,{true},{true}){fail("expired proposal dispatched");true})
    }
}
