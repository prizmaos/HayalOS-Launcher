package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookNoteStudioPolicyTest{
    private val rows=listOf(
        HayBookNote(4,12,"Çınar ailesi"),
        HayBookNote(1,8,"Okuma notu"),
        HayBookNote(1,2,"ÇINAR ve yazı"),
        HayBookNote(99,0,"Eski baskı"))
    @Test fun currentPageAndSearchIntersectKeepingOriginalIndices(){
        val selected=HayBookNoteStudioPolicy.project(rows,"cinar",HayBookNoteStudioPolicy.Order.READING,1,5)
        assertEquals(listOf(2),selected.map{it.index})
        assertEquals(rows[2],selected.single().value)
        assertTrue(HayBookNoteStudioPolicy.project(rows,"",HayBookNoteStudioPolicy.Order.OLDEST,99,5).isEmpty())
        assertEquals(listOf(1,2),HayBookNoteStudioPolicy.project(rows,"",HayBookNoteStudioPolicy.Order.OLDEST,1,5).map{it.index})
    }
    @Test fun sortByStorageOrderAndReadingOrderDoesNotRewriteNotes(){
        assertEquals(listOf(0,1,2,3),HayBookNoteStudioPolicy.project(rows,"",HayBookNoteStudioPolicy.Order.OLDEST,null,5).map{it.index})
        assertEquals(listOf(3,2,1,0),HayBookNoteStudioPolicy.project(rows,"",HayBookNoteStudioPolicy.Order.NEWEST,null,5).map{it.index})
        assertEquals(listOf(2,1,0,3),HayBookNoteStudioPolicy.project(rows,"",HayBookNoteStudioPolicy.Order.READING,null,5).map{it.index})
        assertEquals("Çınar ailesi",rows[0].text)
    }
    @Test fun replacePreservesCoordinatesAndOtherRows(){
        val changed=HayBookNoteStudioPolicy.change(rows,1,rows[1],"  Yeni açıklama  ")!!
        assertEquals(rows[1].copy(text="Yeni açıklama"),changed[1])
        assertEquals(rows[0],changed[0])
        assertEquals(rows[2],changed[2])
        assertEquals(rows[3],changed[3])
        assertEquals(rows,HayBookNoteStudioPolicy.change(rows,1,rows[1],"Okuma notu"))
    }
    @Test fun staleBlankOversizeAndDuplicateEditsFailClosed(){
        assertNull(HayBookNoteStudioPolicy.change(rows,1,rows[2],"Başka"))
        assertNull(HayBookNoteStudioPolicy.change(rows,8,rows[1],"Başka"))
        assertNull(HayBookNoteStudioPolicy.change(rows,1,rows[1],"   "))
        assertNull(HayBookNoteStudioPolicy.change(rows,1,rows[1],"A".repeat(2001)))
        val sameAnchor=rows+rows[1].copy(text="Yeni")
        assertNull(HayBookNoteStudioPolicy.change(sameAnchor,1,rows[1],"Yeni"))
        assertEquals(2000,HayBookNoteStudioPolicy.change(rows,1,rows[1],"A".repeat(2000))!![1].text.length)
    }
    @Test fun deleteTargetsExactIndexAndLeavesDuplicateRecordUntouched(){
        val duplicate=rows+rows[1]
        val removed=HayBookNoteStudioPolicy.change(duplicate,1,rows[1],null)!!
        assertEquals(listOf(rows[0],rows[2],rows[3],rows[1]),removed)
        assertNull(HayBookNoteStudioPolicy.change(rows,1,rows[2],null))
    }
    @Test fun pendingProjectionCanBeCancelled(){
        var count=0
        try{
            HayBookNoteStudioPolicy.project(rows,"",HayBookNoteStudioPolicy.Order.READING,null,5){
                if(++count==2)throw java.util.concurrent.CancellationException()
            }
            fail("must cancel")
        }catch(_:java.util.concurrent.CancellationException){assertEquals(2,count)}
    }
}
