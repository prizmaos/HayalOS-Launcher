package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookRightsAndConfirmedSeriesTest{
    @Test fun exactProviderEvidence(){
        assertTrue(HayBookCatalogRights.gutenbergAllowed(45,45,false,setOf("en"),"en",setOf("text/plain; charset=utf-8")))
        assertFalse(HayBookCatalogRights.gutenbergAllowed(45,45,null,setOf("en"),"en",setOf("text/plain")))
        assertFalse(HayBookCatalogRights.gutenbergAllowed(45,47,false,setOf("en"),"en",setOf("text/plain")))
        assertFalse(HayBookCatalogRights.gutenbergAllowed(45,45,false,setOf("en"),"tr",setOf("text/plain")))
        assertTrue(HayBookCatalogRights.wikiAllowed("Falaka","Falaka",0,setOf("Kategori:KM-Türkiye"),false))
        assertFalse(HayBookCatalogRights.wikiAllowed("Falaka","Falaka",0,setOf("Kategori:Lisans şablonu olmayan çeviriler","Kategori:KM-Türkiye"),false))
        assertFalse(HayBookCatalogRights.wikiAllowed("Falaka","Falaka",0,setOf("Kategori:KM-ABD"),false))
        val current="Kategori:Türkiye'de yayımlanan kamu malı eserler"
        assertTrue(HayBookCatalogRights.wikiAllowed("Nutuk","Nutuk",0,setOf(current),false))
        assertFalse(HayBookCatalogRights.wikiAllowed("Nutuk","Nutuk",0,setOf(current,"Kategori:Telif bilgisi bulunmayan maddeler"),false))
        assertFalse(HayBookCatalogRights.wikiAllowed("Nutuk","Nutuk",0,setOf(current,"Kategori:Kaynaksız metinler"),false))
        assertFalse(HayBookCatalogRights.wikiAllowed("Nutuk","Nutuk",0,setOf("Kategori:Türkiye'de yayımı serbest eserler"),false))
        assertFalse(HayBookCatalogRights.wikiAllowed("Nutuk","Başka eser",0,setOf(current),false))
    }
    @Test fun confirmedSeriesOnlyExact(){
        val good=HayBookCatalog(47,"Anne of Avonlea","Lucy Maud Montgomery","Çocuk ve masal","en")
        assertEquals(2,HayBookRelatedCatalogPolicy.confirmedSeries(good)?.volume)
        assertNull(HayBookRelatedCatalogPolicy.confirmedSeries(good.copy(title="Other")))
        assertNull(HayBookRelatedCatalogPolicy.confirmedSeries(good.copy(id=123)))
        assertNull(HayBookRelatedCatalogPolicy.confirmedSeries(good.copy(wikiPage="Anne")))
    }
}
