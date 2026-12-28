package com.hayalos.launcher

internal object HayTvWatchStatsPolicy {
    const val MAX_DAYS=30
    const val MAX_COMPLETED_PER_KIND=64
    const val MAX_SAMPLE_MS=32_000L
    const val MAX_DAY_MS=86_400_000L
    val kinds=listOf("live","movie","episode","radio")
    data class Day(val epochDay:Long,val durations:Map<String,Long> = emptyMap(),val movies:Set<String> = emptySet(),val episodes:Set<String> = emptySet()){
        fun valid()=durations.keys.all{it in kinds}&&durations.values.all{it in 0L..MAX_DAY_MS}&&durations.values.sum()<=MAX_DAY_MS&&
            movies.size<=MAX_COMPLETED_PER_KIND&&episodes.size<=MAX_COMPLETED_PER_KIND&&
            (movies+episodes).all{it.matches(Regex("[0-9a-f]{64}"))}
    }
    data class Summary(val durations:Map<String,Long>,val completedMovies:Int,val completedEpisodes:Int,val bounded:Boolean){
        val totalMs get()=durations.values.sum()
    }
    fun prune(rows:List<Day>,today:Long)=rows.filter{it.epochDay in (today-MAX_DAYS+1)..today&&it.valid()}.distinctBy{it.epochDay}.sortedByDescending{it.epochDay}.take(MAX_DAYS)
    private fun withDay(rows:List<Day>,today:Long,change:(Day)->Day):List<Day>{
        val kept=prune(rows,today)
        val current=kept.firstOrNull{it.epochDay==today}?:Day(today)
        return prune(listOf(change(current))+kept.filterNot{it.epochDay==today},today)
    }
    fun addTime(rows:List<Day>,today:Long,kind:String,elapsed:Long):List<Day>{
        if(kind !in kinds||elapsed !in 1L..MAX_SAMPLE_MS)return prune(rows,today)
        return withDay(rows,today){day->
            val accepted=elapsed.coerceAtMost((MAX_DAY_MS-day.durations.values.sum()).coerceAtLeast(0))
            day.copy(durations=day.durations+(kind to ((day.durations[kind]?:0)+accepted)))
        }
    }
    fun complete(rows:List<Day>,today:Long,kind:String,digest:String):List<Day>{
        if(kind !in setOf("movie","episode")||!digest.matches(Regex("[0-9a-f]{64}")))return prune(rows,today)
        return withDay(rows,today){day->
            if(kind=="movie")day.copy(movies=(day.movies+digest).take(MAX_COMPLETED_PER_KIND).toSet())
            else day.copy(episodes=(day.episodes+digest).take(MAX_COMPLETED_PER_KIND).toSet())
        }
    }
    fun summary(rows:List<Day>,today:Long,days:Int):Summary{
        val kept=prune(rows,today).filter{it.epochDay>=today-days.coerceIn(1,MAX_DAYS)+1}
        return Summary(kinds.associateWith{k->kept.sumOf{it.durations[k]?:0L}},kept.sumOf{it.movies.size},kept.sumOf{it.episodes.size},kept.any{it.movies.size==MAX_COMPLETED_PER_KIND||it.episodes.size==MAX_COMPLETED_PER_KIND})
    }
}
