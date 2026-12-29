package com.hayalos.launcher

import kotlin.math.pow
import kotlin.math.roundToInt

/** Solid sRGB swatches only; never claims measured photo/gradient contrast. */
internal object ThemeContrastPolicy {
    data class Result(val ratio:Double,val recommendedForeground:Int,val recommendedRatio:Double)
    private const val WHITE=-1
    private const val BLACK=-16777216
    private fun channel(argb:Int,shift:Int)=(argb ushr shift) and 255
    private fun over(top:Int,opaqueBase:Int):Int {
        val a=channel(top,24)/255.0
        fun mix(s:Int)=(channel(top,s)*a+channel(opaqueBase,s)*(1.0-a)).roundToInt().coerceIn(0,255)
        return BLACK or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }
    private fun linear(value:Int):Double {
        val s=value/255.0
        return if(s<=0.04045)s/12.92 else ((s+0.055)/1.055).pow(2.4)
    }
    private fun luminance(argb:Int)=0.2126*linear(channel(argb,16))+0.7152*linear(channel(argb,8))+0.0722*linear(channel(argb,0))
    private fun ratio(a:Int,b:Int):Double{
        val x=luminance(a);val y=luminance(b)
        return (maxOf(x,y)+0.05)/(minOf(x,y)+0.05)
    }
    /** Minimax across measured swatches; never claims intervening gradient pixels. */
    fun evaluateSamples(backgrounds:List<Int>,foreground:Int,reference:Int):Result{
        val samples=backgrounds.ifEmpty{listOf(reference)}
        val actual=samples.minOf{evaluate(it,foreground,reference).ratio}
        val white=samples.minOf{evaluate(it,WHITE,reference).ratio}
        val black=samples.minOf{evaluate(it,BLACK,reference).ratio}
        return Result(actual,if(white>=black)WHITE else BLACK,maxOf(white,black))
    }
    fun evaluate(background:Int,foreground:Int,reference:Int):Result{
        val bg=over(background,over(reference,BLACK))
        val white=ratio(WHITE,bg);val black=ratio(BLACK,bg)
        return Result(ratio(over(foreground,bg),bg),if(white>=black)WHITE else BLACK,maxOf(white,black))
    }
}
