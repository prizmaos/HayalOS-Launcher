package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookSeriesCollectionsTest {
    private fun book(id:String,title:String,author:String)=HayBookRecord(id,title,author,"epub","unused")
    @Test fun numberedVolumesBeforeUnknownAndConflictingPublishersSeparate() {
        val a=book("a","İkinci","Ömer Seyfettin")
        val b=book("b","İlk","ömer seyfettin")
        val c=book("c","Ek","Ömer Seyfettin")
        val d=book("d","Başka","Ömer Seyfettin")
        val e=book("e","Serisiz","Ömer Seyfettin")
        val all=listOf(
            a to HayBookBibliographic(publisher="Yayınevi A",series=" Masallar ",volume="2"),
            b to HayBookBibliographic(publisher="yayınevi a",series="masallar",volume="1"),
            c to HayBookBibliographic(publisher="Yayınevi A",series="Masallar"),
            d to HayBookBibliographic(publisher="Yayınevi B",series="Masallar",volume="1"),
            e to HayBookBibliographic()
        )
        val groups=HayBookCollectionIndex.series(all)
        assertEquals(2,groups.size)
        val group=groups.single{it.entries.size==3}
        assertEquals(listOf("b","a","c"),group.entries.map{it.record.id})
        assertEquals(listOf(1,2,null),group.entries.map{it.volume})
        assertEquals("Yayınevi A",HayBookCollectionIndex.filterSeries(groups,"omER masallar yayinevi a").single().publisher)
        assertEquals("Yayınevi B",HayBookCollectionIndex.filterSeries(groups,"masallar b").single().publisher)
        assertTrue(HayBookCollectionIndex.filterSeries(groups,"masallar z").isEmpty())
        assertEquals(1,HayBookCollectionIndex.filterSeries(groups,"ikinci").size)
        assertTrue(HayBookCollectionIndex.filterSeries(groups,"serisiz").isEmpty())
    }
    @Test fun duplicateIdentityAndInvalidMetadataDoNotCreateSeries() {
        val record=book("1","Kitap","Yazar")
        val valid=HayBookBibliographic(series="Seri",volume="1")
        assertTrue(HayBookCollectionIndex.series(listOf(record to valid,record to valid)).isEmpty())
        assertTrue(HayBookCollectionIndex.series(listOf(record to valid.copy(volume="-4"))).isEmpty())
        assertTrue(HayBookCollectionIndex.series(listOf(record to valid.copy(series=""))).isEmpty())
    }
}
