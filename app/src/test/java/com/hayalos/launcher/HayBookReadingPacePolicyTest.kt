package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HayBookReadingPacePolicyTest {
    @Test fun refusesEtaWhenTooFewValidSamples() {
        assertNull(HayBookReadingPacePolicy.averageSecondsPerPage(emptyList()))
        assertNull(HayBookReadingPacePolicy.averageSecondsPerPage(listOf(60L)))
        assertNull(HayBookReadingPacePolicy.averageSecondsPerPage(listOf(2L, 9999L, 45L)))
        assertNull(HayBookReadingPacePolicy.remainingMinutes(10, 100, listOf(60L)))
    }

    @Test fun estimatesMedianPaceAndFormatsTurkishEta() {
        val samples = listOf(30L, 60L, 60L, 90L, 5000L) // outlier ignored
        assertEquals(60L, HayBookReadingPacePolicy.averageSecondsPerPage(samples))
        assertEquals(75, HayBookReadingPacePolicy.remainingMinutes(25, 100, samples))
        assertEquals("~1 sa 15 dk", HayBookReadingPacePolicy.formatEtaTurkish(75))
        assertEquals("~2 sa", HayBookReadingPacePolicy.formatEtaTurkish(120))
        assertEquals("~25 dk", HayBookReadingPacePolicy.formatEtaTurkish(25))
        assertNull(HayBookReadingPacePolicy.remainingMinutes(100, 100, samples))
    }
}
