package com.hayalos.launcher

/** Session-only key diagnostics. Android uptime event age is not end-to-end remote latency. */
internal class KeyInputLabPolicy {
    data class Id(val device:Int,val code:Int,val scan:Int)
    data class Reading(val heldMs:Long?,val gapMs:Long?,val repeats:Int,val eventAgeMs:Long?)
    private data class Press(val time:Long,val repeats:Int,val gap:Long?)
    private val pressed=linkedMapOf<Id,Press>()
    private val released=linkedMapOf<Id,Long>()
    fun capture(id:Id,down:Boolean,downTime:Long,eventTime:Long,repeat:Int,now:Long,canceled:Boolean=false):Reading{
        val age=(now-eventTime).takeIf{it in 0L..60_000L}
        if(canceled||downTime<0||eventTime<downTime){pressed.remove(id);return Reading(null,null,repeat.coerceAtLeast(0),age)}
        if(down){
            val previous=pressed[id]
            if(repeat==0){
                val gap=released[id]?.let{eventTime-it}?.takeIf{it in 0L..5000L}
                pressed[id]=Press(downTime,0,gap)
                while(pressed.size>32)pressed.remove(pressed.keys.first())
                return Reading(null,gap,0,age)
            }
            val count=repeat.coerceAtLeast(0)
            if(previous?.time==downTime){
                pressed[id]=previous.copy(repeats=maxOf(previous.repeats,count))
                return Reading(eventTime-downTime,previous.gap,count,age)
            }
            return Reading(null,null,count,age)
        }
        val previous=pressed.remove(id)
        if(previous?.time!=downTime)return Reading(null,null,repeat.coerceAtLeast(0),age)
        released[id]=eventTime
        while(released.size>64)released.remove(released.keys.first())
        return Reading(eventTime-downTime,previous.gap,maxOf(previous.repeats,repeat),age)
    }
    fun clear(){pressed.clear();released.clear()}
}
