package com.hayalos.launcher
import org.junit.Assert.assertEquals
import org.junit.Test

class HayTvEpgCoveragePolicyTest {
    @Test fun actualSourceCoverageExcludesLockedRadioAndForeignPrograms(){
        fun tv(id:String,epg:String="",name:String=id)=IptvEntry(id,name,"https://example.invalid/video",sourceId="s",epgId=epg)
        val entries=listOf(tv("a","epg-a"),tv("b"),tv("c"),tv("hidden"),tv("radio").copy(kind="radio"),
            tv("other").copy(sourceId="foreign"),tv("a","epg-a"))
        val programs=listOf(IptvProgram("epg-a","A",1,2,"s"),IptvProgram("b","B",2,3,"foreign"),
            IptvProgram("c","invalid",10,9,"s"),IptvProgram("hidden","H",2,3,"s"))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(3,1),HayTvEpgCoveragePolicy.summarize("s",entries,programs,setOf("s|hidden")))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(0,0),HayTvEpgCoveragePolicy.summarize("",entries,programs,emptySet()))
    }
    @Test fun actualNameFallbackAndNoProgram(){
        val entries=listOf(IptvEntry("1","ABC TV","https://example.invalid/video",sourceId="s"))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,1),HayTvEpgCoveragePolicy.summarize("s",entries,
            listOf(IptvProgram("abc-tv","A",1,2,"s")),emptySet()))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,0),HayTvEpgCoveragePolicy.summarize("s",entries,emptyList(),emptySet()))
    }
    @Test fun manualOverrideDoesNotReportAutomaticAliasAsCoverage(){
        val entry=IptvEntry("one","ABC TV","https://example.invalid/video",sourceId="s",epgId="local-guide")
        val alias=IptvProgram("abc-tv","A",1,2,"s")
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,1),HayTvEpgCoveragePolicy.summarize("s",listOf(entry),listOf(alias),emptySet()))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,0),HayTvEpgCoveragePolicy.summarize("s",listOf(entry),listOf(alias),emptySet(),setOf("local-guide")))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,1),HayTvEpgCoveragePolicy.summarize("s",listOf(entry),
            listOf(alias.copy(channelId="local-guide")),emptySet(),setOf("local-guide")))
    }
}
