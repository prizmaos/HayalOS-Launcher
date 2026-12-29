package com.hayalos.launcher

import androidx.media3.common.MimeTypes
import org.junit.Assert.*
import org.junit.Test

class HayTvZapMimeMemoryTest {
    private val source=IptvSource("s","Test","m3u","https://example.test/list",customHeaders="Authorization: test-token")
    private val mime=MimeTypes.APPLICATION_M3U8
    private fun key(id:String="a",url:String="https://example.test/live",s:IptvSource=source)=HayTvZapMimeMemory.key(id,url,s)
    @Test fun exactSourceUrlAndIdentityAndTtl(){
        val cache=HayTvZapMimeMemory(2)
        cache.record(key(),mime,100)
        assertEquals(mime,cache.read(key(),60_099))
        assertNull(cache.read(key(),60_100))
        cache.record(key(),mime,100)
        assertNull(cache.read(key("b"),101))
        assertNull(cache.read(key(url="https://example.test/live?new"),101))
        assertNull(cache.read(key(s=source.copy(customHeaders="Authorization: new")),101))
        assertNull(cache.read(key(s=source.copy(timeoutSeconds=30)),101))
        assertNull(cache.read(key(),99))
    }
    @Test fun recordsOnlyRealKnownMimeAndBoundedLru(){
        val cache=HayTvZapMimeMemory(2)
        cache.record(key("a"),null,1)
        cache.record(key("b"),"text/html",1)
        assertNull(cache.read(key("a"),2));assertNull(cache.read(key("b"),2))
        cache.record(key("a"),mime,10);cache.record(key("b"),MimeTypes.APPLICATION_MPD,11)
        assertEquals(mime,cache.read(key("a"),12))
        cache.record(key("c"),mime,13)
        assertNull(cache.read(key("b"),14));assertEquals(mime,cache.read(key("a"),14))
        cache.clear();assertNull(cache.read(key("c"),15))
    }
}
