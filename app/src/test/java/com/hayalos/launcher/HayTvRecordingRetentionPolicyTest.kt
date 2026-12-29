package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvRecordingRetentionPolicyTest{
    private val now=400L*86_400_000L
    @Test fun disabledPolicyDoesNotSelectAnyFiles(){
        val items=listOf(HayTvRecordingRetentionPolicy.Item("old",now-100L*86_400_000L,2048))
        val result=HayTvRecordingRetentionPolicy.review(HayTvRecordingRetentionPolicy.Policy(0,0),items,emptySet(),now)
        assertTrue(result.items.isEmpty())
        assertEquals(result.totalBytes,result.projectedBytes)
    }
    @Test fun ageReviewExcludesCurrentAndUnknown(){
        val items=listOf(HayTvRecordingRetentionPolicy.Item("old",now-90L*86_400_000L,1024),
            HayTvRecordingRetentionPolicy.Item("current",now-120L*86_400_000L,1024),
            HayTvRecordingRetentionPolicy.Item("new",now-2L*86_400_000L,1024),
            HayTvRecordingRetentionPolicy.Item("unknown",0L,1024))
        val result=HayTvRecordingRetentionPolicy.review(HayTvRecordingRetentionPolicy.Policy(30,0),items,setOf("current"),now)
        assertEquals(listOf("old"),result.items.map{it.id})
        assertEquals(2048L,result.projectedBytes)
    }
    @Test fun capacityReviewSelectsOldestUntilTarget(){
        val gb=1024L*1024L*1024L
        val items=listOf(HayTvRecordingRetentionPolicy.Item("older",now-3,gb),
            HayTvRecordingRetentionPolicy.Item("newer",now-1,gb))
        val result=HayTvRecordingRetentionPolicy.review(HayTvRecordingRetentionPolicy.Policy(0,1024),items,emptySet(),now)
        assertEquals(listOf("older"),result.items.map{it.id})
        assertEquals(gb,result.projectedBytes)
    }
    @Test fun ambiguousIdentityIsNotSelected(){
        val item=HayTvRecordingRetentionPolicy.Item("same",now-50L*86_400_000L,10)
        assertTrue(HayTvRecordingRetentionPolicy.review(HayTvRecordingRetentionPolicy.Policy(7,0),listOf(item,item),emptySet(),now).items.isEmpty())
    }
}
