package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayTvWatchStatsPolicyTest {
    @Test fun elapsedSampleNotProgressAndRejectsLongGaps(){
        val p=HayTvWatchStatsPolicy;val rows=p.addTime(emptyList(),100,"movie",30000)
        val next=p.addTime(rows,100,"movie",200_000)
        assertEquals(30_000L,p.summary(next,100,7).totalMs)
        assertEquals(0L,p.summary(p.addTime(emptyList(),100,"invalid",30_000),100,7).totalMs)
    }
    @Test fun completionDistinctWithinDayButNotAcrossDays(){
        val p=HayTvWatchStatsPolicy;val id="a".repeat(64)
        var rows=p.complete(emptyList(),99,"movie",id)
        rows=p.complete(rows,99,"movie",id)
        rows=p.complete(rows,100,"episode",id)
        assertEquals(1,p.summary(rows,100,7).completedMovies);assertEquals(1,p.summary(rows,100,7).completedEpisodes)
        assertEquals(0,p.summary(rows,130,30).completedMovies)
    }
    @Test fun rowsAndDailyTimeAreBounded(){
        val p=HayTvWatchStatsPolicy
        val near=HayTvWatchStatsPolicy.Day(100,mapOf("live" to p.MAX_DAY_MS-100))
        val rows=p.addTime(listOf(near),100,"radio",20_000)
        assertEquals(p.MAX_DAY_MS,p.summary(rows,100,7).totalMs)
        assertEquals(30,p.prune((0L..100L).map{HayTvWatchStatsPolicy.Day(it)},100).size)
    }
}
