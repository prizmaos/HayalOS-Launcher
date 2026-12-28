package com.hayalos.launcher
import org.junit.Test
import org.junit.Assert.*
class HayTvRecordingBudgetPolicyTest{
    private val mib=1024L*1024
    @Test fun defaultKeepsOriginalLimitsAndReserve(){
        val d=HayTvRecordingBudgetPolicy.Settings()
        assertEquals(64*mib,d.reserveBytes);assertEquals(2048*mib,d.capBytes)
        assertFalse(HayTvRecordingBudgetPolicy.canWrite(d,64*mib,0))
        assertTrue(HayTvRecordingBudgetPolicy.canWrite(d,64*mib+1,0))
        assertFalse(HayTvRecordingBudgetPolicy.canWrite(d,64*mib+100,100))
        assertTrue(HayTvRecordingBudgetPolicy.canWrite(d,64*mib+101,100))
    }
    @Test fun noOverflowOrFakeAvailableStorage(){
        val d=HayTvRecordingBudgetPolicy.Settings(512,1024)
        assertFalse(HayTvRecordingBudgetPolicy.canWrite(d,0,1))
        assertFalse(HayTvRecordingBudgetPolicy.canWrite(d,Long.MAX_VALUE,-1))
        assertFalse(HayTvRecordingBudgetPolicy.canWrite(d,Long.MAX_VALUE,Long.MAX_VALUE))
        assertTrue(HayTvRecordingBudgetPolicy.canWrite(d,2*1024*mib,1024*mib))
        assertFalse(HayTvRecordingBudgetPolicy.Settings(0,999).valid())
    }
}
