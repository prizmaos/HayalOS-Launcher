package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookBibliographicPolicyTest{
    @Test fun isbnChecksumAndNormalization(){
        assertEquals("9780306406157",HayBookBibliographicPolicy.isbn("978-0-306-40615-7"))
        assertEquals("0306406152",HayBookBibliographicPolicy.isbn("0-306-40615-2"))
        assertEquals("080442957X",HayBookBibliographicPolicy.isbn("0-8044-2957-x"))
        assertNull(HayBookBibliographicPolicy.isbn("9780306406158"))
        assertNull(HayBookBibliographicPolicy.isbn("0000000000000"))
        assertEquals("",HayBookBibliographicPolicy.isbn(""))
    }
    @Test fun validatesSeriesAndTextBounds(){
        assertNotNull(HayBookBibliographicPolicy.normalize(HayBookBibliographic(series=" Diziler ",volume="2",publisher=" Örnek ")))
        assertNull(HayBookBibliographicPolicy.normalize(HayBookBibliographic(volume="2")))
        assertNull(HayBookBibliographicPolicy.normalize(HayBookBibliographic(series="Seri",volume="10001")))
        assertNull(HayBookBibliographicPolicy.normalize(HayBookBibliographic(description="x".repeat(1001))))
        assertNull(HayBookBibliographicPolicy.normalize(HayBookBibliographic(publisher="a\u0000b")))
    }
    @Test fun searchCombinesActualMetadataAndFilters(){
        val entry=HayBookSmartCollections.Entry(HayBookRecord("a","Kış","Yazar","epub","unused"),true,true,HayBookTags(language="Türkçe",genre="Roman"),bibliographic=HayBookBibliographic("9780306406157","Işık Yayınları","Gece","2","Eski İstanbul"))
        val args=listOf(entry)
        assertEquals(listOf("a"),HayBookSmartCollections.filter(args,"epub",HayBookSmartCollections.Status.OPENED,"Roman","Türkçe",true,query="isik istanbul 978-0-306-40615-7").map{it.record.id})
        assertTrue(HayBookSmartCollections.filter(args,"pdf",HayBookSmartCollections.Status.ALL,null,null,false,query="gece").isEmpty())
        assertTrue(HayBookSmartCollections.filter(args,null,HayBookSmartCollections.Status.ALL,null,null,false,query="gece bilinmeyen").isEmpty())
    }
}
