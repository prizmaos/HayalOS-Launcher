package com.hayalos.launcher

import android.content.Context

/** Separate system-audio exact and Android video best-effort controls. */
internal object HayCastLocalCaptureBudget {
    val videoChoicesMb=listOf(0,128,256,512,1024,2048)
    const val WAV_HEADER=44L
    // RIFF chunk length is unsigned 32-bit. Reject growth before the header could overflow.
    const val MAX_WAV_DATA=4_294_967_259L
    const val AUDIO_RESERVATION_CHUNK=4L*1024*1024
    private fun prefs(c:Context)=c.getSharedPreferences("haycast_local_capture_budget",Context.MODE_PRIVATE)
    fun videoMb(c:Context)=prefs(c).getInt("video_limit_mb",0).takeIf{it in videoChoicesMb}?:0
    fun videoBytes(c:Context)=videoMb(c)*1024L*1024L
    fun configureVideo(c:Context,mb:Int):Boolean=
        StorageOverview.allowed(c)&&mb in videoChoicesMb&&!HayCastCaptureService.isRecording(c)&&prefs(c).edit().putInt("video_limit_mb",mb).commit()
    fun audioCanAppend(written:Long,incoming:Int):Boolean =
        written>=0&&incoming>=0&&written<=MAX_WAV_DATA&&incoming.toLong()<=MAX_WAV_DATA-written
    fun reserveTarget(incoming:Int,credits:Long):Long {
        val needed=(incoming.toLong()-credits).coerceAtLeast(0)
        return if(needed==0L)0L else maxOf(needed,AUDIO_RESERVATION_CHUNK)
    }
}
