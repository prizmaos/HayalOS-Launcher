package com.hayalos.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HayTvHomeIndexTest {
    @Test
    fun excludedSourcesAreFilteredBeforeCountAndPagination() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val index = HayTvHomeIndex.get(context)
        val hidden = "hidden-test-" + java.util.UUID.randomUUID()
        val visible = "visible-test-" + java.util.UUID.randomUUID()
        fun source(id: String) = IptvSource(id, "Test", "m3u", "https://example.invalid/list.m3u")
        fun item(id: String) = IptvEntry(id, id, "", group = "Test", kind = "live")
        try {
            index.replaceSource(source(hidden), sequenceOf(item("a"), item("b")))
            index.replaceSource(source(visible), sequenceOf(item("c")))
            val excluded = setOf(hidden)
            assertEquals(0L, index.count(hidden, "live", excludedSources = excluded))
            assertEquals(1L, index.count(visible, "live", excludedSources = excluded))
            assertTrue(index.page(hidden, "live", limit = 1, excludedSources = excluded).isEmpty())
            assertEquals(listOf("c"), index.page(visible, "live", limit = 1, excludedSources = excluded).map { it.id })
            assertEquals(index.count(kind = "live") - 2, index.count(kind = "live", excludedSources = excluded))
        } finally {
            index.removeSource(hidden)
            index.removeSource(visible)
        }
    }

    @Test
    fun largeCatalogKeepsEveryEntryAndSupportsLastPage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val index = HayTvHomeIndex.get(context)
        val id = "catalog-test-" + java.util.UUID.randomUUID()
        val source = IptvSource(id = id, name = "Test", type = "m3u", address = "https://example.invalid/list.m3u")
        try {
            index.replaceSource(source, (0..100_000).asSequence().map { n ->
                IptvEntry(id = "item-$n", name = "Item $n", streamUrl = "", group = "Test", kind = "live")
            })
            assertEquals(100_001L, index.count(id))
            assertEquals(100_001L, index.count(id, "live"))
            val last = index.page(sourceId = id, offset = 100_000, limit = 100)
            assertEquals(listOf("item-100000"), last.map { it.id })
            assertTrue(index.page(sourceId = id, offset = 100_001).isEmpty())
            index.replaceSource(source, sequenceOf(IptvEntry(id = "replacement", name = "New", streamUrl = "", group = "Test", kind = "movie")))
            assertEquals(1L, index.count(id))
            assertEquals(0L, index.count(id, "live"))
            assertEquals("replacement", index.page(sourceId = id).single().id)
        } finally {
            index.removeSource(id)
        }
    }

    @Test
    fun catalogDeltaCountsChangesAndPreservesLastGoodSnapshotOnFailure() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val index = HayTvHomeIndex.get(context)
        val id = "catalog-delta-" + java.util.UUID.randomUUID()
        val source = IptvSource(id, "Fixture", "m3u", "https://example.invalid/list")
        fun item(key: String, title: String = key, kind: String = "live") = IptvEntry(key, title, "", kind = kind)
        try {
            index.replaceSource(source, sequenceOf(item("keep"), item("rename"), item("remove")))
            val first = requireNotNull(index.catalogDelta(id))
            assertEquals(3L, first.added)
            assertEquals(0L, first.previousCount)
            index.replaceSource(source, sequenceOf(item("keep"), item("rename", "Updated"), item("new")))
            val delta = requireNotNull(index.catalogDelta(id))
            assertEquals(1L, delta.added)
            assertEquals(1L, delta.removed)
            assertEquals(1L, delta.changed)
            assertEquals(3L, delta.previousCount)
            assertEquals(3L, delta.currentCount)
            assertTrue(runCatching { index.replaceSource(source, sequenceOf(item("bad", kind = "unknown"))) }.isFailure)
            assertEquals(delta, index.catalogDelta(id))
            assertEquals(setOf("keep", "rename", "new"), index.page(sourceId = id).map { it.id }.toSet())
            assertTrue(runCatching {
                index.replaceSource(source, sequence {
                    yield(item("transient"))
                    error("Interrupted catalog")
                })
            }.isFailure)
            assertEquals(delta, index.catalogDelta(id))
            assertEquals(3L, index.count(id))
            // A later successful refresh must work even after a rolled-back temp snapshot.
            index.replaceSource(source, sequenceOf(item("keep"), item("rename", "Updated"), item("new")))
            val unchanged = requireNotNull(index.catalogDelta(id))
            assertEquals(0L, unchanged.added + unchanged.removed + unchanged.changed)
        } finally {
            index.removeSource(id)
        }
        assertEquals(null, index.catalogDelta(id))
    }

    @Test
    fun partialCatalogDeltaDoesNotDeleteUnrefreshedKinds() {
        val index = HayTvHomeIndex.get(InstrumentationRegistry.getInstrumentation().targetContext)
        val id = "catalog-partial-" + java.util.UUID.randomUUID()
        val source = IptvSource(id, "Fixture", "m3u", "https://example.invalid/list")
        try {
            index.replaceSource(source, sequenceOf(IptvEntry("movie-a", "Film", "", kind = "movie"),
                IptvEntry("series-a", "Series", "", kind = "series")))
            index.replaceSourceKinds(source, sequenceOf(IptvEntry("movie-b", "New film", "", kind = "movie")))
            val delta = requireNotNull(index.catalogDelta(id))
            assertTrue(delta.partial)
            assertEquals(1L, delta.added)
            assertEquals(1L, delta.removed)
            assertEquals(0L, delta.changed)
            assertEquals(2L, delta.currentCount)
            assertEquals("series-a", index.page(sourceId = id, kind = "series").single().id)
        } finally { index.removeSource(id) }
    }
    @Test
    fun detailMatchesRankEvidenceBeforeAmbiguousAndExcludeLockedOrUnapprovedSources() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val index=HayTvHomeIndex.get(context)
        val suffix=java.util.UUID.randomUUID().toString()
        val original="match-original-"+suffix
        val second="match-second-"+suffix
        val hidden="match-hidden-"+suffix
        val title="Fixture "+suffix
        fun source(id:String)=IptvSource(id,"Fixture","m3u","https://example.invalid/list")
        fun row(id:String,name:String,year:String="",imdb:String="")=
            IptvEntry(id,name,"",kind="movie",releaseYear=year,imdbId=imdb)
        try {
            index.replaceSource(source(original),sequenceOf(row("weak",title),row("confirmed","Alternate title","2020","tt987654321"),row("locked",title,"2020")))
            index.replaceSource(source(second),sequenceOf(row("year",title,"2020"),row("wrong",title,"2020","tt1111111")))
            index.replaceSource(source(hidden),sequenceOf(row("hide",title,"2020","tt987654321")))
            val found=index.matchDetails("movie",listOf(title),"2020","tt987654321",setOf(original,second),setOf("$original|locked"))
            assertEquals(listOf("confirmed","year","weak"),found.map{it.id})
        } finally { listOf(original,second,hidden).forEach(index::removeSource) }
    }
}
