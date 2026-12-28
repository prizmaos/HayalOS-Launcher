package com.hayalos.launcher

/** Bounded display metadata only; no provider URL, IDs, content body, or history. */
internal object HayCastGuidePolicy {
    private const val MAX_DURATION=48L*60*60*1000
    private const val MAX_AHEAD=7L*24*60*60*1000
    data class Program(val title:String,val startMs:Long,val endMs:Long)
    data class Snapshot(val current:Program?,val next:Program?)
    private fun valid(p:Program?):Program?=p?.takeIf{it.title.isNotBlank()&&it.startMs>=0&&it.endMs>it.startMs&&it.endMs-it.startMs<=MAX_DURATION}
        ?.let{it.copy(title=it.title.trim().take(180))}
    fun visible(s:Snapshot?,now:Long):Snapshot?{
        if(s==null||now<0)return null
        val current=valid(s.current)?.takeIf{it.startMs<=now&&now<it.endMs}
        val next=valid(s.next)?.takeIf{it.startMs>now&&it.startMs-now<=MAX_AHEAD}
        return if(current==null&&next==null)null else Snapshot(current,next)
    }
}
