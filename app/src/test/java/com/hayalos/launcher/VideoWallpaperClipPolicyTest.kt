package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class VideoWallpaperClipPolicyTest{
    private val file="0123456789abcdef0123456789abcdef.video"
    @Test fun trimBoundedToRealMetadataAndKeepsMinimumSegment(){
        val full=VideoWallpaperPolicy.full(2500)
        val a=VideoWallpaperPolicy.stepStart(full,2500,1000)
        val b=VideoWallpaperPolicy.stepStart(a,2500,1000)
        assertEquals(1500L,b.startMs)
        assertEquals(b,VideoWallpaperPolicy.stepEnd(b,2500,-1000))
        assertFalse(b.copy(endMs=3000).valid(2500))
        assertTrue(VideoWallpaperPolicy.full(500).valid(500))
        val record=VideoWallpaperPolicy.Record(file,2500,b.copy(rotation=90,loop=false,fit=VideoWallpaperPolicy.Fit.FIT))
        assertEquals(record,VideoWallpaperPolicy.decode(VideoWallpaperPolicy.encode(record)!!))
        assertNull(VideoWallpaperPolicy.encode(record.copy(filename="../bad.video")))
        assertNull(VideoWallpaperPolicy.decode("$file|2500|0|2500|45|true|CROP"))
    }
    @Test fun cropAndFitScaleWithQuarterTurnOppositeAspect(){
        val crop=VideoWallpaperPolicy.transform(16f/9f,1600f,900f,0,VideoWallpaperPolicy.Fit.CROP)!!
        assertEquals(1f,crop.scaleX,.001f);assertEquals(1f,crop.scaleY,.001f)
        val fit=VideoWallpaperPolicy.transform(16f/9f,1600f,900f,90,VideoWallpaperPolicy.Fit.FIT)!!
        assertEquals(90,fit.rotation)
        assertTrue(fit.scaleX<1f&&fit.scaleY<1f)
        val rotatedCrop=VideoWallpaperPolicy.transform(16f/9f,1600f,900f,90,VideoWallpaperPolicy.Fit.CROP)!!
        assertTrue(rotatedCrop.scaleX>=1f||rotatedCrop.scaleY>=1f)
        assertNull(VideoWallpaperPolicy.transform(Float.NaN,1600f,900f,0,VideoWallpaperPolicy.Fit.CROP))
    }
}
