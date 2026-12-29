package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class VideoWallpaperPolicyTest {
    @Test fun boundsRejectUnsafeMedia(){
        assertTrue(VideoWallpaperPolicy.acceptable(1024,60_000,1920,1080))
        assertTrue(VideoWallpaperPolicy.acceptable(1024,1_000,1080,1920))
        assertFalse(VideoWallpaperPolicy.acceptable(0,1_000,1920,1080))
        assertFalse(VideoWallpaperPolicy.acceptable(VideoWallpaperPolicy.MAX_BYTES+1,1_000,1920,1080))
        assertFalse(VideoWallpaperPolicy.acceptable(1024,60_001,1920,1080))
        assertFalse(VideoWallpaperPolicy.acceptable(1024,1_000,1920,1920))
        assertFalse(VideoWallpaperPolicy.acceptable(1024,1_000,3840,2160))
    }
    @Test fun localNamesOnly(){
        assertTrue(VideoWallpaperPolicy.allowedName("0123456789abcdef0123456789abcdef.video"))
        listOf(null,"../x.video","https://example.invalid/file","sample.mp4","../0123456789abcdef0123456789abcdef.video").forEach{
            assertFalse(VideoWallpaperPolicy.allowedName(it))
        }
    }
    @Test fun stopsOnEveryUnsafeCondition(){
        assertTrue(VideoWallpaperPolicy.eligible(true,true,true,false))
        assertFalse(VideoWallpaperPolicy.eligible(false,true,true,false))
        assertFalse(VideoWallpaperPolicy.eligible(true,false,true,false))
        assertFalse(VideoWallpaperPolicy.eligible(true,true,false,false))
        assertFalse(VideoWallpaperPolicy.eligible(true,true,true,true))
    }
}
