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

    @Test fun currentUsesSameAutomaticIdentityAsTotal(){
        fun entry(id:String,name:String,epg:String="")=IptvEntry(id,name,"https://example.invalid/video",sourceId="s",epgId=epg)
        val entries=listOf(entry("1","ABC TV"),entry("2","No alias","  EPG-TWO  "),entry("3","Other","different"),
            entry("empty","",""))
        val programs=listOf(IptvProgram(" abc-tv ","Name",10,20,"s"),IptvProgram("epg-two","Explicit",10,20,"s"),
            IptvProgram("3","Catalog id",10,20,"s"),IptvProgram(" ","Invalid",10,20,"s"))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(4,3),HayTvEpgCoveragePolicy.current("s",entries,programs,emptySet(),10))
        assertEquals(HayTvEpgCoveragePolicy.summarize("s",entries,programs,emptySet()),
            HayTvEpgCoveragePolicy.current("s",entries,programs,emptySet(),19))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(4,0),HayTvEpgCoveragePolicy.current("s",entries,programs,emptySet(),20))
    }

    @Test fun currentRespectsManualMappingPrecedenceAndRemoval(){
        val entry=IptvEntry("one","ABC TV","https://example.invalid/video",sourceId="s",epgId="local-guide")
        val alias=IptvProgram("abc-tv","A",10,20,"s")
        val mapped=IptvProgram("local-guide","Mapped",30,40,"s")
        val entries=listOf(entry)
        val targets=setOf("local-guide")
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,1),HayTvEpgCoveragePolicy.current("s",entries,listOf(alias),emptySet(),15))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,0),HayTvEpgCoveragePolicy.current("s",entries,listOf(alias),emptySet(),15,targets))
        // A guide containing an exact but future match cannot fall back to
        // the active name alias even when the manual mapping is removed.
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,0),HayTvEpgCoveragePolicy.current("s",entries,listOf(alias,mapped),emptySet(),15))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,0),HayTvEpgCoveragePolicy.current("s",entries,listOf(alias,mapped),emptySet(),15,targets))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,1),HayTvEpgCoveragePolicy.current("s",entries,listOf(alias,mapped),emptySet(),30,targets))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,0),HayTvEpgCoveragePolicy.current("s",entries,listOf(alias,mapped),emptySet(),40,targets))
    }

    @Test fun currentExcludesNonActiveInvalidForeignLockedRadioAndDuplicateRecords(){
        fun tv(id:String,name:String=id)=IptvEntry(id,name,"https://example.invalid/video",sourceId="s")
        val entries=listOf(tv("active"),tv("expired"),tv("future"),tv("invalid"),tv("foreign-program"),
            tv("locked"),tv("radio").copy(kind="radio"),tv("no-id").copy(id=""),tv("foreign-entry").copy(sourceId="other"),tv("active"))
        val programs=listOf(IptvProgram("active","Now",10,20,"s"),IptvProgram("expired","Past",1,10,"s"),
            IptvProgram("future","Next",11,20,"s"),IptvProgram("invalid","Invalid",10,10,"s"),
            IptvProgram("foreign-program","Other source",10,20,"other"),IptvProgram("locked","Locked",10,20,"s"),
            IptvProgram("radio","Radio",10,20,"s"),IptvProgram("foreign-entry","Other",10,20,"other"))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(5,1),HayTvEpgCoveragePolicy.current("s",entries,programs,setOf("s|locked"),10))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(0,0),HayTvEpgCoveragePolicy.current("",entries,programs,emptySet(),10))
    }

    @Test fun currentDoesNotFallBackToActiveNameWhenExactGuideIsStale(){
        val entry=IptvEntry("1","ABC TV","https://example.invalid/video",sourceId="s",epgId="exact")
        val exact=IptvProgram("exact","Past",1,10,"s")
        val alias=IptvProgram("abc-tv","Wrong fallback",10,20,"s")
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,1),HayTvEpgCoveragePolicy.summarize("s",listOf(entry),listOf(exact,alias),emptySet()))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,0),HayTvEpgCoveragePolicy.current("s",listOf(entry),listOf(exact,alias),emptySet(),10))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,1),HayTvEpgCoveragePolicy.current("s",listOf(entry),listOf(alias),emptySet(),10))
    }

    @Test fun currentCombinesBothExactIdentitiesBeforeConsideringName(){
        val entry=IptvEntry("catalog","ABC TV","https://example.invalid/video",sourceId="s",epgId="explicit")
        val entries=listOf(entry)
        val catalog=IptvProgram("catalog","Catalog programme",10,20,"s")
        val explicit=IptvProgram("explicit","Explicit programme",20,30,"s")
        val alias=IptvProgram("abc-tv","Alias programme",30,40,"s")
        val programs=listOf(catalog,explicit,alias)
        // The guide collects programmes from both IDs rather than picking just one.
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,1),HayTvEpgCoveragePolicy.current("s",entries,programs,emptySet(),10))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,1),HayTvEpgCoveragePolicy.current("s",entries,programs,emptySet(),20))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,0),HayTvEpgCoveragePolicy.current("s",entries,programs,emptySet(),30))
        // An owner-defined manual target still overrides the other exact ID.
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,0),HayTvEpgCoveragePolicy.current("s",entries,programs,emptySet(),10,setOf("explicit")))
        assertEquals(HayTvEpgCoveragePolicy.Coverage(1,1),HayTvEpgCoveragePolicy.current("s",entries,programs,emptySet(),20,setOf("explicit")))
    }
}
