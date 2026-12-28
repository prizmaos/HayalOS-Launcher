package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookSleepTimerPolicyTest {
    @Test fun deadlineUsesElapsedTimeAndRoundsDisplay(){
        val timer=HayBookSleepTimerPolicy.start("book-a",10,1_000)!!
        assertEquals(601_000L,timer.deadline)
        assertEquals(600L,HayBookSleepTimerPolicy.remainingSeconds(timer,1_000))
        assertEquals(1L,HayBookSleepTimerPolicy.remainingSeconds(timer,600_999))
        assertEquals(0L,HayBookSleepTimerPolicy.remainingSeconds(timer,601_000))
        assertEquals(0L,HayBookSleepTimerPolicy.remainingSeconds(timer,900_000))
    }
    @Test fun invalidDurationAndOverflowAreRejected(){
        assertNull(HayBookSleepTimerPolicy.start("",10,100))
        assertNull(HayBookSleepTimerPolicy.start("book",11,100))
        assertNull(HayBookSleepTimerPolicy.start("book",10,-1))
        assertNull(HayBookSleepTimerPolicy.start("book",90,Long.MAX_VALUE))
    }
    @Test fun timerCannotCrossBookOrReaderSession(){
        val t=HayBookSleepTimerPolicy.start("one",30,100)!!
        assertTrue(HayBookSleepTimerPolicy.belongs(t,"one",true,true))
        assertFalse(HayBookSleepTimerPolicy.belongs(t,"two",true,true))
        assertFalse(HayBookSleepTimerPolicy.belongs(t,"one",false,true))
        assertFalse(HayBookSleepTimerPolicy.belongs(t,"one",true,false))
    }
}
