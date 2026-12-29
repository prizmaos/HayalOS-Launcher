package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookOutlineAndChapterPolicyTest {
    private val p=HayBookMetadataChapterPolicy
    @Test fun chapterTimesUseRealWindowOffsetAndKeepUnknownMetadataUnknown() {
        val rows=listOf(
            HayBookMetadataChapterPolicy.Raw(1000,3000,"Giriş",false),
            HayBookMetadataChapterPolicy.Raw(3000,null,null,false),
            HayBookMetadataChapterPolicy.Raw(7000,8000,"Hidden",true),
            HayBookMetadataChapterPolicy.Raw(0,1000,"Before current window",false),
            HayBookMetadataChapterPolicy.Raw(10_000,11_000,"Past file",false))
        val result=p.normalize(rows,5000,1000)
        assertEquals(2,result.entries.size)
        assertEquals(0L,result.entries[0].start)
        assertEquals(2000L,result.entries[0].end)
        assertEquals(2000L,result.entries[1].start)
        assertNull(result.entries[1].end)
        assertNull(result.entries[1].title)
        assertEquals(result.entries[0],p.current(result.entries,1000))
        assertNull(p.current(result.entries,2500))
        assertEquals(result.entries[1],p.next(result.entries,0))
    }
    @Test fun conflictingMetadataHiddenAndInvalidTimesDoNotInventChapterTargets() {
        val rows=listOf(HayBookMetadataChapterPolicy.Raw(1000,2000,"First",false),HayBookMetadataChapterPolicy.Raw(1000,2000,"Different",false),
            HayBookMetadataChapterPolicy.Raw(0,500,"Start",false),HayBookMetadataChapterPolicy.Raw(0,500,"Start",false),HayBookMetadataChapterPolicy.Raw(-1,null,"Invalid",false))
        val result=p.normalize(rows,3500,0)
        assertEquals(listOf(0L),result.entries.map{it.start})
        assertTrue(result.partial)
        assertTrue(p.normalize(rows,-1,0).entries.isEmpty())
        assertTrue(p.normalize(rows,3500,-1).entries.isEmpty())
    }
    @Test fun pdfOutlineWireAcceptsOnlyLocalPageIndexAndStrictBoundedFields() {
        val raw="""{"version":1,"pageCount":3,"partial":false,"skipped":1,"entries":[{"title":"Birinci bölüm","page":0,"depth":0},{"title":"İkinci bölüm","page":2,"depth":1}]}"""
        val result=HayBookPdfOutlinePolicy.decode(raw,3)!!
        assertEquals(listOf(0,2),result.entries.map{it.page})
        assertEquals(1,result.entries.last().depth)
        assertNull(HayBookPdfOutlinePolicy.decode(raw,4))
        assertNull(HayBookPdfOutlinePolicy.decode(raw.replace("\"page\":2","\"page\":3"),3))
        assertNull(HayBookPdfOutlinePolicy.decode(raw.replace("\"page\":2","\"page\":\"2\""),3))
        assertNull(HayBookPdfOutlinePolicy.decode(raw.replace("\"depth\":1","\"depth\":13"),3))
        assertNull(HayBookPdfOutlinePolicy.decode(raw.replace("\"depth\":1","\"depth\":1,\"url\":\"https://example.invalid\""),3))
    }
}
