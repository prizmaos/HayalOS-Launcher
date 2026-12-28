package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookEditionPolicyTest {
    private val pdf=HayBookEditionPolicy.Member("p","pdf")
    private val epub=HayBookEditionPolicy.Member("e","epub")
    private val audio=HayBookEditionPolicy.Member("a","mp3")
    private val group=HayBookEditionPolicy.Group("g",listOf(pdf,epub))
    @Test fun groupsDistinctFormatsOnly(){
        assertTrue(HayBookEditionPolicy.valid(listOf(group)))
        assertFalse(HayBookEditionPolicy.valid(listOf(group.copy(members=listOf(pdf,pdf)))))
        assertFalse(HayBookEditionPolicy.valid(listOf(group.copy(members=listOf(pdf,epub.copy(format="pdf"))))))
        assertFalse(HayBookEditionPolicy.valid(listOf(group.copy(members=listOf(pdf)))))
        assertFalse(HayBookEditionPolicy.valid(listOf(group.copy(members=listOf(pdf,epub.copy(format="unknown"))))))
    }
    @Test fun noDuplicateMembershipOrStaleGroup(){
        assertNull(HayBookEditionPolicy.replace(listOf(group),null,HayBookEditionPolicy.Group("h",listOf(pdf,audio))))
        assertNull(HayBookEditionPolicy.replace(listOf(group),group.copy(members=listOf(pdf,audio)),group.copy(members=listOf(pdf,epub,audio))))
        assertNull(HayBookEditionPolicy.replace(listOf(group),group,group.copy(id="h")))
        assertNull(HayBookEditionPolicy.unlink(listOf(group),group.copy(members=listOf(pdf,audio))))
    }
    @Test fun addAndUnlinkOnlyTarget(){
        val other=HayBookEditionPolicy.Group("other",listOf(pdf.copy(id="p2"),epub.copy(id="e2")))
        val next=group.copy(members=listOf(pdf,epub,audio))
        assertEquals(listOf(next,other),HayBookEditionPolicy.replace(listOf(group,other),group,next))
        assertEquals(listOf(other),HayBookEditionPolicy.unlink(listOf(group,other),group))
        assertEquals(listOf(other,group),HayBookEditionPolicy.replace(listOf(other),null,group))
    }
    @Test fun limitsAndMalformedMembers(){
        val oversized=(1..65).map{HayBookEditionPolicy.Group("g$it",listOf(pdf.copy(id="p$it"),epub.copy(id="e$it")))}
        assertFalse(HayBookEditionPolicy.valid(oversized))
        assertFalse(HayBookEditionPolicy.valid(listOf(group.copy(id=""))))
        assertFalse(HayBookEditionPolicy.valid(listOf(group.copy(members=listOf(pdf.copy(id=""),epub)))))
        assertFalse(HayBookEditionPolicy.valid(listOf(group.copy(members=(1..9).map{pdf.copy(id="p$it")}+epub))))
    }
}
