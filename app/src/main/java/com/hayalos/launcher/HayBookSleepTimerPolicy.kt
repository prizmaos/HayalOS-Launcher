package com.hayalos.launcher

internal object HayBookSleepTimerPolicy {
    val minutes=listOf(10,20,30,45,60,90)
    data class Timer(val bookId:String,val deadline:Long)
    fun start(bookId:String,minutes:Int,now:Long):Timer?{
        if(bookId.isBlank()||minutes !in this.minutes||now<0)return null
        val duration=minutes*60_000L
        if(now>Long.MAX_VALUE-duration)return null
        return Timer(bookId,now+duration)
    }
    fun remainingSeconds(timer:Timer,now:Long):Long{
        if(now<0||now>=timer.deadline)return 0
        val distance=timer.deadline-now
        return distance/1000+(if(distance%1000==0L)0 else 1)
    }
    fun belongs(timer:Timer,bookId:String,foreground:Boolean,inReader:Boolean)=
        foreground&&inReader&&timer.bookId==bookId
}
