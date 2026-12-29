package com.hayalos.launcher

/** Owner-curated local family shelf. References existing adult library records, never copies a book or child data. */
internal object HayBookOwnerFamilyPolicy {
    const val LIMIT=30
    val goals=listOf(1,3,5,10)
    data class Plan(val week:String,val goal:Int=3,val selected:Set<String> = emptySet(),val marked:Set<String> = emptySet())
    fun week(date:java.time.LocalDate=java.time.LocalDate.now()):String =
        date.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)).toString()
    private fun id(value:String)=runCatching{java.util.UUID.fromString(value).toString()==value}.getOrDefault(false)
    fun valid(p:Plan):Boolean = runCatching{
        val date=java.time.LocalDate.parse(p.week)
        date.toString()==p.week&&date.dayOfWeek==java.time.DayOfWeek.MONDAY&&p.goal in goals&&p.selected.size<=LIMIT&&
            p.selected.all(::id)&&p.marked.all{it in p.selected}
    }.getOrDefault(false)
    fun normalizeWeek(p:Plan,now:String):Plan?{
        if(!valid(p))return null
        return (if(p.week==now)p else p.copy(week=now,marked=emptySet())).takeIf(::valid)
    }
    fun toggle(p:Plan,key:String,eligible:Set<String>):Plan?{
        if(!valid(p)||!id(key))return null
        return (if(key in p.selected)p.copy(selected=p.selected-key,marked=p.marked-key)
            else if(key in eligible&&p.selected.size<LIMIT)p.copy(selected=p.selected+key)else return null).takeIf(::valid)
    }
    fun mark(p:Plan,key:String,eligible:Set<String>,done:Boolean):Plan?{
        if(!valid(p)||key !in p.selected||key !in eligible)return null
        return p.copy(marked=if(done)p.marked+key else p.marked-key).takeIf(::valid)
    }
    fun progress(p:Plan,eligible:Set<String>):Int=if(valid(p))p.marked.count{it in eligible}else 0
}
