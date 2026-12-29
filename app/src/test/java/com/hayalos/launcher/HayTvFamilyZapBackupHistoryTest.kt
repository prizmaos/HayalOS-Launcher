package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvFamilyZapBackupHistoryTest{
    private val s=IptvSource("a","Kaynak A","m3u","https://example.invalid/list-a",username="user")
    private val t=IptvSource("b","Kaynak B","m3u","https://example.invalid/list-b")
    private val primary=IptvEntry("one","Kanal 1","https://stream.example.invalid/a.m3u8",sourceId="a")
    private val target=primary.copy(sourceId="b",streamUrl="https://stream.example.invalid/b.m3u8")
    @Test fun childUnknownDeniedAndReviewBoundToExactEntry(){
        val policy=HayTvFamilyAgePolicy
        val initial=HayTvFamilyAgePolicy.State()
        assertFalse(policy.allows("CHILD",initial,s,primary))
        assertTrue(policy.allows("MAIN",initial,s,primary))
        val key=requireNotNull(policy.reviewKey(s,primary))
        val reviewed=requireNotNull(policy.editReview(initial,key,7))
        assertTrue(policy.allows("CHILD",reviewed,s,primary))
        assertFalse(policy.allows("CHILD",reviewed.copy(maxAge=6),s,primary))
        assertFalse(policy.allows("CHILD",reviewed,s,primary.copy(streamUrl="https://different.invalid/a")))
        assertFalse(policy.allows("CHILD",reviewed,s.copy(username="different"),primary))
        assertFalse(policy.allows("CHILD",reviewed,t,target))
        assertTrue(policy.allows("CHILD",reviewed.copy(allowUnknown=true),t,target))
        assertFalse(requireNotNull(policy.editReview(reviewed,key,null)).reviews.containsKey(key))
    }
    @Test fun manualLogoIsSourceScopedAndNotAnAutomaticStreamOverride(){
        val key=HayTvManualLogoStore.key(s,primary)
        assertNotNull(key)
        assertEquals(key,HayTvManualLogoStore.key(s,primary.copy(streamUrl="https://different.invalid/live")))
        assertNotEquals(key,HayTvManualLogoStore.key(t,target))
        assertNull(HayTvManualLogoStore.key(t,primary))
        assertNull(HayTvManualLogoStore.key(s,primary.copy(kind="movie")))
    }
    @Test fun quickPanelUsesClosedVocabularyAndZapOrder(){
        val p=HayTvQuickControlPolicy
        assertTrue(p.valid(listOf("mute","zap","speed")))
        assertFalse(p.valid(listOf("mute","mute")))
        assertFalse(p.valid(listOf("shell")))
        assertFalse(p.available("speed","live",true,true,false))
        assertFalse(p.available("seek_forward","radio",true,true,false))
        assertFalse(p.available("mute","movie",true,true,true))
        assertTrue(p.available("zap","live",false,false,false))
        val rows=p.zap(listOf(primary,target,primary.copy(kind="series")),listOf("b|one"),listOf("a|one","b|one"))
        assertEquals(listOf(target,primary),rows.map{it.entry})
        assertTrue(rows.first().favorite&&rows.first().recent)
        assertTrue(p.zap(listOf(primary,primary.copy(name="Ambiguous")),listOf("a|one"),emptyList()).isEmpty())
    }
    @Test fun backupNeedsExplicitFreshDistinctSourceAndNoCredentialHandoff(){
        val p=HayTvExplicitBackupPolicy
        val allowed=setOf("a","b")
        assertTrue(p.eligible(primary,s,target,t,emptySet(),allowed))
        assertFalse(p.eligible(primary,s,target,t,emptySet(),setOf("a")))
        assertFalse(p.eligible(primary,s,target,t,setOf("b|one"),allowed))
        assertFalse(p.eligible(primary,s,primary,s,emptySet(),allowed))
        assertFalse(p.eligible(primary,s,target.copy(kind="radio"),t,emptySet(),allowed))
        assertNull(p.key(t,target.copy(streamUrl="https://user:pass@example.invalid/live")))
        val ref=requireNotNull(p.target(t,target))
        val pk=requireNotNull(p.key(s,primary))
        assertTrue(p.valid(listOf(ref),pk))
        assertFalse(p.valid(listOf(ref,ref),pk))
        assertEquals(target,p.resolve(ref,listOf(primary,target),mapOf("a" to s,"b" to t)))
        assertNull(p.resolve(ref,listOf(target.copy(streamUrl="https://changed.invalid/live")),mapOf("b" to t)))
        val session=HayTvExplicitBackupPolicy.Session(pk,listOf(ref),setOf(pk),pk)
        assertTrue(session.advance(ref).remaining().isEmpty())
    }
    @Test fun durableHistoryRejectsSecretsStaleAndCoalescesSlider(){
        val p=HayTvSettingsHistoryPolicy
        val first=HayTvSettingsHistoryPolicy.Entry("1",1000L,"seek_seconds",null,20)
        val second=HayTvSettingsHistoryPolicy.Entry("2",1400L,"seek_seconds",20,30)
        assertTrue(p.add(emptyList(),first.copy(key="password")).isEmpty())
        assertTrue(p.add(emptyList(),first.copy(after="secret")).isEmpty())
        val combined=p.add(p.add(emptyList(),first),second)
        assertEquals(1,combined.size)
        assertNull(combined.single().before)
        assertEquals(30,combined.single().after)
        assertTrue(p.canRestore(combined,combined.single(),HayTvSettingsHistoryPolicy.Observation(30)))
        assertFalse(p.canRestore(combined,combined.single(),HayTvSettingsHistoryPolicy.Observation(25)))
        assertFalse(p.canRestore(combined,first,HayTvSettingsHistoryPolicy.Observation(20)))
        val undo=HayTvSettingsHistoryPolicy.Entry("3",1500L,"seek_seconds",30,null)
        assertEquals(2,p.add(combined,undo,coalesce=false).size)
        assertTrue(p.add(combined,undo).isEmpty())
    }
}
