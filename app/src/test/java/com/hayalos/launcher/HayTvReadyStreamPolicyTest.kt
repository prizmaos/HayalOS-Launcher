package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvReadyStreamPolicyTest {
    @Test fun catalogueRejectsMalformedPrivateAndSessionLinks() {
        val good = "https://radio.example.com/live.m3u8"
        assertEquals(listOf(good), HayTvReadyStreamPolicy.clean(listOf(
            good, good, "file:///etc/passwd", "http://127.0.0.1/live",
            "https://server.internal/live", "https://user:pass@radio.example.com/live",
            "https://radio.example.com/live?token=abc", "https://radio.example.com/live?sid=abc",
            "https://radio.example.com/live?listenerid=abc", "https://radio.example.com/live bad",
            "https://radio.example.com/live?%74oken=x", "https://radio.example.com/live?%20token%20=x",
            "https://radio.example.com:0/live", "https://radio.example.com:65536/live")))
        assertTrue(HayTvReadyStreamPolicy.isUsableUrl("https://radio.example.com/live?label=a%26token%3Db"))
    }
    @Test fun recentFailureDefersEvenPreviouslySuccessfulUrlWithoutRemovingIt() {
        val first = "https://one.example.com/live.m3u8"
        val second = "https://two.example.com/live.m3u8"
        val urls = listOf(first, second)
        val now = 1_000_000_000L
        val success = HayTvReadyStreamPolicy.successRecord(first, now)
        val failed = HayTvReadyStreamPolicy.failureRecord(first, now)
        assertEquals(listOf(second, first), HayTvReadyStreamPolicy.order(urls, success, now, failed))
        assertEquals(urls, HayTvReadyStreamPolicy.order(urls, success, now + HayTvReadyStreamPolicy.FAILURE_TTL_MS + 1, failed))
        assertEquals(listOf(first), HayTvReadyStreamPolicy.order(listOf(first), success, now, failed))
        assertFalse(failed.contains(first))
    }
    @Test fun highestQualityKeepsProviderCatalogOrderWithoutRemovingFallbacks() {
        val high = "https://one.example.com/master.m3u8"
        val low = "https://two.example.com/480p.m3u8"
        val urls = listOf(high, low)
        val now = 1_000_000_000L
        val success = HayTvReadyStreamPolicy.successRecord(low, now)
        assertEquals(listOf(low, high), HayTvReadyStreamPolicy.order(urls, success, now))
        assertEquals(urls, HayTvReadyStreamPolicy.order(urls, success, now, preferCatalogOrder = true))
        val failed = HayTvReadyStreamPolicy.failureRecord(high, now)
        assertEquals(listOf(low, high), HayTvReadyStreamPolicy.order(urls, success, now, failed, preferCatalogOrder = true))
        assertEquals(listOf(high), HayTvReadyStreamPolicy.order(listOf(high), success, now, failed, preferCatalogOrder = true))
    }
    @Test fun onlyRecentSuccessfulExistingLinkGetsPriority() {
        val first = "https://one.example.com/live.m3u8"
        val second = "https://two.example.com/live.m3u8"
        val urls = listOf(first, second)
        val now = 1_000_000_000L
        val success = HayTvReadyStreamPolicy.successRecord(second, now)
        assertEquals(listOf(second, first), HayTvReadyStreamPolicy.order(urls, success, now))
        assertEquals(urls, HayTvReadyStreamPolicy.order(urls, success, now + HayTvReadyStreamPolicy.SUCCESS_TTL_MS + 1))
        assertEquals(urls, HayTvReadyStreamPolicy.order(urls, success, now - 1))
        assertEquals(listOf(first), HayTvReadyStreamPolicy.order(listOf(first), success, now))
        assertFalse(success.contains(second))
    }
    @Test fun successfulFallbackPreservesOtherFailedUrlsAndLegacyMigration() {
        val high = "https://one.example.com/master.m3u8"
        val mid = "https://two.example.com/second.m3u8"
        val fallback = "https://three.example.com/live.m3u8"
        val urls = listOf(high, mid, fallback)
        val now = 1_000_000_000L
        val legacy = HayTvReadyStreamPolicy.failureRecord(high, now)
        val both = HayTvReadyStreamPolicy.failureRecord(mid, now + 1000, legacy)
        val remaining = HayTvReadyStreamPolicy.clearFailureForSuccess(both, fallback, now + 2000)
        assertEquals(listOf(fallback, high, mid), HayTvReadyStreamPolicy.order(urls,
            HayTvReadyStreamPolicy.successRecord(fallback, now + 2000), now + 2000, remaining, preferCatalogOrder = true))
        val recovered = HayTvReadyStreamPolicy.clearFailureForSuccess(remaining, high, now + 3000)
        assertEquals(listOf(high, fallback, mid), HayTvReadyStreamPolicy.order(urls, null, now + 3000, recovered, preferCatalogOrder = true))
        assertNull(HayTvReadyStreamPolicy.clearFailureForSuccess(recovered, mid, now + 4000))
        assertEquals(urls, HayTvReadyStreamPolicy.order(urls, null,
            now + HayTvReadyStreamPolicy.FAILURE_TTL_MS + 1001, remaining, preferCatalogOrder = true))
        assertFalse(both.contains(high))
        assertFalse(both.contains(mid))
    }

    @Test fun failureHistoryIsBoundedAndNeverRemovesTheLastCandidate() {
        val urls = (0..9).map { "https://station$it.example.com/live.m3u8" }
        val now = 1_000_000_000L
        var history: String? = null
        urls.forEachIndexed { index, url -> history = HayTvReadyStreamPolicy.failureRecord(url, now + index, history) }
        assertEquals(8, history!!.split(';').size)
        assertEquals(urls, HayTvReadyStreamPolicy.order(urls, null, now + 9, history, preferCatalogOrder = true))
        assertEquals(listOf(urls.last()), HayTvReadyStreamPolicy.order(listOf(urls.last()), null, now + 9, history))
        assertEquals(urls, HayTvReadyStreamPolicy.order(urls, null, now - 1, history, preferCatalogOrder = true))
        assertEquals(urls, HayTvReadyStreamPolicy.order(urls, null, now + 9, "corrupt", preferCatalogOrder = true))
    }

    @Test fun tvProgressAloneIsNotAValidVideoSuccessObservation() {
        assertFalse(HayTvReadyStreamPolicy.renderedSuccess(false, -1, 1920, 1080))
        assertFalse(HayTvReadyStreamPolicy.renderedSuccess(false, 1000, 0, 0))
        assertTrue(HayTvReadyStreamPolicy.renderedSuccess(false, 0, 1280, 720))
        assertTrue(HayTvReadyStreamPolicy.renderedSuccess(true, -1, 0, 0))
    }

}
