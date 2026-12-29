package com.hayalos.launcher

/** Bounded, local-only material, independently of network/streaming wallpaper support. */
internal object VideoWallpaperPolicy {
    const val MAX_BYTES=64L*1024*1024
    const val MAX_DURATION_MS=60_000L
    fun acceptable(bytes:Long,duration:Long,width:Int,height:Int):Boolean =
        bytes in 1..MAX_BYTES && duration in 1..MAX_DURATION_MS &&
            width in 1..1920 && height in 1..1920 && width.toLong()*height<=1920L*1080
    fun allowedName(name:String?)=name?.matches(Regex("[a-f0-9]{32}\\.video"))==true
    fun eligible(foreground:Boolean,motion:Boolean,owner:Boolean,memory:Boolean)=foreground&&motion&&owner&&!memory
}
