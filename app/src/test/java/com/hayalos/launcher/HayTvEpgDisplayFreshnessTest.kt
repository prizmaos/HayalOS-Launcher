package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvEpgDisplayFreshnessTest{
    private val now=10_000_000L
    private val program=IptvProgram("id","Yayın",now+1000L,now+60_000L,"source")
    private val report=HayTvGuideReport(listOf(program),HayTvGuideCause.READY,now)
    @Test fun freshGuideRequiresActualFutureProgramAndScopeAge(){
        assertTrue(HayTvEpgDisplayFreshness.fresh(report,now,false))
        assertFalse(HayTvEpgDisplayFreshness.fresh(report,now,true))
        assertFalse(HayTvEpgDisplayFreshness.fresh(report.copy(cached=true),now,false))
        assertFalse(HayTvEpgDisplayFreshness.fresh(report.copy(cause=HayTvGuideCause.TIMEOUT),now,false))
        assertFalse(HayTvEpgDisplayFreshness.fresh(report.copy(programs=emptyList()),now,false))
        assertFalse(HayTvEpgDisplayFreshness.fresh(report.copy(fetchedAt=now+1),now,false))
        assertFalse(HayTvEpgDisplayFreshness.fresh(report.copy(fetchedAt=now-900001),now,false))
        assertFalse(HayTvEpgDisplayFreshness.fresh(report,program.endMillis,false))
    }
    @Test fun cacheIdentityCannotCrossProfileOrFallbackConsent(){
        val key=HayTvEpgDisplayFreshness.cacheKey("catalog","MAIN",false)
        assertNotEquals(key,HayTvEpgDisplayFreshness.cacheKey("catalog","MAIN",true))
        assertNotEquals(key,HayTvEpgDisplayFreshness.cacheKey("catalog","CHILD",false))
        assertNotEquals(key,HayTvEpgDisplayFreshness.cacheKey("other","MAIN",false))
    }
}
