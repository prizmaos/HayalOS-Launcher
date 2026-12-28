package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class WallpaperFramePolicyTest {
    private val p=WallpaperFramePolicy
    @Test fun defaultsMatchCenteredCrop() {
        assertEquals(WallpaperFramePolicy.Rect(0,-420,1920,1920),p.geometry(100,100,1920,1080,WallpaperFrame()))
    }
    @Test fun fitLetterboxesWithoutDistortion() {
        assertEquals(WallpaperFramePolicy.Rect(420,0,1080,1080),p.geometry(100,100,1920,1080,WallpaperFrame(fit=true)))
    }
    @Test fun zoomAnchorsToSelectedEdge() {
        assertEquals(WallpaperFramePolicy.Rect(-960,-540,2880,1620),
            p.geometry(1920,1080,1920,1080,WallpaperFrame(zoom=150,x=1,y=1)))
        assertEquals(WallpaperFramePolicy.Rect(0,0,2880,1620),
            p.geometry(1920,1080,1920,1080,WallpaperFrame(zoom=150,x=-1,y=-1)))
    }
    @Test fun invalidFrameAndDimensionsRejected() {
        assertNull(p.geometry(0,10,100,100,WallpaperFrame()))
        assertNull(p.geometry(100,100,100,100,WallpaperFrame(zoom=999)))
        assertNull(p.geometry(100,100,100,100,WallpaperFrame(y=2)))
    }
}
