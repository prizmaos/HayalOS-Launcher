package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvLocalMediaPolicyTest {
    private fun row(id: String, name: String, mime: String, virtual: Boolean = false) =
        HayTvLocalMediaPolicy.Row(id, name, mime, 123L, 456L, virtual)
    private fun dir(id: String) = row(id, id, HayTvLocalMediaPolicy.DIRECTORY)
    @Test fun ownerSelectedTreeProducesSearchableAudioAndVideoOnly() {
        val graph = mapOf("root" to listOf(dir("films"), dir("music"), row("playlist", "bad.m3u8", "video/mp4"),
            row("wrong", "fake.mp4", "text/html"), row("virtual", "cloud.mp4", "video/mp4", true)),
            "films" to listOf(row("v", "İstanbul.mp4", "video/mp4"), dir("root")),
            "music" to listOf(row("a", "Kış.mp3", "audio/mpeg"), row("unknown", "Klip.webm", "")))
        val result = HayTvLocalMediaPolicy.scan("root") { parent, visit ->
            graph[parent].orEmpty().all(visit)
        }
        assertEquals(setOf("v", "a", "unknown"), result.media.map { it.id }.toSet())
        assertEquals(listOf("v"), result.search("istanbul", HayTvLocalMediaPolicy.Kind.VIDEO).map { it.id })
        assertEquals(listOf("a"), result.search("kis", HayTvLocalMediaPolicy.Kind.AUDIO).map { it.id })
        assertEquals(3, result.search("", null).size)
        assertFalse(result.truncated)
    }
    @Test fun rowBudgetCountsRejectedAndRepeatedIds() {
        var rows = 0
        val result = HayTvLocalMediaPolicy.scan("root", HayTvLocalMediaPolicy.Limits(3, 4, 5, 5)) { _, visit ->
            (1..1000).all { rows++; visit(row("bad", "ignored.txt", "text/plain")) }
        }
        assertEquals(3, rows)
        assertEquals(3, result.examined)
        assertTrue(result.truncated)
        assertTrue(result.media.isEmpty())
    }
    @Test fun directoryBudgetDepthAndMediaBudgetAreBounded() {
        val graph = mapOf("root" to listOf(dir("one"), dir("two"), row("v1","a.mp4","video/mp4"), row("v2","b.mp4","video/mp4")),
            "one" to listOf(dir("deep")), "two" to listOf(row("secret","secret.mp4","video/mp4")),
            "deep" to listOf(row("deepv","deep.mp4","video/mp4")))
        val visited = mutableListOf<String>()
        val result = HayTvLocalMediaPolicy.scan("root", HayTvLocalMediaPolicy.Limits(20, 2, 1, 1)) { parent, visit ->
            visited += parent
            graph[parent].orEmpty().all(visit)
        }
        assertEquals(listOf("root"), visited)
        assertEquals(listOf("v1"), result.media.map{it.id})
        assertTrue(result.truncated)
    }
    @Test fun directoryAndDepthLimitsStopFurtherProviderQueries() {
        val graph = mapOf("root" to listOf(dir("one"),dir("two")),
            "one" to listOf(dir("deep"),row("v","one.mp4","video/mp4")),
            "two" to listOf(row("v2","two.mp4","video/mp4")),
            "deep" to listOf(row("v3","deep.mp4","video/mp4")))
        val visited=mutableListOf<String>()
        val indexed=HayTvLocalMediaPolicy.scan("root",HayTvLocalMediaPolicy.Limits(20,2,1,10)) { parent,visit ->
            visited+=parent
            graph[parent].orEmpty().all(visit)
        }
        assertEquals(listOf("root","one"),visited)
        assertEquals(listOf("v"),indexed.media.map { it.id })
        assertTrue(indexed.truncated)
    }
    @Test fun unsupportedExplicitMimeAndRemoteManifestAreRejected() {
        val p = HayTvLocalMediaPolicy
        assertNull(p.kind("stream.mpd","application/dash+xml"))
        assertNull(p.kind("stream.m3u","audio/mpeg"))
        assertNull(p.kind("document.mp4","application/pdf"))
        assertNull(p.kind("wrong.mp3","video/mp4"))
        assertNull(p.kind("file.exe","application/octet-stream"))
        assertEquals(HayTvLocalMediaPolicy.Kind.AUDIO, p.kind("local.FLAC","application/octet-stream"))
        assertEquals(HayTvLocalMediaPolicy.Kind.VIDEO, p.kind("local.MKV","video/x-matroska"))
    }
    @Test fun pathAndNamesAreDataOnlyAndSearchCapped() {
        val result = HayTvLocalMediaPolicy.scan("root") { _, visit ->
            listOf(row("1", "name\nwith\u0000control.mp4", "video/mp4"),
                row("2", "music.mp3", "audio/mpeg")).all(visit)
        }
        val name = result.media.first { it.id == "1" }.name
        assertFalse(name.any { it.isISOControl() })
        assertTrue(result.search("Z".repeat(1000), null).isEmpty())
    }
}
