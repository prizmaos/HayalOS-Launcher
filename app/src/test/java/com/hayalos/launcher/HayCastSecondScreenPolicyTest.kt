package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayCastSecondScreenPolicyTest {
    private fun item(i:Int)=HayCastRemoteItem("s","id$i","Kanal $i","live","")
    @Test fun windowOnlyCurrentAndBoundedAndFresh(){
        val items=(0..30).map(::item)
        val w=HayCastSecondScreenPolicy.window(items,"s","id20")
        assertEquals(11,w.size);assertEquals("id20",w.single{it.active}.id)
        assertTrue(HayCastSecondScreenPolicy.window(items,"s","absent").isEmpty())
        val s=HayCastSecondScreenPolicy.Snapshot(w,emptyList(),100)
        assertNotNull(HayCastSecondScreenPolicy.visible(s,items,6600,1000))
        assertNull(HayCastSecondScreenPolicy.visible(s,items,6601,1000))
        assertNull(HayCastSecondScreenPolicy.visible(s,items.filterNot{it.id=="id20"},500,1000))
        assertEquals(10,HayCastSecondScreenPolicy.visible(s,items.filterNot{it.id==w.first().id},500,1000)!!.channels.size)
    }
    @Test fun guideFiltersStaleInvalidAndDuplicate(){
        val p=HayCastSecondScreenPolicy.Program("Şimdi",100,500)
        val next=HayCastSecondScreenPolicy.Program("Sonra",500,800)
        assertEquals(listOf(p,next),HayCastSecondScreenPolicy.upcoming(listOf(next,p,p,
            p.copy(title="Eski",startMs=0,endMs=100),p.copy(title="",startMs=300)),200))
    }
}
