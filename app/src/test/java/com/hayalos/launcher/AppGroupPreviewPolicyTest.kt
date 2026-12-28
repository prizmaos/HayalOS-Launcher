package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class AppGroupPreviewPolicyTest {
    @Test fun onlyVisibleAssignedAppsAndUniqueKeysInInputOrder(){
        val list=listOf("a","b","c","a","d")
        val selected=AppGroupPreviewPolicy.members(list,{it},mapOf("a" to "F","b" to "F","c" to "G","d" to "F"),"F",setOf("b"))
        assertEquals(listOf("a","d"),selected)
        assertTrue(AppGroupPreviewPolicy.members(list,{it},emptyMap(),"F",emptySet()).isEmpty())
    }
    @Test fun emptyNameNeverMatchesUnassigned(){
        assertTrue(AppGroupPreviewPolicy.members(listOf("a"),{it},mapOf("a" to ""),"",emptySet()).isEmpty())
    }
}
