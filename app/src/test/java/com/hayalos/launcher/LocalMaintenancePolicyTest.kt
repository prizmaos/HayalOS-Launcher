package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class LocalMaintenancePolicyTest {
    @Test fun onlyKnownIntervalsAndOwnerAllowed(){
        assertEquals(0,LocalMaintenancePolicy.interval(-1))
        assertEquals(0,LocalMaintenancePolicy.interval(2))
        assertEquals(7,LocalMaintenancePolicy.interval(7))
        assertFalse(LocalMaintenancePolicy.shouldRun(false,1,true))
        assertFalse(LocalMaintenancePolicy.shouldRun(true,0,false))
        assertTrue(LocalMaintenancePolicy.shouldRun(true,0,true))
    }
    @Test fun freeSpaceThresholdReportsUnknownNotFake(){
        assertNull(LocalMaintenancePolicy.lowSpace(null,1000))
        assertNull(LocalMaintenancePolicy.lowSpace(1000,100))
        assertEquals(true,LocalMaintenancePolicy.lowSpace(100,1000))
        assertEquals(false,LocalMaintenancePolicy.lowSpace(2_000_000_000L,10_000_000_000L))
    }
}
