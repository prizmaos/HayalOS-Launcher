package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookSavedCollectionsTest {
    private val rule=HayBookSavedCollections.Rule("Aile kitapları","pdf",HayBookSmartCollections.Status.ALL,
        "Hikâye","tr",true,"Çocuk","masal",HayBookSmartCollections.Sort.AUTHOR)
    @Test fun validAndBounded(){
        assertTrue(rule.valid())
        assertFalse(rule.copy(name="").valid())
        assertFalse(rule.copy(name=" "+"A").valid())
        assertFalse(rule.copy(name="a".repeat(41)).valid())
        assertFalse(rule.copy(query="a".repeat(101)).valid())
        assertFalse(rule.copy(genre="\n").valid())
        assertFalse(rule.copy(format="").valid())
    }
    @Test fun defaultsAndIndependentFilters(){
        assertTrue(rule.copy(format=null,genre=null,language=null,age=null,query="",favoriteOnly=false).valid())
        assertNotEquals(rule,rule.copy(sort=HayBookSmartCollections.Sort.RECENT))
    }
}
