package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookBibliographicBulkTest {
    private fun record(id:String)=HayBookRecord(id,id,"Yazar","epub","unused")
    private fun entry(id:String)=HayBookBibliographicBulkPolicy.Selection(record(id),HayBookBibliographic("9780306406157","Eski","Seri","2","Açıklama"))
    @Test fun batchOnlyChangesExplicitFieldsAndKeepsUniqueIdentity(){
        val changes=HayBookBibliographicBulkPolicy.preview(listOf(entry("a"),entry("b")),"Yeni",null)!!
        assertEquals(2,changes.size)
        assertTrue(changes.all{it.after==it.before.copy(publisher="Yeni")})
        assertEquals("2",changes.first().after.volume)
        assertEquals("9780306406157",changes.first().after.isbn)
        assertNull(HayBookBibliographicBulkPolicy.preview(listOf(entry("a"),entry("a")),"Yeni",null))
    }
    @Test fun preventsSilentSeriesClearAndLargeOrNoChangeSelection(){
        assertNull(HayBookBibliographicBulkPolicy.preview(listOf(entry("a")),null,""))
        assertNull(HayBookBibliographicBulkPolicy.preview(listOf(entry("a")),"Eski",null))
        assertNull(HayBookBibliographicBulkPolicy.preview((1..21).map{entry(it.toString())},"Yeni",null))
        assertEquals("Yeni Seri",HayBookBibliographicBulkPolicy.preview(listOf(entry("a")),null,"Yeni Seri")!!.single().after.series)
    }
}
