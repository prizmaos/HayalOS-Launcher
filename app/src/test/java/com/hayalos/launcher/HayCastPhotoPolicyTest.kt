package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayCastPhotoPolicyTest{
    @Test fun selectionIsOrderedUniqueBoundedAndAvailable(){
        val available=setOf("a","b","c")
        val a=HayCastPhotoPolicy.toggle(emptyList(),available,"b")
        val b=HayCastPhotoPolicy.toggle(a,available,"a")
        assertEquals(listOf("b","a"),b)
        assertEquals(b,HayCastPhotoPolicy.toggle(b,available,"not-here"))
        assertEquals(listOf("a"),HayCastPhotoPolicy.toggle(b,available,"b"))
        assertEquals(listOf("a"),HayCastPhotoPolicy.prune(b,setOf("a")))
        assertEquals(30,HayCastPhotoPolicy.prune((1..40).map{it.toString()},(1..40).map{it.toString()}.toSet()).size)
    }
    @Test fun reorderAndNavigationNeverWrapUnlessExplicit(){
        val q=listOf("a","b","c")
        assertEquals(listOf("b","a","c"),HayCastPhotoPolicy.move(q,"a",1))
        assertEquals(q,HayCastPhotoPolicy.move(q,"a",-1))
        assertNull(HayCastPhotoPolicy.nextIndex(q.size,2,1,false))
        assertEquals(0,HayCastPhotoPolicy.nextIndex(q.size,2,1,true))
        assertEquals(2,HayCastPhotoPolicy.nextIndex(q.size,0,-1,true))
    }
}
