package com.hayalos.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IptvParsingInstrumentationTest {

    @Test
    fun parsesM3uMetadataAndResolvesRelativeStreamUrls() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 tvg-id="channel.one" tvg-logo="https://img.example/logo.png" group-title="Haber",Kanal Bir
            streams/channel-one.m3u8
        """.trimIndent()

        val entries = IptvRepository.parsePlaylistForTest(
            playlist,
            "https://iptv.example/lists/turkey/main.m3u"
        )

        assertEquals(1, entries.size)
        assertEquals("Kanal Bir", entries.single().name)
        assertEquals("channel.one", entries.single().epgId)
        assertEquals("https://iptv.example/lists/turkey/streams/channel-one.m3u8", entries.single().streamUrl)
        assertEquals("https://img.example/logo.png", entries.single().logo)
    }

    @Test
    fun explicitEpisodeMetadataIsRetainedWithoutInventingNumbers() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 group-title="Diziler" tvg-type="series",Örnek Dizi S02E04
            https://example.test/episode4.mp4
            #EXTINF:-1 group-title="Diziler" tvg-type="series",Örnek Dizi S02E05
            https://example.test/episode5.mp4
        """.trimIndent()
        val parsed = IptvRepository.parsePlaylistForTest(playlist)
        val episodes = parsed.filter { it.kind == "episode" }
        assertEquals(2, episodes.size)
        assertEquals(listOf(2,2), episodes.map { it.seasonNumber })
        assertEquals(listOf(4,5), episodes.map { it.episodeNumber })
        assertEquals(1, episodes.map { it.seriesId }.distinct().size)
    }

    @Test
    fun identifiesVodHlsManifestAsSingleMovieItem() {
        val manifest = """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-TARGETDURATION:8
            #EXT-X-PLAYLIST-TYPE:VOD
            #EXTINF:8,
            segment-001.ts
            #EXT-X-ENDLIST
        """.trimIndent()

        val entries = IptvRepository.parsePlaylistForTest(
            manifest,
            "https://media.example/movie/index.m3u8"
        )

        assertEquals(1, entries.size)
        assertEquals("movie", entries.single().kind)
        assertEquals("https://media.example/movie/index.m3u8", entries.single().streamUrl)
    }

    @Test
    fun rejectsAnHlsManifestWithoutDirectHttpAddress() {
        val manifest = """
            #EXTM3U
            #EXT-X-TARGETDURATION:8
            #EXTINF:8,
            segment.ts
        """.trimIndent()

        val failure = runCatching {
            IptvRepository.parsePlaylistForTest(manifest)
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
    }

    @Test
    fun parsesXmltvProgramsWithSourceIdentityAndValidTimes() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv>
              <channel id="channel.one"><display-name>Kanal Bir</display-name></channel>
              <programme start="20261218090000 +0000" stop="20261218100000 +0000" channel="channel.one">
                <title>Sabah Haberleri</title>
              </programme>
              <programme start="20261218100000 +0000" stop="20261218093000 +0000" channel="channel.one">
                <title>Geçersiz Süre</title>
              </programme>
            </tv>
        """.trimIndent()

        val programs = IptvRepository.parseXmlTvPrograms(xml, "source-test")

        assertEquals(1, programs.size)
        assertEquals("Sabah Haberleri", programs.single().title)
        assertEquals("channel.one", programs.single().channelId)
        assertEquals("source-test", programs.single().sourceId)
        assertTrue(programs.single().endMillis > programs.single().startMillis)
    }

    @Test
    fun ignoresXmltvProgramWithoutTitleOrChannel() {
        val xml = """
            <tv>
              <programme start="20261218090000 +0000" stop="20261218100000 +0000" channel="">
                <title>Kanalsız</title>
              </programme>
              <programme start="20261218090000 +0000" stop="20261218100000 +0000" channel="channel.two">
              </programme>
            </tv>
        """.trimIndent()

        val programs = IptvRepository.parseXmlTvPrograms(xml, "source-test")

        assertFalse(programs.any { it.title == "Kanalsız" })
        assertTrue(programs.isEmpty())
    }

    @Test
    fun nexusEpgMatchesChannelIdsAndKeepsSourceId() {
        val channel = IptvEntry(
            id = "trt-1",
            name = "TRT 1",
            streamUrl = "https://stream.example/trt1.m3u8",
            epgId = "trt1"
        )
        val xml = """
            <tv>
              <channel id="trt1"><display-name>TRT 1</display-name></channel>
              <programme start="20261218090000 +0000" stop="20261218100000 +0000" channel="trt1">
                <title>Haber</title>
              </programme>
            </tv>
        """.trimIndent()

        val programs = IptvNexusCatalog.parseGuideForTest(xml, listOf(channel), "nexus-source")

        assertEquals(1, programs.size)
        assertEquals("trt1", programs.single().channelId)
        assertEquals("nexus-source", programs.single().sourceId)
    }

    @Test
    fun nexusEpgCanMatchByNormalizedChannelNameWhenIdsDiffer() {
        val channel = IptvEntry(
            id = "now-tv",
            name = "NOW HD",
            streamUrl = "https://stream.example/now.m3u8",
            epgId = "now"
        )
        val xml = """
            <tv>
              <channel id="provider-channel-42"><display-name>NOW TV HD</display-name></channel>
              <programme start="20261218100000 +0000" stop="20261218110000 +0000" channel="provider-channel-42">
                <title>Gündem</title>
              </programme>
            </tv>
        """.trimIndent()

        val programs = IptvNexusCatalog.parseGuideForTest(xml, listOf(channel), "user-source", matchByName = true)

        assertEquals(1, programs.size)
        assertEquals("now", programs.single().channelId)
        assertEquals("user-source", programs.single().sourceId)
    }

    @Test
    fun explicitGuideUsesUnambiguousDisplayNameWhenIdsDoNotMatch() {
        val entry=IptvEntry(id="actual",name="TRT 1 HD",streamUrl="https://stream.example/trt.m3u8",epgId="local-trt")
        val xml="""<tv><programme channel="provider42" start="20261228180000 +0000" stop="20261228190000 +0000"><title>Program</title></programme><channel id="provider42"><display-name>TR: TRT 1</display-name></channel></tv>"""
        val programs=IptvNexusCatalog.parseGuideForTest(xml,listOf(entry),"s")
        assertEquals("local-trt",programs.single().channelId)
        assertEquals("s",programs.single().sourceId)
        assertTrue(IptvNexusCatalog.parseGuideForTest(xml,listOf(entry,entry.copy(id="other",epgId="other-trt")),"s").isEmpty())
    }

    @Test
    fun xmltvSharedEpgIdMatchesHdAndSdVariantsWithoutDuplicates() {
        val hd=IptvEntry(id="local-hd",name="Kanal D HD",streamUrl="https://stream.example/hd.m3u8",epgId="kanald",sourceId="s")
        val sd=hd.copy(id="local-sd",name="Kanal D SD",streamUrl="https://stream.example/sd.m3u8",epgId=" KanalD ")
        val foreign=hd.copy(id="foreign",sourceId="other",epgId="foreign")
        val xml="""<tv><channel id="kanald"><display-name>Kanal D</display-name></channel><programme channel="kanald" start="20261228180000 +0000" stop="20261228190000 +0000"><title>Program</title></programme></tv>"""
        val programs=IptvNexusCatalog.parseGuideForTest(xml,listOf(hd,sd,foreign),"s")
        assertEquals(1,programs.size)
        assertTrue(hayEpgChannelMatches(programs.single(),hd))
        assertTrue(hayEpgChannelMatches(programs.single(),sd))
        assertTrue(!hayEpgChannelMatches(programs.single(),foreign))
    }

    @Test
    fun xmltvNameAliasesResolveSharedTargetButRejectDistinctTargets() {
        val hd=IptvEntry(id="hd",name="TRT 1 HD",streamUrl="https://stream.example/hd.m3u8",epgId="trt1",sourceId="s")
        val sd=hd.copy(id="sd",name="TRT 1 SD")
        val other=hd.copy(id="other",epgId="different-guide")
        val xml="""<tv><channel id="remote"><display-name>TR: TRT 1</display-name></channel><programme channel="remote" start="20261228180000 +0000" stop="20261228190000 +0000"><title>Program</title></programme></tv>"""
        assertEquals("trt1",IptvNexusCatalog.parseGuideForTest(xml,listOf(hd,sd),"s").single().channelId)
        assertTrue(IptvNexusCatalog.parseGuideForTest(xml,listOf(hd,sd,other),"s").isEmpty())
        assertEquals("trt1",IptvNexusCatalog.parseGuideForTest(xml,listOf(hd,sd,other.copy(sourceId="another")),"s").single().channelId)
    }

    @Test
    fun xmltvManualMappingSupersedesAutomaticAndRetainsOriginalTarget() {
        val channel=IptvEntry("local","Kanal D","https://stream.example/a.m3u8",epgId="local-guide",sourceId="s")
        val sd=channel.copy(id="sd",name="Kanal D SD",epgId=" LOCAL-GUIDE ")
        val foreign=channel.copy(id="foreign",sourceId="other",epgId="foreign-guide")
        val xml="""<tv><channel id="local-guide"><display-name>Kanal D</display-name></channel><programme channel="local-guide" start="20261228180000 +0000" stop="20261228190000 +0000"><title>Otomatik</title></programme><programme channel="provider.42" start="20261228180000 +0000" stop="20261228190000 +0000"><title>Elle eşleştirilen</title></programme></tv>"""
        assertEquals("Otomatik",IptvNexusCatalog.parseGuideForTest(xml,listOf(channel,sd),"s").single().title)
        val mappings=mapOf("local-guide" to "provider.42","foreign-guide" to "provider.42")
        val mapped=IptvNexusCatalog.parseGuideForTest(xml,listOf(channel,sd,foreign),"s",manualMappings=mappings)
        assertEquals(1,mapped.size)
        assertEquals("Elle eşleştirilen",mapped.single().title)
        assertEquals("local-guide",mapped.single().channelId)
        assertTrue(hayEpgChannelMatches(mapped.single(),channel))
        assertTrue(hayEpgChannelMatches(mapped.single(),sd))
        assertTrue(!hayEpgChannelMatches(mapped.single(),foreign))
        assertTrue(IptvNexusCatalog.parseGuideForTest(xml,listOf(channel),"s",manualMappings=mapOf("local-guide" to "missing")).isEmpty())
    }

    @Test
    fun xmltvDoesNotAttachUnmatchedOrWrongSourcePrograms() {
        val entry=IptvEntry(id="one",name="Kanal D",streamUrl="https://stream.example/a.m3u8",epgId="channel")
        val xml="""<tv><channel id="remote"><display-name>Show TV</display-name></channel><programme channel="remote" start="20261228180000 +0000" stop="20261228190000 +0000"><title>Program</title></programme></tv>"""
        assertTrue(IptvNexusCatalog.parseGuideForTest(xml,listOf(entry),"one-source").isEmpty())
        assertTrue(IptvNexusCatalog.parseGuideForTest(xml,listOf(entry.copy(name="Show TV",sourceId="other-source")),"one-source").isEmpty())
    }

    @Test
    fun parsesLargeFlatJsonCatalogWithoutDroppingEntries() {
        val json = buildString {
            append('[')
            repeat(100_001) { i ->
                if (i > 0) append(',')
                append("{\"name\":\"Kanal ")
                append(i)
                append("\",\"type\":\"live\",\"url\":\"https://stream.example/live/")
                append(i)
                append(".m3u8\"}")
            }
            append(']')
        }
        val entries = IptvRepository.parsePlaylistForTest(json)
        assertEquals(100_001, entries.size)
        assertEquals("Kanal 100000", entries.last().name)
        assertEquals("https://stream.example/live/100000.m3u8", entries.last().streamUrl)
    }

    @Test
    fun rejectsTruncatedJsonWithoutReturningPartialCatalog() {
        val broken = "[{\"name\":\"Kanal\",\"url\":\"https://stream.example/live/1.m3u8\"},"
        assertTrue(runCatching { IptvRepository.parsePlaylistForTest(broken) }.isFailure)
    }

    @Test
    fun seriesWithUnnumberedEpisodeHasOneParentAndOnePlayableEpisode() {
        val json = """[{"name":"Örnek Dizi","kind":"series","url":"https://stream.example/series/sample.mp4"}]"""
        val entries = IptvRepository.parsePlaylistForTest(json)
        assertEquals(2, entries.size)
        assertEquals(1, entries.count { it.kind == "series" && it.streamUrl.isBlank() })
        assertEquals(1, entries.count { it.kind == "episode" && it.streamUrl.isNotBlank() })
    }

    @Test
    fun sourceCatalogCacheRoundTripsEncryptedStreamMetadata() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val sourceId = "instrumentation-cache-${System.nanoTime()}"
        val entry = IptvEntry(
            id = "cache-channel",
            name = "Önbellek Kanalı",
            streamUrl = "https://secure.example/live/index.m3u8",
            group = "Haber",
            kind = "live",
            epgId = "cache.epg",
            sourceId = sourceId
        )

        val entries = List(5001) { i -> entry.copy(id = "cache-channel-$i") }
        IptvVault.saveCatalogCache(context, sourceId, entries)
        val restored = IptvVault.loadCatalogCache(context, sourceId)

        assertEquals(5001, restored.size)
        assertEquals(entries.last().id, restored.last().id)
        assertEquals(entry.name, restored.last().name)
        assertEquals(entry.streamUrl, restored.last().streamUrl)
        assertEquals(sourceId, restored.last().sourceId)

        context.getSharedPreferences("hayalos_iptv_secure", android.content.Context.MODE_PRIVATE)
            .edit().remove("catalog_cache_" + sourceId.hashCode()).apply()
    }
}
