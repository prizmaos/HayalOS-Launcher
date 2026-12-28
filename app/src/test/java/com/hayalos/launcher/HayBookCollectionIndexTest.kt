package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookCollectionIndexTest {
    private fun book(id:String,title:String,author:String)=HayBookRecord(id,title,author,"epub","unused")
    @Test fun groupsRealAuthorLabelsAndKeepsUnknownDistinct() {
        val books=listOf(book("1","İlk"," Ömer   Seyfettin "),book("2","Son","ömer seyfettin"),book("3","Bilinmeyen",""),book("4","Başka","Anonim"))
        val groups=HayBookCollectionIndex.authors(books)
        assertEquals(3,groups.size)
        assertEquals(listOf("1","2"),groups.single{it.label.equals("Ömer Seyfettin",true)}.books.map{it.id})
        assertEquals("3",groups.single{it.key.isEmpty()}.books.single().id)
        assertEquals("4",groups.single{it.label=="Anonim"}.books.single().id)
        assertEquals(listOf("1","2"),HayBookCollectionIndex.filterAuthors(groups,"omer seyfettin").single().books.map{it.id})
        assertEquals("3",HayBookCollectionIndex.filterAuthors(groups,"bilinmeyen").single().books.single().id)
    }
    @Test fun noteSearchUsesTurkishAccentsAndKeepsOriginalIndexes() {
        val notes=listOf(HayBookNote(0,0,"İşaretli ilk bölüm"),HayBookNote(4,2,"Başka bir konu"),HayBookNote(10,7,"Işaretli son bölüm"))
        val found=HayBookCollectionIndex.filterNotes(notes,"isaretli bolum")
        assertEquals(listOf(0,2),found.map{it.index})
        assertEquals(listOf(0,1,2),HayBookCollectionIndex.filterNotes(notes,"").map{it.index})
        assertTrue(HayBookCollectionIndex.filterNotes(notes,"\u0301").isEmpty())
    }
    @Test fun notesReuseBoundedTimelineSliceWithoutChangingSourceIndexes(){
        val notes=(0..12).map{HayBookNote(it,0,"not")}
        val slice=HayBookBookmarkTimeline.slice(HayBookCollectionIndex.filterNotes(notes,"not"),2)
        assertEquals(3,slice.pages);assertEquals(2,slice.index);assertEquals(12,slice.items.single().index)
    }
}
