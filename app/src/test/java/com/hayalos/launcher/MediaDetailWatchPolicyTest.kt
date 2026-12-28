package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class MediaDetailWatchPolicyTest{
    @Test fun progressOnlyFromValidRealDuration(){
        assertEquals("İzleme • %50",MediaDetailWatchPolicy.badge(60_000,120_000))
        assertEquals("Sonuna yakın • %96",MediaDetailWatchPolicy.badge(115_200,120_000))
        assertNull(MediaDetailWatchPolicy.badge(10_000,120_000))
        assertNull(MediaDetailWatchPolicy.badge(60_000,0))
        assertNull(MediaDetailWatchPolicy.badge(999_999,120_000))
    }
}
