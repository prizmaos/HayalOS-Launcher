package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test
import com.hayalos.launcher.HayTvSceneBookmarkPolicy.Playback
import com.hayalos.launcher.HayTvSceneBookmarkPolicy.Scope
import com.hayalos.launcher.HayTvSceneBookmarkPolicy.Bookmark

class HayTvSceneEdlPolicyTest {
    private val key=HayTvSceneBookmarkPolicy.mediaKey("source","film","movie")!!
    private val scope=Scope(key,Any())
    private val playback=Playback(scope,0,120_000)
    @Test fun parsesOnlyNativeTimeSceneMarkers(){
        val parsed=HayTvSceneEdlPolicy.parse("\uFEFF5.3 7.1 0\n15 16.7 1\n60 90 3\n1 10.125 2\n00:20.250 2\n00:00:30.5 2\n#100 #200 2\n# comment\n")!!
        assertEquals(listOf(10125L,20250L,30500L),parsed.positions)
        assertEquals(3,parsed.ignored)
        assertEquals(1,parsed.invalid)
    }
    @Test fun rejectsInvalidTimesAndBoundedInput(){
        assertNull(HayTvSceneEdlPolicy.parse("x".repeat(HayTvSceneEdlPolicy.MAX_BYTES+1)))
        assertNull(HayTvSceneEdlPolicy.parse("1 2\n".repeat(1025)))
        val parsed=HayTvSceneEdlPolicy.parse("NaN 2\n-1 2\n1:60 2\n10 5 2\n1.0004 2\n10 9\n0 2\n")!!
        assertEquals(listOf(0L),parsed.positions)
        assertEquals(6,parsed.invalid)
    }
    @Test fun reviewFiltersBoundsDuplicatesCapacityAndStalePlayback(){
        val parsed=HayTvSceneEdlPolicy.parse("1 2\n1.3 2\n3 2\n120 2\n")!!
        val old=listOf(Bookmark(key,1000,120_000,"Önceki"))
        val plan=HayTvSceneEdlPolicy.review(parsed,playback,playback.copy(positionMs=800),old)!!
        assertEquals(listOf(3000L),plan.marks.map{it.positionMs})
        assertEquals(2,plan.duplicates)
        assertEquals(1,plan.outside)
        assertNull(HayTvSceneEdlPolicy.review(parsed,playback,playback.copy(scope=Scope(key,Any())),old))
        assertNull(HayTvSceneEdlPolicy.review(parsed,playback,playback.copy(durationMs=70_000),old))
        val full=(0 until 24).map{Bookmark(key,it*1000L,120_000,"")}
        assertEquals(1,HayTvSceneEdlPolicy.review(HayTvSceneEdlPolicy.parse("50 2")!!,playback,playback,full)!!.capacity)
    }
}
