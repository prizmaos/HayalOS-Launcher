package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvSourceProbeHistoryTest {
    private val now = 1_800_000_000_000L

    @Test fun historyIsBoundedNewestFirstAndExpires() {
        val rows = (1..20).map { SourceProbeCheck(now - it * 1000, SourceProbeResult.Reachable(it.toLong())) }
        val stale = SourceProbeCheck(now - 31L * 86_400_000, SourceProbeResult.Unreachable)
        val future = SourceProbeCheck(now + 1000, SourceProbeResult.Unreachable)
        val history = HayTvSourceProbeHistory.normalize(rows + stale + future + rows.first(), now)
        assertEquals(12, history.size)
        assertEquals(rows.first(), history.first())
        assertEquals(rows[11], history.last())
    }

    @Test fun codecRoundTripsOnlyTimestampStatusAndLatency() {
        val rows = listOf(SourceProbeCheck(now, SourceProbeResult.Reachable(42)),
            SourceProbeCheck(now - 1000, SourceProbeResult.Unreachable),
            SourceProbeCheck(now - 2000, SourceProbeResult.NotApplicable))
        val encoded = HayTvSourceProbeHistory.encode(rows)
        assertEquals(rows, HayTvSourceProbeHistory.decode(encoded, now))
        assertEquals(rows, HayTvSourceProbeHistory.decode(encoded + "\ninvalid\n0:R:-1\n" + now + ":R:-20", now))
    }

    @Test fun sourceKeyDoesNotExposeCredentialsOrReuseChangedAddress() {
        val key = HayTvSourceProbeHistory.key("src", "m3u", "https://user:secret@example.com/list?token=private")
        assertTrue(key.matches(Regex("[0-9a-f]{64}")))
        assertNotEquals(key, HayTvSourceProbeHistory.key("src", "m3u", "https://other.example.com/list"))
        assertNotEquals(key, HayTvSourceProbeHistory.key("src2", "m3u", "https://user:secret@example.com/list?token=private"))
    }

    @Test fun countsOnlyActualTcpAttempts() {
        val rows = listOf(SourceProbeCheck(now, SourceProbeResult.Reachable(42)),
            SourceProbeCheck(now - 1000, SourceProbeResult.Unreachable),
            SourceProbeCheck(now - 2000, SourceProbeResult.NotApplicable))
        assertEquals(1, HayTvSourceProbeHistory.reachableCount(rows))
        assertEquals(2, HayTvSourceProbeHistory.tcpAttemptCount(rows))
    }
}
