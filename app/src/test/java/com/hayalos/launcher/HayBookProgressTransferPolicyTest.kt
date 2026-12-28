package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookProgressTransferPolicyTest {
    private val digest="a".repeat(64)
    private val old=HayBookProgressTransferPolicy.Snapshot(digest,10,HayBookPosition(2,1,0),
        listOf(HayBookPosition(1,0,0)),listOf(HayBookNote(2,1,"Yerel")))
    @Test fun mergesNewAnnotationsWithoutReplacingLocalPositionByDefault() {
        val incoming=old.copy(position=HayBookPosition(7,0,0),marks=listOf(HayBookPosition(3,0,0)),
            notes=listOf(HayBookNote(2,1,"Gelen"),HayBookNote(2,1,"Yerel")))
        val merged=requireNotNull(HayBookProgressTransferPolicy.merge(old,incoming,false))
        assertEquals(old.position,merged.position)
        assertEquals(listOf(HayBookPosition(1,0,0),HayBookPosition(3,0,0)),merged.marks)
        assertEquals(listOf("Yerel","Gelen"),merged.notes.map{it.text})
        assertEquals(incoming.position,HayBookProgressTransferPolicy.merge(old,incoming,true)?.position)
        assertEquals(merged,HayBookProgressTransferPolicy.merge(merged,incoming,false))
    }
    @Test fun rejectsDifferentDigestPageCountAndInvalidOrOversizeEntries() {
        assertNull(HayBookProgressTransferPolicy.merge(old,old.copy(digest="b".repeat(64)),false))
        assertNull(HayBookProgressTransferPolicy.merge(old,old.copy(total=11),false))
        assertNull(HayBookProgressTransferPolicy.merge(old,old.copy(position=HayBookPosition(10,0,0)),false))
        assertNull(HayBookProgressTransferPolicy.merge(old,old.copy(position=HayBookPosition(0,0,30)),false))
        assertNull(HayBookProgressTransferPolicy.merge(old,old.copy(notes=listOf(HayBookNote(2,0,"a".repeat(2001)))),false))
    }
}
