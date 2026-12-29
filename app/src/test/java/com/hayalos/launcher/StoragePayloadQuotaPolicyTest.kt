package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class StoragePayloadQuotaPolicyTest {
    @Test fun payloadScopeExcludesCoversAndExample(){
        assertTrue(StorageCategoryQuotaPolicy.bookPayload("b80af12c-1776-429e-9ad1-74b383df2a72.epub"))
        assertFalse(StorageCategoryQuotaPolicy.bookPayload("b80af12c-1776-429e-9ad1-74b383df2a72.jpg"))
        assertFalse(StorageCategoryQuotaPolicy.bookPayload("sample.txt"))
    }
    @Test fun reserveFailsForUnknownAndConcurrentOvercommit(){
        assertFalse(StorageCategoryQuotaPolicy.permits(100L,null,0L,70L))
        assertFalse(StorageCategoryQuotaPolicy.permits(100L,20L,70L,20L))
        assertTrue(StorageCategoryQuotaPolicy.permits(100L,20L,70L,10L))
    }
}
