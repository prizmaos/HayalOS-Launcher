package com.hayalos.launcher

import java.io.File
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class HayCastCategoryStorageTest {
    private fun withStore(block:(File,HayCastFileTransferStore)->Unit){
        val root=Files.createTempDirectory("haycast-category").toFile()
        try{block(root,HayCastFileTransferStore(root))}finally{root.deleteRecursively()}
    }
    private fun send(store:HayCastFileTransferStore,name:String,mime:String,owner:String="phone-a"):Pair<HayCastFileTransferStore.Transfer,File>{
        val data=if(name.endsWith(".apk")) ByteArrayOutputStream().use { sink ->
            ZipOutputStream(sink).use { zip ->
                zip.putNextEntry(ZipEntry("AndroidManifest.xml"));zip.write(byteArrayOf(1,2,3));zip.closeEntry()
            };sink.toByteArray()
        } else byteArrayOf(1,2,3)
        val t=store.begin(name,mime,data.size.toLong(),owner=owner)
        store.append(t.id,0,data);return t to store.complete(t.id)
    }
    @Test fun categoriesPersistOwnershipAndLegacyPaths(){
        withStore{root,store->
            val (t,mp4)=send(store,"same.mp4","video/mp4")
            val (_,apk)=send(store,"app.apk","application/vnd.android.package-archive")
            assertEquals("video",mp4.parentFile?.name)
            assertEquals("packages",apk.parentFile?.name)
            val oldId="abcd1234abcd1234abcd1234abcd1234"
            val old=File(root,"received/$oldId-legacy.pdf").apply{writeBytes(byteArrayOf(5))}
            File(root,"received/$oldId.owner").writeText("owner=phone-a\nmime=application/pdf\noutgoing=false\n")
            val restored=HayCastFileTransferStore(root)
            assertEquals(3,restored.completedFiles().size)
            assertEquals(old,restored.completedFileById(oldId))
            assertTrue(restored.ownedBy(t.id,"phone-a"))
            assertFalse(restored.ownedBy(t.id,"phone-b"))
            assertArrayEquals(byteArrayOf(2,3),restored.readChunk(t.id,"phone-a",1,2))
        }
    }
    @Test fun duplicateBasenamesNeverDeleteArbitrarily(){
        withStore{_,store->
            val (a,first)=send(store,"same.mp4","video/mp4")
            val (b,second)=send(store,"same.mp4","video/mp4")
            assertNotEquals(a.id,b.id)
            assertFalse(store.deleteCompletedFile("same.mp4"))
            assertTrue(first.exists());assertTrue(second.exists())
            assertTrue(store.deleteCompletedFile(first.name))
            assertFalse(first.exists());assertTrue(second.exists())
            assertFalse(store.ownedBy(a.id,"phone-a"))
        }
    }
    @Test fun symlinkedCategoryCannotEscapePrivateReceiveFolder(){
        withStore{root,store->
            val elsewhere=Files.createTempDirectory("haycast-outside").toFile()
            try{
                val outside=File(elsewhere,"abcd1234abcd1234abcd1234abcd1234-hidden.mp4").apply{writeText("unchanged")}
                Files.createSymbolicLink(File(root,"received/video").toPath(),elsewhere.toPath())
                val t=store.begin("new.mp4","video/mp4",3,owner="a")
                store.append(t.id,0,byteArrayOf(1,2,3))
                assertThrows(IllegalStateException::class.java){store.complete(t.id)}
                assertTrue(store.completedFiles().isEmpty())
                assertEquals("unchanged",outside.readText())
                assertTrue(store.cancel(t.id))
                assertEquals(listOf(outside.name),elsewhere.list()!!.toList())
            }finally{elsewhere.deleteRecursively()}
        }
    }
    @Test fun nestedCompletedBytesAreCountedOnRestore(){
        withStore{root,_->
            val store=HayCastFileTransferStore(root,maxStoredBytes=16_384)
            val t=store.begin("large.mp4","video/mp4",8_192,owner="a")
            store.append(t.id,0,ByteArray(8192));store.complete(t.id)
            val part=store.begin("partial.pdf","application/pdf",1000,owner="a")
            store.append(part.id,0,byteArrayOf(1))
            val restored=HayCastFileTransferStore(root,maxStoredBytes=9_100)
            assertTrue(restored.activeTransfers().isEmpty())
            assertEquals(1,restored.completedFiles().size)
        }
    }
}
