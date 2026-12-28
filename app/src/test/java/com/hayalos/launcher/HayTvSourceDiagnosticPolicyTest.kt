package com.hayalos.launcher

import org.junit.Test
import org.junit.Assert.*

class HayTvSourceDiagnosticPolicyTest{
    @Test fun onlyAllowlistedFieldsAndActualMeasuredHistory(){
        val now=2_000_000L
        val probes=listOf(SourceProbeCheck(now-100,SourceProbeResult.Reachable(24)),SourceProbeCheck(now-200,SourceProbeResult.Unreachable),SourceProbeCheck(now-300,SourceProbeResult.NotApplicable),SourceProbeCheck(now+1,SourceProbeResult.Reachable(999)),SourceProbeCheck(now-400,SourceProbeResult.Reachable(-1)))
        val frame=HayTvFrameSample(now-90,125)
        val summary=HayTvSourceCatalogSummary(3,4,5,6,now-50,now-40,true,HayTvCatalogDelta(now-50,3,1,2,16,18,false))
        val json=HayTvSourceDiagnosticPolicy.report("http://user:secret@example.com",now,summary,probes,frame)
        assertTrue(json.contains("\"source_type\":\"other\""))
        assertFalse(json.contains("secret"));assertFalse(json.contains("example.com"));assertFalse(json.contains("\"elapsed_ms\":999"))
        assertTrue(json.contains("\"tcp_status\":\"reachable\""));assertTrue(json.contains("\"tcp_status\":\"not_applicable\""))
        assertTrue(json.contains("\"elapsed_ms\":24"));assertTrue(json.contains("\"elapsed_ms\":125"))
        assertTrue(json.contains("\"added\":3"));assertTrue(json.contains("\"current_count\":18"))
        assertFalse(json.contains("password"));assertFalse(json.contains("address"));assertFalse(json.contains("source_id"))
    }
    @Test fun missingOrInvalidDataIsNotRepresentedAsSuccess(){
        val now=2_000_000L
        val summary=HayTvSourceCatalogSummary(0,0,0,0,0,now-1,false,HayTvCatalogDelta(now-50,999,1,2,1,2,false))
        val json=HayTvSourceDiagnosticPolicy.report("m3u",now,summary,emptyList(),HayTvFrameSample(now+1,10))
        assertTrue(json.contains("\"catalog\":null"));assertTrue(json.contains("\"succeeded\":false"))
        assertTrue(json.contains("\"first_frame\":null"));assertTrue(json.contains("\"tcp_checks\":[]"))
        assertTrue(json.contains("\"catalog_delta\":null"))
    }
    @Test fun boundedHistoryAndRejectInvalidCounts(){
        val now=2_000_000L
        val probes=(0 until 30).map{SourceProbeCheck(now-it-1,SourceProbeResult.Reachable(it.toLong()))}
        val json=HayTvSourceDiagnosticPolicy.report("xtream",now,HayTvSourceCatalogSummary(-1,0,0,0,now,0,false),probes,null)
        assertEquals(12,Regex("\"tcp_status\"").findAll(json).count())
        assertTrue(json.contains("\"catalog\":null"))
    }
}
