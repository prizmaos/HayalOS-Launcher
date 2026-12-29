package com.hayalos.launcher

/** Session lease applies only inside HayalOS, not Android or another already-running app. */
internal object GuestSessionPolicy {
    val durations=listOf(0,15,30,60,120)
    fun expiry(start:Long,minutes:Int):Long {
        if(minutes !in durations||minutes==0||start<=0)return 0
        val delta=minutes*60_000L
        return if(start>Long.MAX_VALUE-delta)Long.MAX_VALUE else start+delta
    }
    fun expired(start:Long,end:Long,now:Long):Boolean = end>0&&(now<start||now>=end||start<=0)
    fun remaining(start:Long,end:Long,now:Long):Long=if(end==0L||expired(start,end,now))0 else end-now
}
