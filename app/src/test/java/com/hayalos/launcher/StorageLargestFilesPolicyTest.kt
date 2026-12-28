package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class StorageLargestFilesPolicyTest {
    @Test fun boundedLargestFirstAndNoAbsolutePath() {
        var list=emptyList<StorageLargestFilesPolicy.Item>()
        for(i in 1..30) list=StorageLargestFilesPolicy.offer(list,"file-$i.mp4",i.toLong())
        assertEquals(10,list.size)
        assertEquals((30L downTo 21L).toList(),list.map{it.bytes})
        assertTrue(StorageLargestFilesPolicy.offer(list,"small",1L)==list)
        val safe=StorageLargestFilesPolicy.offer(emptyList(),"/private/user/clip\u202E.mp4",100).single()
        assertEquals("clip.mp4",safe.label)
        assertEquals(100L,safe.bytes)
    }

    @Test fun duplicateNamesRepresentSeparateMeasuredFilesAndTiesAreStable() {
        var list=emptyList<StorageLargestFilesPolicy.Item>()
        for(name in listOf("z","a","a"))list=StorageLargestFilesPolicy.offer(list,name,12)
        assertEquals(listOf("a","a","z"),list.map{it.label})
        assertEquals(list,StorageLargestFilesPolicy.offer(list,"bad",-1))
        assertEquals(120,StorageLargestFilesPolicy.offer(emptyList(),"x".repeat(300),1).single().label.length)
    }
}
