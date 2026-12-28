package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class MediaDetailShelfPolicyTest {
    private fun item(id:String,source:String="s",kind:String="movie") =
        MediaDetailShelfPolicy.Identity(id,kind,source,id)

    @Test fun onlyAdjacentCurrentEligibleItemsWithoutWrap(){
        val a=item("a");val b=item("b");val c=item("c")
        assertNull(MediaDetailShelfPolicy.neighbor(listOf(a,b,c),a,-1){true})
        assertEquals(c,MediaDetailShelfPolicy.neighbor(listOf(a,b,c),a,1){it!=b})
        assertNull(MediaDetailShelfPolicy.neighbor(listOf(a,b,c),c,1){true})
        assertNull(MediaDetailShelfPolicy.neighbor(listOf(a,c),b,1){true})
    }
    @Test fun ambiguousIdsAndDifferentKindNeverBecomeTargets(){
        val a=item("a");val b=item("b");val duplicate=item("b","other");val series=item("c",kind="series");val d=item("d")
        assertEquals(d,MediaDetailShelfPolicy.neighbor(listOf(a,b,duplicate,series,d),a,1){true})
        assertNull(MediaDetailShelfPolicy.neighbor(listOf(a,a,d),a,1){true})
        assertNull(MediaDetailShelfPolicy.neighbor(listOf(a,d),a,2){true})
    }
}
