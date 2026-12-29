package com.hayalos.launcher

/** Read-only second-screen window; current owner catalog and consent are checked by the caller. */
internal object HayCastSecondScreenPolicy {
    data class Channel(val sourceId:String,val id:String,val title:String,val active:Boolean)
    data class Program(val title:String,val startMs:Long,val endMs:Long)
    data class Snapshot(val channels:List<Channel>,val upcoming:List<Program>,val observedAt:Long)
    private fun safeKey(s:String,max:Int)=s.isNotBlank()&&s.length<=max&&s.none{it=='|'||it.isISOControl()}
    private fun safeTitle(s:String)=s.trim().take(180).takeIf{it.isNotBlank()&&it.none(Char::isISOControl)}
    fun window(items:List<HayCastRemoteItem>,sourceId:String,id:String):List<Channel>{
        val index=items.indexOfFirst{it.sourceId==sourceId&&it.id==id}
        if(index<0)return emptyList()
        val start=(index-5).coerceAtLeast(0).coerceAtMost((items.size-11).coerceAtLeast(0))
        return items.drop(start).take(11).mapNotNull{entry->
            val title=safeTitle(entry.title)
            if(entry.kind!="live"||title==null||!safeKey(entry.sourceId,180)||!safeKey(entry.id,300))null
            else Channel(entry.sourceId,entry.id,title,entry.sourceId==sourceId&&entry.id==id)
        }.distinctBy{it.sourceId to it.id}.takeIf{list->list.count{it.active}==1}.orEmpty()
    }
    fun upcoming(programs:List<Program>,now:Long):List<Program>{
        if(now<0)return emptyList()
        return programs.asSequence().filter{it.startMs>=0&&it.endMs>now&&it.endMs>it.startMs&&
            it.endMs-it.startMs<=172800000L&&(it.startMs<=now||it.startMs-now<=86400000L)}
            .mapNotNull{p->safeTitle(p.title)?.let{p.copy(title=it)}}.distinctBy{Triple(it.startMs,it.endMs,it.title)}
            .sortedBy{it.startMs}.take(6).toList()
    }
    fun visible(snapshot:Snapshot?,catalog:List<HayCastRemoteItem>,elapsed:Long,wall:Long):Snapshot? {
        if(snapshot==null||elapsed<snapshot.observedAt||elapsed-snapshot.observedAt>6500L)return null
        // Only channels already exposed by the separately approved content scope.
        val allowed=catalog.filter{it.kind=="live"}.associateBy{it.sourceId to it.id}
        val channels=snapshot.channels.filter{c->allowed[c.sourceId to c.id]?.let{safeTitle(it.title)==c.title}==true}
        if(channels.count{it.active}!=1)return null
        return snapshot.copy(channels=channels,upcoming=upcoming(snapshot.upcoming,wall))
    }
}
