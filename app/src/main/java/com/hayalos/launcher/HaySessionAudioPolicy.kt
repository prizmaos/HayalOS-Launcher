package com.hayalos.launcher

import kotlin.math.sqrt
import kotlin.math.pow

/** Actual Android Visualizer data, not generated music animation. Nothing is written to disk. */
internal object HaySessionAudioPolicy {
    fun captureAllowed(optIn:Boolean,owner:Boolean,foreground:Boolean,permission:Boolean,session:Int)=
        optIn&&owner&&foreground&&permission&&session>0
    fun limiterAllowed(optIn:Boolean,owner:Boolean,foreground:Boolean,session:Int,channels:Int)=
        optIn&&owner&&foreground&&session>0&&channels in 1..8
    fun level(wave:ByteArray):Float{
        if(wave.isEmpty())return 0f
        return sqrt(wave.sumOf{val s=((it.toInt() and 255)-128)/128.0;s*s}/wave.size).toFloat().coerceIn(0f,1f)
    }
    /** Android FFT: byte 0 DC, byte 1 Nyquist, remaining signed real/imaginary pairs. */
    fun bands(fft:ByteArray):List<Float>{
        val bins=fft.size/2
        if(bins<13)return List(12){0f}
        var from=1
        return (0 until 12).map{group->
            val upper=if(group==11)bins else bins.toDouble().pow((group+1)/12.0).toInt().coerceIn(from+1,bins-(11-group))
            var peak=0.0
            for(i in from until upper){
                val real=fft[i*2].toDouble();val imaginary=fft[i*2+1].toDouble()
                peak=maxOf(peak,sqrt(real*real+imaginary*imaginary)/(127.0*sqrt(2.0)))
            }
            from=upper
            peak.toFloat().coerceIn(0f,1f)
        }
    }
}
