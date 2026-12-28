package com.hayalos.launcher

internal object HayBookStudyPolicy {
    val focusMinutes=listOf(10,25,45)
    val breakMinutes=listOf(5,10,15)
    enum class Phase { FOCUS,BREAK,FINISHED }
    data class Session(val bookId:String,val focusEnd:Long,val breakEnd:Long,val phase:Phase,val quiet:Boolean) {
        val quietActive get()=quiet&&phase==Phase.FOCUS
    }
    fun start(bookId:String,focus:Int,rest:Int,now:Long,quiet:Boolean):Session? {
        if(bookId.isBlank()||focus !in focusMinutes||rest !in breakMinutes||now<0||now>Long.MAX_VALUE-(focus+rest)*60000L)return null
        val end=now+focus*60000L
        return Session(bookId,end,end+rest*60000L,Phase.FOCUS,quiet)
    }
    fun advance(s:Session,now:Long):Session {
        val phase=when{
            now>=s.breakEnd->Phase.FINISHED
            now>=s.focusEnd->Phase.BREAK
            else->Phase.FOCUS
        }
        return if(phase.ordinal>s.phase.ordinal)s.copy(phase=phase)else s
    }
    fun remainingSeconds(s:Session,now:Long):Long{
        val end=when(s.phase){Phase.FOCUS->s.focusEnd;Phase.BREAK->s.breakEnd;Phase.FINISHED->return 0L}
        return if(now>=end)0L else ((end-now-1)/1000+1).coerceAtLeast(0)
    }
}
