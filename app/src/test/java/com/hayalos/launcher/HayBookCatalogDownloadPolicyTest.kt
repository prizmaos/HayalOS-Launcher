package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayBookCatalogDownloadPolicyTest {
    @Test fun minimumIsBoundedAndShortOrEmptyTextRejected(){
        assertTrue(HayBookCatalogDownloadPolicy.complete(listOf("a".repeat(2000),"b".repeat(1000)),3000))
        assertFalse(HayBookCatalogDownloadPolicy.complete(listOf("a".repeat(2999)),3000))
        assertFalse(HayBookCatalogDownloadPolicy.complete(emptyList(),3000))
        assertFalse(HayBookCatalogDownloadPolicy.complete(listOf("a"),0))
        assertFalse(HayBookCatalogDownloadPolicy.complete(listOf("a"),Int.MAX_VALUE))
    }
}
