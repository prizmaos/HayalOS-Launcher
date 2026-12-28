package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HayTvConnectionPolicyTest {

    @Test
    fun classifiesSourceProfilesAccurately() {
        assertEquals(
            HayTvConnectionPolicy.SourceProfile.LOCAL,
            HayTvConnectionPolicy.classify(false, false, "m3u", "content://media/external/video/1")
        )
        assertEquals(
            HayTvConnectionPolicy.SourceProfile.PACKAGED,
            HayTvConnectionPolicy.classify(true, false, "m3u", "https://example.org/live.m3u8")
        )
        assertEquals(
            HayTvConnectionPolicy.SourceProfile.RADIO,
            HayTvConnectionPolicy.classify(false, true, "radio-browser", "https://radio.example.org/stream")
        )
        assertEquals(
            HayTvConnectionPolicy.SourceProfile.HLS_DASH,
            HayTvConnectionPolicy.classify(false, false, "m3u", "https://example.org/master.m3u8?token=1")
        )
        assertEquals(
            HayTvConnectionPolicy.SourceProfile.PORTAL,
            HayTvConnectionPolicy.classify(false, false, "xtream", "http://portal.example.org/123")
        )
    }

    @Test
    fun preservesPackagedAndLocalDefaultsWithoutSlowSourceTimeout() {
        val packaged = HayTvConnectionPolicy.resolve(true, false, "m3u", "https://example.org/live.m3u8", sourceTimeoutSeconds = 60)
        assertEquals(5000, packaged.connectTimeoutMs)
        assertEquals(10000, packaged.readTimeoutMs)
        assertEquals(2, packaged.maxRetries)
        assertFalse(packaged.customized)

        val local = HayTvConnectionPolicy.resolve(false, false, null, "file:///storage/movie.mp4", sourceTimeoutSeconds = 60)
        assertEquals(3000, local.connectTimeoutMs)
        assertEquals(1, local.maxRetries)
    }

    @Test
    fun clampsUserOverridesAndRetryBackoffSafely() {
        val rule = HayTvConnectionPolicy.resolve(
            packaged = false,
            isRadio = false,
            sourceType = "m3u",
            streamUrl = "https://example.org/live",
            override = HayTvConnectionPolicy.Override(connectSec = 1, readSec = 999, retryDelayMs = 20_000L, maxRetries = 9)
        )
        assertTrue(rule.customized)
        assertEquals(3000, rule.connectTimeoutMs)
        assertEquals(60_000, rule.readTimeoutMs)
        assertEquals(15_000L, rule.retryDelayMs)
        assertEquals(5, rule.maxRetries)
        assertEquals(15_000L, HayTvConnectionPolicy.retryDelayForAttempt(rule, 4))
    }

    @Test
    fun scalesRetryDelayPerAttemptAndRespectsCap() {
        val radio = HayTvConnectionPolicy.resolve(false, true, "radio-browser", "https://radio.example.org/s")
        assertEquals(1200L, HayTvConnectionPolicy.retryDelayForAttempt(radio, 1))
        assertEquals(2400L, HayTvConnectionPolicy.retryDelayForAttempt(radio, 2))
        assertEquals(4800L, HayTvConnectionPolicy.retryDelayForAttempt(radio, 4))
    }
}
