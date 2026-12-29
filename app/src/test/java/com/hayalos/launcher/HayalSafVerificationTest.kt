package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class HayalSafVerificationTest {
    private val p=HayalSafVerification
    @Test fun byteReadbackRejectsTruncationTrailingBytesAndSameLengthCorruption() {
        val bytes="complete recording".toByteArray()
        val out=ByteArrayOutputStream()
        val digest=p.digest(ByteArrayInputStream(bytes),bytes.size.toLong(),out)
        assertArrayEquals(bytes,out.toByteArray())
        assertTrue(p.matches(digest,p.digest(ByteArrayInputStream(bytes),bytes.size.toLong())))
        val corrupt=bytes.copyOf().also{it[0]=0}
        assertFalse(p.matches(digest,p.digest(ByteArrayInputStream(corrupt),bytes.size.toLong())))
        assertTrue(runCatching{p.digest(ByteArrayInputStream(bytes.copyOf(bytes.size-1)),bytes.size.toLong())}.isFailure)
        assertTrue(runCatching{p.digest(ByteArrayInputStream(bytes+byteArrayOf(1)),bytes.size.toLong())}.isFailure)
    }
    @Test fun creationMustBeNewExactChildNotAnExistingIdOrRenamed() {
        val existing=HayalSafVerification.Child("old","existing","text/plain")
        val chosen=HayalSafVerification.Child("new","record.ts","video/mp2t")
        assertEquals(chosen,p.created(listOf(existing),listOf(existing,chosen),"new","record.ts"))
        assertNull(p.created(listOf(existing),listOf(existing,chosen),"old","record.ts"))
        assertNull(p.created(listOf(existing),listOf(existing,chosen.copy(name="record (1).ts")),"new","record.ts"))
        assertNull(p.created(listOf(existing,chosen),listOf(existing,chosen),"new","record.ts"))
        assertNull(p.created(listOf(existing),listOf(existing,chosen,chosen.copy(id="another")),"new","record.ts"))
    }
    @Test fun lookupRejectsDuplicateOrTypeCollision() {
        val old=HayalSafVerification.Child("one","folder","text/plain")
        assertTrue(runCatching{p.named(listOf(old),"folder",p.DIRECTORY)}.isFailure)
        assertTrue(runCatching{p.named(listOf(old,old.copy(id="two")),"folder")}.isFailure)
        assertNull(p.named(listOf(old),"other"))
    }
}
