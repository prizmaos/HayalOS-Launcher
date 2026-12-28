package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookBookmarkTimelineTest {
    @Test fun textMarksSortByPositionAndKeepInvalidForDeletion() {
        val invalid=HayBookPosition(50,0)
        val first=HayBookPosition(0,10)
        val second=HayBookPosition(2,1)
        val later=HayBookPosition(2,15)
        assertEquals(listOf(first,second,later,invalid),HayBookBookmarkTimeline.ordered(listOf(invalid,later,second,first),false,12))
        assertFalse(HayBookBookmarkTimeline.valid(invalid,false,12))
        assertFalse(HayBookBookmarkTimeline.valid(HayBookPosition(1,-1),false,12))
    }
    @Test fun audioMarksUseMediaTimeEvenWithoutTextPages() {
        val first=HayBookPosition(audio=1000)
        val later=HayBookPosition(audio=3723000)
        val invalid=HayBookPosition(audio=-1)
        assertEquals(listOf(first,later,invalid),HayBookBookmarkTimeline.ordered(listOf(later,invalid,first),true,0))
        assertEquals("1:02:03",HayBookBookmarkTimeline.audioLabel(later.audio))
        assertEquals("00:01",HayBookBookmarkTimeline.audioLabel(first.audio))
        assertTrue(HayBookBookmarkTimeline.valid(first,true,0))
    }
    @Test fun paginationAndPreviewAreBoundedWithoutChangingAnchors() {
        val marks=(0..12).map{HayBookPosition(it)}
        val slice=HayBookBookmarkTimeline.slice(marks,99)
        assertEquals(2,slice.index);assertEquals(3,slice.pages);assertEquals(listOf(marks.last()),slice.items)
        assertEquals(0,HayBookBookmarkTimeline.slice(emptyList<HayBookPosition>(),4).index)
        assertEquals("Seçilen metin",HayBookBookmarkTimeline.preview("başlangıç Seçilen\n metin",10))
        assertEquals("",HayBookBookmarkTimeline.preview("sayfa",90))
        assertTrue(HayBookBookmarkTimeline.preview("x".repeat(300),0).length<=121)
        assertEquals(0f,HayBookBookmarkTimeline.progress(HayBookPosition(page=0),3),.001f)
        assertEquals(1f,HayBookBookmarkTimeline.progress(HayBookPosition(page=2),3),.001f)
    }
}
