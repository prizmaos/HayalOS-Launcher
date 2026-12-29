package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvPlayerPersonalizationTest{
    private val source=IptvSource("s","Kaynak","m3u","https://example.invalid/list",username="account")
    private val first=IptvEntry("one","Bölüm 1","https://example.invalid/a",kind="episode",seriesId="series",sourceId="s",seasonNumber=1,episodeNumber=1,group="Sezon 1")
    private val second=first.copy(id="two",name="Bölüm 2",episodeNumber=2,streamUrl="https://example.invalid/b")
    @Test fun overlayDefaultsAndBounds(){
        val policy=HayTvPanelStudioPolicy
        assertEquals(340f,policy.width(340f,1280f,HayTvPanelStudioPolicy.Placement()),.001f)
        assertEquals(425f,policy.width(340f,1280f,HayTvPanelStudioPolicy.Placement(true,125)),.001f)
        assertEquals(276f,policy.width(270f,300f,HayTvPanelStudioPolicy.Placement(false,125)),.001f)
        assertNull(policy.themeKey("bad/path","epg"))
        assertNotEquals(policy.themeKey("skin-nature","epg"),policy.themeKey("skin-nature","tools"))
        assertNotEquals(HayTvInfoModeStore.key("skin-nature","live"),HayTvInfoModeStore.key("skin-nature","movie"))
    }
    @Test fun presetsAreNamedBoundedAndRespectGlobalNightLimit(){
        val p=HayTvModePresetPolicy.Preset("Film",aspect=2,speed=1.25f,seek=15,hide=10,highest=true,cap=35)
        assertTrue(p.valid("movie"));assertFalse(p.valid("live"))
        assertTrue(HayTvModePresetPolicy.State(mapOf(1 to p),1).valid("movie"))
        assertFalse(HayTvModePresetPolicy.State(mapOf(1 to p),2).valid("movie"))
        assertFalse(p.copy(name=" ").valid("movie"))
        assertEquals(true to 15,HayTvModePresetPolicy.cap(true,15,35))
        assertEquals(true to 25,HayTvModePresetPolicy.cap(false,35,25))
        assertEquals(false to 25,HayTvModePresetPolicy.cap(false,25,0))
    }
    @Test fun seriesOverridesRetainOriginalIdentityAndExcludeOtherSource(){
        val policy=HayTvEpisodePersonalizationPolicy
        val scope=requireNotNull(policy.scope(source,"series"))
        assertNotEquals(scope.key,policy.scope(source.copy(address="https://example.invalid/other"),"series")?.key)
        val foreign=first.copy(sourceId="other")
        val foreignSeries=second.copy(seriesId="unrelated")
        val stored=mapOf(policy.episodeKey(first) to HayTvEpisodePersonalizationPolicy.Coordinates(2,2),policy.episodeKey(second) to HayTvEpisodePersonalizationPolicy.Coordinates(1,1))
        val effective=policy.resolved(scope,listOf(first,second,foreign,foreignSeries),stored)
        assertEquals("Sezon 2",policy.group(first,effective[first.id]))
        val sorted=policy.ordered(listOf(first,second),effective)
        assertEquals(listOf(second,first),sorted)
        assertEquals(first.streamUrl,sorted.last().streamUrl)
        assertEquals(first.seriesId,sorted.last().seriesId)
        assertFalse(scope.owns(foreign));assertFalse(scope.owns(foreignSeries))
        assertFalse(HayTvEpisodePersonalizationPolicy.Coordinates(-1,2).valid())
        assertTrue(HayTvEpisodePersonalizationPolicy.Coordinates(0,1).valid())
    }
    @Test fun introSeekIsExplicitAndDoesNotCrossEpisodeDuration(){
        val policy=HayTvEpisodePersonalizationPolicy
        val intro=HayTvEpisodePersonalizationPolicy.Intro(0,90000)
        assertTrue(intro.valid())
        assertEquals(90000L,intro.target(500L,600000L))
        assertNull(intro.target(90000L,600000L))
        assertNull(intro.target(200L,91000L))
        assertFalse(HayTvEpisodePersonalizationPolicy.Intro(0,600001).valid())
        assertEquals(75000L,policy.parseClock("01:15"))
        assertNull(policy.parseClock("01:60"))
        assertNull(policy.parseClock("11:00"))
    }
    @Test fun sourceCardDefaultReferenceGeometryAndScope(){
        val policy=HayTvSourceCardStylePolicy
        val default=HayTvSourceCardStylePolicy.Style()
        assertEquals(1f,default.logoScale,.001f);assertEquals(1f,default.fontScale,.001f)
        assertEquals(10,default.radius(10));assertTrue(default.group)
        assertEquals(.7f,HayTvSourceCardStylePolicy.Style(logo=70).logoScale,.001f)
        assertFalse(HayTvSourceCardStylePolicy.Style(logo=200).valid())
        assertEquals(3,HayTvSourceCardStylePolicy.Style(corner="square").radius(10))
        assertNotEquals(policy.key(source,"skin-nature"),policy.key(source.copy(username="another"),"skin-nature"))
        assertNotEquals(policy.key(source,"skin-nature"),policy.key(source,"skin-space"))
    }
}
