package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayCastLocalMediaLinkPolicyTest {
    @Test fun privateSameSubnetDirectMediaOnly() {
        val tv="192.168.1.3"
        assertEquals("http://192.168.1.4:8080/video.mp4",HayCastLocalMediaLinkPolicy.approvedLink("http://192.168.1.4:8080/video.mp4",tv))
        listOf("http://192.168.2.4/video.mp4","http://192.168.1.3/video.mp4","http://192.168.1.4/video.mp4?secret=1","http://192.168.1.4/admin","http://127.0.0.1/video.mp4","http://192.168.1.04/video.mp4","http://user@192.168.1.4/video.mp4","http://192.168.1.4/video.m3u8").forEach {
            assertNull(it,HayCastLocalMediaLinkPolicy.approvedLink(it,tv))
        }
    }
}
