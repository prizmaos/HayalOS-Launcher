package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvEpgOffsetPolicyTest {
    private val guide = IptvProgram("c1", "Program", 3_600_000L, 7_200_000L, "source")
    @Test fun correctsPresentationWithoutChangingProviderTimesOrCompounding() {
        val shifted = HayTvEpgOffsetPolicy.adjust(guide, 60)
        assertEquals(7_200_000L, shifted.startMillis)
        assertEquals(10_800_000L, shifted.endMillis)
        assertEquals(guide.startMillis, shifted.providerStartMillis)
        assertEquals(guide.endMillis, shifted.providerEndMillis)
        assertEquals(guide, HayTvEpgOffsetPolicy.adjust(shifted, 0))
        assertEquals(5_400_000L, HayTvEpgOffsetPolicy.adjust(shifted, 30).startMillis)
    }
    @Test fun archiveUrlUsesProviderClockButAvailabilityUsesCorrectedClock() {
        val shifted = HayTvEpgOffsetPolicy.adjust(guide, 60)
        val entry = IptvEntry("c1", "Channel", "https://example.invalid/live", catchupDays = 3,
            catchupTemplate = "https://example.invalid/archive?from={start}&to={end}&duration={duration}")
        assertNull(hayTvArchiveUrl(entry, shifted, now = 8_000_000L))
        assertEquals("https://example.invalid/archive?from=3600&to=7200&duration=3600",
            hayTvArchiveUrl(entry, shifted, now = 11_000_000L))
    }
    @Test fun boundariesAndSeparateSourceChannelKeys() {
        assertEquals(720, HayTvEpgOffsetPolicy.normalize(999))
        assertEquals(-720, HayTvEpgOffsetPolicy.normalize(-999))
        val key = HayTvEpgOffsetPolicy.key("source://credential", "channel")
        assertFalse(key.contains("credential"))
        assertNotEquals(key, HayTvEpgOffsetPolicy.key("other", "channel"))
        assertNotEquals(key, HayTvEpgOffsetPolicy.key("source://credential", "another"))
        assertEquals(key, HayTvEpgOffsetPolicy.key("source://credential", "channel"))
    }
}
