package com.hayalos.launcher

import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class StorageCompletedTransferRemovalTest {
    @Test fun exactReceiptRequiredForDeletion() {
        val root=Files.createTempDirectory("storage-review").toFile()
        try{
            val store=HayCastFileTransferStore(root)
            val content=byteArrayOf(1,2,3)
            val transfer=store.begin("clip.bin","application/octet-stream",3L)
            store.append(transfer.id,0,content)
            val file=store.complete(transfer.id)
            val receipt=requireNotNull(store.details(file.name))
            assertFalse(store.deleteCompletedFileIfUnchanged(receipt.copy(bytes=4)))
            assertTrue(file.isFile)
            assertTrue(store.deleteCompletedFileIfUnchanged(receipt))
            assertFalse(file.exists())
        }finally{root.deleteRecursively()}
    }
}
