package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookSmartCollectionsTest {
    private val entries = listOf(
        HayBookSmartCollections.Entry(HayBookRecord("a","A","Yazar","EPUB","unused"),true,true,HayBookTags(language="Türkçe",genre="Roman")),
        HayBookSmartCollections.Entry(HayBookRecord("b","B","Yazar","pdf","unused"),false,true,HayBookTags(language="Türkçe",genre="Roman")),
        HayBookSmartCollections.Entry(HayBookRecord("c","C","Yazar","epub","unused"),true,false,HayBookTags(language="English",genre="Roman"))
    )
    @Test fun allFiltersIntersectAndFormatIgnoresCase(){
        assertEquals(listOf("a"),HayBookSmartCollections.filter(entries,"epub",HayBookSmartCollections.Status.OPENED,"Roman","Türkçe",true).map{it.record.id})
    }
    @Test fun unopenedAndEmptyMatch(){
        assertEquals(listOf("b"),HayBookSmartCollections.filter(entries,null,HayBookSmartCollections.Status.UNOPENED,null,null,false).map{it.record.id})
        assertTrue(HayBookSmartCollections.filter(entries,"mobi",HayBookSmartCollections.Status.ALL,null,null,false).isEmpty())
    }
    @Test fun duplicateIdsAreNotRenderedTwice(){
        assertEquals(listOf("a","b","c"),HayBookSmartCollections.filter(entries.reversed()+entries.first(),null,HayBookSmartCollections.Status.ALL,null,null,false).map{it.record.id})
    }
    @Test fun ageAndAccentInsensitiveTitleAuthorSearchIntersect(){
        val child=entries.first().copy(record=entries.first().record.copy(title="Şiir",author="Işık"),tags=HayBookTags(age="Çocuk",language="Türkçe",genre="Roman"))
        assertEquals(listOf("a"),HayBookSmartCollections.filter(listOf(child,entries[1]),null,HayBookSmartCollections.Status.ALL,null,null,false,age="Çocuk",query="siir isik").map{it.record.id})
        assertTrue(HayBookSmartCollections.filter(listOf(child),null,HayBookSmartCollections.Status.ALL,null,null,false,age="Yetişkin",query="şiir").isEmpty())
    }
    @Test fun actualLastOpenedAndAuthorOrdering(){
        val data=listOf(entries[0].copy(openedAt=40,record=entries[0].record.copy(author="Z")),entries[1].copy(openedAt=0,record=entries[1].record.copy(author="")),entries[2].copy(openedAt=80,record=entries[2].record.copy(author="A")))
        assertEquals(listOf("c","a","b"),HayBookSmartCollections.filter(data,null,HayBookSmartCollections.Status.ALL,null,null,false,sort=HayBookSmartCollections.Sort.RECENT).map{it.record.id})
        assertEquals(listOf("c","a","b"),HayBookSmartCollections.filter(data,null,HayBookSmartCollections.Status.ALL,null,null,false,sort=HayBookSmartCollections.Sort.AUTHOR).map{it.record.id})
    }
}
