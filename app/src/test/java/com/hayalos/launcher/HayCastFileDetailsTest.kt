package com.hayalos.launcher

import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test

class HayCastFileDetailsTest {
    private fun digest(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it.toInt() and 255)}
    @Test fun actualCompletedHashAndMetadataPersist(){
        val root=Files.createTempDirectory("haycast-info").toFile()
        try{
            val store=HayCastFileTransferStore(root);val bytes=byteArrayOf(1,2,3)
            val t=store.begin("ileti.pdf","application/pdf",3,digest(bytes),owner="phone")
            store.append(t.id,0,bytes);val file=store.complete(t.id)
            val restored=HayCastFileTransferStore(root)
            val info=restored.details(file.name)!!
            assertEquals("ileti.pdf",info.name);assertEquals("application/pdf",info.mime);assertEquals(3L,info.bytes)
            assertEquals(digest(bytes),info.verifiedSha256)
            assertEquals("Telefon → TV",info.direction)
            assertEquals(file,info.file)
            assertTrue(restored.deleteCompletedFileById(t.id))
            assertNull(restored.details(file.name))
        }finally{root.deleteRecursively()}
    }
    @Test fun absentIntegrityEvidenceNeverBecomesVerifiedAndLookupNeedsExactName(){
        val root=Files.createTempDirectory("haycast-info-legacy").toFile()
        try{
            val store=HayCastFileTransferStore(root)
            val t=store.begin("x.apk","application/vnd.android.package-archive",1,owner="phone",outgoing=true)
            store.append(t.id,0,byteArrayOf(5));val file=store.complete(t.id)
            assertNull(store.details(file.name)?.verifiedSha256)
            assertEquals("TV → Telefon",store.details(file.name)?.direction)
            assertNull(store.details("x.apk"))
            assertNull(store.details("../"+file.name))
        }finally{root.deleteRecursively()}
    }
}
