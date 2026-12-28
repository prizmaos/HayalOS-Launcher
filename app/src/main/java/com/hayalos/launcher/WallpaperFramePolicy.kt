package com.hayalos.launcher

import kotlin.math.roundToInt

internal data class WallpaperFrame(val fit:Boolean=false,val zoom:Int=100,val x:Int=0,val y:Int=0) {
    fun valid() = zoom in WallpaperFramePolicy.zooms && x in -1..1 && y in -1..1
}
internal object WallpaperFramePolicy {
    val zooms = listOf(100,110,125,150,175)
    data class Rect(val left:Int,val top:Int,val width:Int,val height:Int)
    fun geometry(imageWidth:Int,imageHeight:Int,viewportWidth:Int,viewportHeight:Int,frame:WallpaperFrame):Rect? {
        if(!frame.valid() || listOf(imageWidth,imageHeight,viewportWidth,viewportHeight).any{it !in 1..32768})return null
        val scale = if(frame.fit) minOf(viewportWidth.toDouble()/imageWidth,viewportHeight.toDouble()/imageHeight)
        else maxOf(viewportWidth.toDouble()/imageWidth,viewportHeight.toDouble()/imageHeight)
        val factor=scale*frame.zoom/100.0
        val width=(imageWidth*factor).roundToInt().coerceAtLeast(1)
        val height=(imageHeight*factor).roundToInt().coerceAtLeast(1)
        if(width>131072 || height>131072)return null
        return Rect(((viewportWidth-width)*(frame.x+1)/2.0).roundToInt(),
            ((viewportHeight-height)*(frame.y+1)/2.0).roundToInt(),width,height)
    }
}
