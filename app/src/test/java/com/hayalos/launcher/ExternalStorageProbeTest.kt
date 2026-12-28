package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class ExternalStorageProbeTest {
    private class MemoryPort(var allow: Boolean = true, var badRead: Boolean = false, var deleteOk: Boolean = true): ExternalStorageProbe.Port<String> {
        var created = 0
        var deleted = 0
        var stored: ByteArray? = null
        override fun allowed() = allow
        override fun create(name: String): String? { created++; return name }
        override fun write(handle: String, data: ByteArray) { stored = data.copyOf() }
        override fun readExactly(handle: String, expectedSize: Int) = if(badRead) byteArrayOf(0) else stored
        override fun delete(handle: String): Boolean { deleted++; return deleteOk }
    }
    @Test fun verifiedOnlyAfterExactReadAndCleanup() {
        val p=MemoryPort()
        assertEquals(ExternalStorageProbe.Outcome.VERIFIED,ExternalStorageProbe.run(p,"test-unique",byteArrayOf(1,2)))
        assertEquals(1,p.created);assertEquals(1,p.deleted)
    }
    @Test fun unauthorizedNeverCreates() {
        val p=MemoryPort(allow=false)
        assertEquals(ExternalStorageProbe.Outcome.NOT_ALLOWED,ExternalStorageProbe.run(p,"test-unique",byteArrayOf(1,2)))
        assertEquals(0,p.created);assertEquals(0,p.deleted)
    }
    @Test fun mismatchNeverReportsSuccessAndStillCleansUp() {
        val p=MemoryPort(badRead=true)
        assertEquals(ExternalStorageProbe.Outcome.FAILED,ExternalStorageProbe.run(p,"test-unique",byteArrayOf(1,2)))
        assertEquals(1,p.deleted)
    }
    @Test fun cleanupUnconfirmedRemainsVisible() {
        val p=MemoryPort(deleteOk=false)
        assertEquals(ExternalStorageProbe.Outcome.CLEANUP_UNCONFIRMED,ExternalStorageProbe.run(p,"test-unique",byteArrayOf(1,2)))
    }
}
