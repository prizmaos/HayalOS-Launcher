package com.hayalos.launcher

internal object HayTvRecordingStartPolicy{
    /** Quick recording starts in the current Player, not a delayed WorkManager job. */
    fun background(mode:String,requested:Boolean)=mode!="Hızlı"&&requested
    const val MANUAL_LIMIT_MINUTES=120
    val durations=listOf(1,5,10,15,30,45,60,90,120)
    fun quickEnd(now:Long,minutes:Int):Long? =
        if(now>=0&&minutes in durations&&now<=Long.MAX_VALUE-minutes*60000L)now+minutes*60000L else null
}
