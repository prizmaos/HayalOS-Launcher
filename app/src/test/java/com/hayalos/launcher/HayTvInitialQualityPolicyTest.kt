package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayTvInitialQualityPolicyTest {
    private val now=1_000_000L
    @Test fun sampleRequiresTypedActualLoad(){
        assertNull(HayTvInitialQualityPolicy.sample(now,100L,1000L))
        assertNull(HayTvInitialQualityPolicy.sample(now,1024L*1024,0L))
        assertEquals(8_388_608L,HayTvInitialQualityPolicy.sample(now,1024L*1024,1000L)?.bitsPerSecond)
    }
    @Test fun conservativeHintRequiresSeveralRecentDistinctSamples(){
        val samples=(0..3).map{HayTvInitialQualityPolicy.sample(now-it*3000,1024L*1024,1000L)!!}
        assertNull(HayTvInitialQualityPolicy.hint(samples.take(3),now))
        val hint=HayTvInitialQualityPolicy.hint(samples,now)!!
        assertTrue(hint.maxVideoBitrate < 8_388_608L)
        assertEquals(4,hint.count)
        assertNull(HayTvInitialQualityPolicy.hint(samples,now+HayTvInitialQualityPolicy.MAX_AGE_MS+1))
    }
    @Test fun automaticOnlyAndNeverRaiseExistingLimit(){
        assertNull(HayTvInitialQualityPolicy.applyHint(3_000_000,2_000_000,false,false))
        assertNull(HayTvInitialQualityPolicy.applyHint(3_000_000,Int.MAX_VALUE,true,false))
        assertNull(HayTvInitialQualityPolicy.applyHint(3_000_000,Int.MAX_VALUE,false,true))
        assertEquals(3_000_000,HayTvInitialQualityPolicy.applyHint(3_000_000,Int.MAX_VALUE,false,false))
    }
    @Test fun noSpuriousLegacyProbeConversion(){
        assertTrue(HayTvInitialQualityPolicy.decode("123:R:8",now).isEmpty())
        val s=HayTvInitialQualityPolicy.sample(now,1024L*1024,500L)!!
        assertEquals(listOf(s),HayTvInitialQualityPolicy.decode(HayTvInitialQualityPolicy.encode(listOf(s)),now))
    }
}
