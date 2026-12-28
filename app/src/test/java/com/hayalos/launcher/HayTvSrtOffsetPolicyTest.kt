package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvSrtOffsetPolicyTest {
    private val original = "1\n00:00:01,000 --> 00:00:02,000\nBirinci satır\nİkinci satır\n\n2\n00:00:03,500 --> 00:00:04,500\nSon\n"

    @Test fun positiveOffsetDelaysBothTimestampsAndPreservesText() {
        val shifted = HayTvSrtOffsetPolicy.shift(original, 1500)!!
        assertTrue(shifted.contains("00:00:02,500 --> 00:00:03,500"))
        assertTrue(shifted.contains("00:00:05,000 --> 00:00:06,000"))
        assertTrue(shifted.contains("Birinci satır\nİkinci satır"))
        assertTrue(shifted.endsWith("\nSon\n"))
    }

    @Test fun negativeOffsetDropsElapsedCuesAndClampsCrossingZero() {
        val shifted = HayTvSrtOffsetPolicy.shift("1\n00:00:00,100 --> 00:00:00,500\nOld\n\n2\n00:00:00,500 --> 00:00:02,000\nVisible\n", -1000)
        assertEquals("1\n00:00:00,000 --> 00:00:01,000\nVisible\n", shifted)
    }

    @Test fun crlfAndUtf8BomAreAcceptedWithoutChangingCueText() {
        val shifted = HayTvSrtOffsetPolicy.shift("\uFEFF" + original.replace("\n", "\r\n"), 250)
        assertEquals(HayTvSrtOffsetPolicy.shift(original, 250), shifted)
    }

    @Test fun malformedAndOversizedSubtitlesAreRejectedWithoutPartialOutput() {
        assertNull(HayTvSrtOffsetPolicy.shift(original.replace("00:00:04,500", "00:00:60,000"), 250))
        assertNull(HayTvSrtOffsetPolicy.shift(original.replace("00:00:02,000", "00:00:00,000"), 250))
        assertNull(HayTvSrtOffsetPolicy.shift(original.replace("İkinci satır", "\u0000"), 250))
        assertNull(HayTvSrtOffsetPolicy.shift("x".repeat(HayTvSrtOffsetPolicy.MAX_BYTES + 1), 250))
        assertNull(HayTvSrtOffsetPolicy.shift("WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nTest", 250))
    }

    @Test fun offsetRangeAndStepAreEnforcedAndNoEmptyTrackIsGenerated() {
        assertNull(HayTvSrtOffsetPolicy.shift(original, 5250))
        assertNull(HayTvSrtOffsetPolicy.shift(original, 125))
        assertNull(HayTvSrtOffsetPolicy.shift(original, -5000))
        assertNull(HayTvSrtOffsetPolicy.shift("1\n99:59:59,000 --> 99:59:59,999\nTest\n", 250))
    }
}
