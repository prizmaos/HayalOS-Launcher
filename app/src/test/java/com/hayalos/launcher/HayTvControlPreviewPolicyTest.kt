package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvControlPreviewPolicyTest{
    private val scope=HayTvControlPreviewPolicy.Scope("hayalos","live","source|item","MAIN")
    @Test fun panelDraftRequiresExactOwnerScopeAndTime(){
        val draft=HayTvControlPreviewPolicy.Draft.Panel("epg",HayTvPanelStudioPolicy.Placement(),HayTvPanelStudioPolicy.Placement(true,115))
        val preview=HayTvControlPreviewPolicy.begin(scope,draft,1000L)!!
        assertTrue(HayTvControlPreviewPolicy.valid(preview,scope,1001L,true,true))
        assertFalse(HayTvControlPreviewPolicy.valid(preview,scope,16000L,true,true))
        assertFalse(HayTvControlPreviewPolicy.valid(preview,scope.copy(entry="source|other"),1001L,true,true))
        assertFalse(HayTvControlPreviewPolicy.valid(preview,scope,1001L,true,false))
        assertNull(HayTvControlPreviewPolicy.begin(scope.copy(mode="movie"),draft,1000L))
        assertNull(HayTvControlPreviewPolicy.begin(scope.copy(profile="CHILD"),draft,1000L))
    }
    @Test fun quickDraftCopiesCallerListAndRejectsDuplicates(){
        val next=mutableListOf("mute","aspect")
        val draft=HayTvControlPreviewPolicy.Draft.Quick(emptyList(),next)
        val preview=HayTvControlPreviewPolicy.begin(scope,draft,10L)
        assertNotNull(preview)
        next.clear()
        assertEquals(listOf("mute","aspect"),(preview!!.draft as HayTvControlPreviewPolicy.Draft.Quick).next)
        assertNull(HayTvControlPreviewPolicy.begin(scope,HayTvControlPreviewPolicy.Draft.Quick(emptyList(),listOf("mute","mute")),10L))
    }
    @Test fun utilityPriorityDoesNotMoveMandatoryOrDuplicateControls(){
        val ids=listOf(null,"aspect",null,"quality","mute","mute","audio_track")
        assertEquals(listOf(0,3,2,6,4,5,1),HayTvQuickControlPolicy.utilityOrder(ids,listOf("quality","audio_track","aspect")))
        assertEquals(ids.indices.toList(),HayTvQuickControlPolicy.utilityOrder(ids,emptyList()))
    }
}
