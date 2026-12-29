package com.hayalos.launcher

import java.time.Instant
import java.time.ZoneId
import org.junit.Test
import org.junit.Assert.*

class HayTvRecordingPlanPolicyTest{
    private val minute=60000L
    private val now=10*minute
    private fun plan(id:String,start:Long,end:Long,active:Boolean=true)=HayTvRecordPlan(id,"Program",start,end,"",active,"s",id)
    @Test fun sequentialBookingsAreNotSimultaneous(){
        val existing=(0..3).map{plan(it.toString(),now+it*minute,now+(it+1)*minute)}
        assertNull(HayTvRecordingPlanPolicy.rejection(existing,"s","new",now,now+4*minute,now))
        val four=(0..3).map{plan(it.toString(),now,now+2*minute)}
        assertEquals(HayTvRecordingPlanPolicy.Rejection.OVERLAP,HayTvRecordingPlanPolicy.rejection(four,"s","new",now,now+minute,now))
        assertNull(HayTvRecordingPlanPolicy.rejection(four,"s","new",now+2*minute,now+3*minute,now))
    }
    @Test fun rejectsDuplicateAndCapacityButIgnoresFinished(){
        val same=plan("one",now,now+minute)
        assertEquals(HayTvRecordingPlanPolicy.Rejection.DUPLICATE,HayTvRecordingPlanPolicy.rejection(listOf(same),"s","one",now,now+minute,now))
        val many=(0..19).map{plan(it.toString(),now+(it+1)*minute,now+(it+2)*minute)}
        assertEquals(HayTvRecordingPlanPolicy.Rejection.CAPACITY,HayTvRecordingPlanPolicy.rejection(many,"s","new",now,now+minute,now))
        assertNull(HayTvRecordingPlanPolicy.rejection(many.map{it.copy(active=false)},"s","new",now,now+minute,now))
    }
    @Test fun strictClockAndMidnight(){
        val utc=ZoneId.of("UTC")
        val window=requireNotNull(HayTvRecordingPlanPolicy.clockWindow("2026-12-28","23:50","00:15",utc))
        assertEquals(25*minute,window.end-window.start)
        assertNull(HayTvRecordingPlanPolicy.clockWindow("2026-02-30","12:00","12:30",utc))
        assertNull(HayTvRecordingPlanPolicy.clockWindow("2026-12-28","12:00","12:00",utc))
        val berlin=ZoneId.of("Europe/Berlin")
        assertNull(HayTvRecordingPlanPolicy.clockWindow("2026-03-29","02:30","03:30",berlin))
        assertNull(HayTvRecordingPlanPolicy.clockWindow("2026-10-25","02:30","03:30",berlin))
        val defaults=HayTvRecordingPlanPolicy.defaults(Instant.parse("2026-12-28T23:59:30Z").toEpochMilli(),utc)
        assertEquals(HayTvRecordingPlanPolicy.ClockFields("2026-12-29","00:00","00:30"),defaults)
    }
    @Test fun finishedWorkNeverOverridesKnownStatusAndMissingHasGrace(){
        val pending=plan("x",now,now+minute).copy(created=now)
        assertNull(HayTvRecordingPlanPolicy.terminalStatus(pending,HayTvRecordingPlanPolicy.JobState.MISSING,now+minute))
        assertNotNull(HayTvRecordingPlanPolicy.terminalStatus(pending,HayTvRecordingPlanPolicy.JobState.MISSING,now+2*minute))
        assertNotNull(HayTvRecordingPlanPolicy.terminalStatus(pending,HayTvRecordingPlanPolicy.JobState.CANCELLED,now))
        assertNull(HayTvRecordingPlanPolicy.terminalStatus(pending.copy(active=false),HayTvRecordingPlanPolicy.JobState.SUCCEEDED,now))
    }
    @Test fun oneMinuteLocalPlanStartsEvenWhenClockTickIsLate(){
        assertEquals(60,HayTvRecordingPlanPolicy.remainingLocalSeconds(now+60000L,now+500L))
        assertEquals(1,HayTvRecordingPlanPolicy.remainingLocalSeconds(now+1000L,now))
        assertNull(HayTvRecordingPlanPolicy.remainingLocalSeconds(now+999L,now))
    }
}
