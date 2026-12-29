package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookReaderNavigationPolicyTest{
    @Test fun previewStepsAndInputStayInBounds(){
        assertEquals(2,HayBookReaderNavigationPolicy.step(1,20,1))
        assertEquals(10,HayBookReaderNavigationPolicy.step(0,20,10))
        assertEquals(0,HayBookReaderNavigationPolicy.step(10,20,-10))
        assertNull(HayBookReaderNavigationPolicy.step(0,20,-1))
        assertNull(HayBookReaderNavigationPolicy.step(19,20,1))
        assertNull(HayBookReaderNavigationPolicy.step(0,20,99))
        assertEquals(19,HayBookReaderNavigationPolicy.oneBased("20",20))
        listOf("0","21","-1","1A","","1000000").forEach{assertNull(it,HayBookReaderNavigationPolicy.oneBased(it,20))}
    }
    @Test fun reflowPreservesAllTextAndUnicodeAtBoundary(){
        val text="123456789012345"+"😀"+" devam\n"+"Türkçe paragraf ".repeat(20)
        val parts=HayBookReaderNavigationPolicy.parts(text,16)
        assertEquals(text,parts.joinToString(""))
        assertTrue(parts.all{it.isNotEmpty()&&it.length<=16})
        assertTrue(parts.none{Character.isHighSurrogate(it.last())||Character.isLowSurrogate(it.first())})
        assertTrue(HayBookReaderNavigationPolicy.parts("").isEmpty())
    }
    @Test fun audioClockAndSeekAreRealBoundedDurations(){
        assertEquals("1:01:01",HayBookAudioTimelinePolicy.clock(3661000))
        assertEquals("0:09",HayBookAudioTimelinePolicy.clock(9000))
        assertEquals(0L,HayBookAudioTimelinePolicy.relative(1000,-15000,40000))
        assertEquals(40000L,HayBookAudioTimelinePolicy.relative(35000,60000,40000))
        assertEquals(10000L,HayBookAudioTimelinePolicy.percent(40000,25))
        assertEquals(0L,HayBookAudioTimelinePolicy.percent(40000,0))
        assertNull(HayBookAudioTimelinePolicy.percent(40000,33))
        assertNull(HayBookAudioTimelinePolicy.relative(41000,15000,40000))
        assertNull(HayBookAudioTimelinePolicy.relative(1000,15000,0))
        assertFalse(HayBookAudioTimelinePolicy.duration(Long.MAX_VALUE))
    }
    @Test fun explicitAudioTimeUsesActualDuration(){
        assertEquals(125000L,HayBookAudioTimelinePolicy.parse("2:05",130000))
        assertEquals(3661000L,HayBookAudioTimelinePolicy.parse("1:01:01",4000000))
        assertEquals(0L,HayBookAudioTimelinePolicy.parse("00:00",40000))
        listOf("5:00","-1:00","2:60","1:99:01","1::2","1","1:","1:0:0:0","999999999999:01").forEach{assertNull(it,HayBookAudioTimelinePolicy.parse(it,130000))}
        assertNull(HayBookAudioTimelinePolicy.parse("0:01",0))
    }
}
