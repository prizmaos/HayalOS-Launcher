package com.hayalos.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.Properties
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HayCastFileTransferStoreTest {

    private fun digest(vararg bytes: Byte) = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private fun zipFixture(vararg names: String): ByteArray = ByteArrayOutputStream().use { bytes ->
        ZipOutputStream(bytes).use { zip ->
            names.forEach { name ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(byteArrayOf(1, 2, 3))
                zip.closeEntry()
            }
        }
        bytes.toByteArray()
    }

    @Test
    fun rejectsStrongTypeMismatchWithoutPublishingPrivateFile() {
        val root = temporaryRoot()
        try {
            val store = HayCastFileTransferStore(root)
            val invalid = listOf(
                Triple("picture.png", "image/png", byteArrayOf(1, 2, 3)),
                Triple("not-a-video.mp4", "video/mp4", "%PDF-1.7".toByteArray()),
                Triple("document.pdf", "application/pdf", "not a PDF".toByteArray()),
                Triple("fake.apk", "application/vnd.android.package-archive", zipFixture("not-an-apk.txt")),
                Triple("fake.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", zipFixture("[Content_Types].xml","xl/workbook.xml"))
            )
            for ((name, mime, data) in invalid) {
                val transfer = store.begin(name, mime, data.size.toLong(), owner = "phone-a")
                store.append(transfer.id, 0, data)
                try { store.complete(transfer.id); fail("Wrong file content must not be published: $name") }
                catch (_: IllegalArgumentException) {}
                assertTrue(store.activeTransfers().isEmpty())
                assertTrue(store.completedReceipts("phone-a").isEmpty())
                assertFalse(File(root, "${transfer.id}.part").exists())
            }
            try { store.begin("image.png", "image/jpeg", 8); fail("PNG with JPEG MIME must be rejected") }
            catch (_: IllegalArgumentException) {}
            val pdf = "%PDF-1.7\n% header only, not a renderability claim\n".toByteArray()
            val ok = store.begin("document.pdf","application/pdf",pdf.size.toLong(),owner="phone-a")
            store.append(ok.id,0,pdf)
            assertArrayEquals(pdf,store.complete(ok.id).readBytes())
        } finally { root.deleteRecursively() }
    }

    @Test
    fun historyIsOwnerScopedAndAcknowledgmentRequiresContiguousReads() {
        val root=temporaryRoot()
        try {
            val store=HayCastFileTransferStore(root)
            val owner="private-phone-a"
            val data=byteArrayOf(1,2,3,4,5,6)
            val transfer=store.begin("private-family-name.mp4","video/mp4",data.size.toLong(),owner=owner,outgoing=true)
            store.append(transfer.id,0,data);store.complete(transfer.id)
            assertEquals(listOf("stored"),store.transferHistory(owner).map{it.state})
            assertTrue(store.transferHistory("phone-b").isEmpty())
            assertFalse(store.acknowledgeDownload(transfer.id,owner,6,"picker_written"))
            store.readChunk(transfer.id,owner,3,3)
            assertFalse(store.acknowledgeDownload(transfer.id,owner,6,"picker_written"))
            store.readChunk(transfer.id,owner,0,3)
            store.readChunk(transfer.id,owner,3,3)
            assertFalse(store.acknowledgeDownload(transfer.id,"phone-b",6,"picker_written"))
            assertFalse(store.acknowledgeDownload(transfer.id,owner,5,"picker_written"))
            assertFalse(store.acknowledgeDownload(transfer.id,owner,6,"unverified_saved"))
            assertTrue(store.acknowledgeDownload(transfer.id,owner,6,"picker_written"))
            assertTrue(store.acknowledgeDownload(transfer.id,owner,6,"picker_written"))
            assertEquals(1,store.transferHistory(owner).count{it.state=="picker_written"})
            assertTrue(store.deleteCompletedFileById(transfer.id))
            val restarted=HayCastFileTransferStore(root)
            assertEquals(setOf("stored","picker_written","deleted"),restarted.transferHistory(owner).map{it.state}.toSet())
            assertTrue(restarted.transferHistory("phone-b").isEmpty())
            val audit=File(root,"received/transfer-history.properties").readText()
            assertFalse(audit.contains(owner));assertFalse(audit.contains("private-family-name"))
            assertFalse(audit.contains(root.absolutePath))
        } finally { root.deleteRecursively() }
    }

    @Test
    fun auditHistoryFiltersExpiredRowsAndEnforcesBoundedRecordCount() {
        val root=temporaryRoot()
        try {
            val history=HayCastTransferHistory(root)
            val owner="private-owner"
            val now=System.currentTimeMillis()
            val old=now-15L*86400000L
            val event=HayCastTransferHistory.Event("a".repeat(32),"stored","video",10,false,old)
            assertTrue(history.record(owner,event,old))
            assertTrue(history.events(owner,now).isEmpty())
            repeat(125){i->
                val id=i.toString(16).padStart(32,'0')
                assertTrue(history.record(owner,HayCastTransferHistory.Event(id,"stored","video",10,false,now+i),now+i))
            }
            assertEquals(120,history.events(owner,now+125).size)
            assertTrue(history.events("another-owner",now+125).isEmpty())
            assertFalse(File(root,"transfer-history.properties").readText().contains(owner))
        }finally{root.deleteRecursively()}
    }

    private fun temporaryRoot(): File {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return File(context.cacheDir, "haycast-transfer-test-${UUID.randomUUID()}").apply { mkdirs() }
    }

    @Test
    fun resumesInterruptedTransferFromPersistedOffset() {
        val root = temporaryRoot()
        try {
            val firstStore = HayCastFileTransferStore(root)
            val hash = digest(1, 2, 3, 4, 5, 6)
            val transfer = firstStore.begin("film.mp4", "video/mp4", 6, sha256 = hash)
            val afterFirstChunk = firstStore.append(transfer.id, 0, byteArrayOf(1, 2, 3))
            assertEquals(3L, afterFirstChunk.receivedBytes)

            val restartedStore = HayCastFileTransferStore(root)
            assertEquals(3L, restartedStore.resumeOffset(transfer.id))
            assertEquals(transfer.id, restartedStore.findResumable("film.mp4", 6, sha256 = hash)?.id)
            assertEquals(null, restartedStore.findResumable("film.mp4", 7, sha256 = hash))
            assertEquals(null, restartedStore.findResumable("film.mp4", 6))
            assertEquals(null, restartedStore.findResumable("film.mp4", 6, sha256 = digest(6, 5, 4, 3, 2, 1)))
            val completed = restartedStore.append(transfer.id, 3, byteArrayOf(4, 5, 6))
            assertTrue(completed.isComplete)

            val file = restartedStore.complete(transfer.id)
            assertTrue(file.isFile)
            assertEquals(6L, file.length())
            assertEquals(File(root, "received/video").canonicalFile, file.parentFile.canonicalFile)
            assertEquals("${transfer.id}-film.mp4", file.name)
            assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5, 6), file.readBytes())
            assertEquals(hash, restartedStore.details(file.name)?.verifiedSha256)
            assertTrue(restartedStore.activeTransfers().isEmpty())
            assertFalse(File(root, "${transfer.id}.part").exists())
            assertFalse(File(root, "${transfer.id}.meta").exists())

            // Categorized data survives another process restart; the opaque
            // ID and verified digest still resolve to the same private file.
            val completedStore = HayCastFileTransferStore(root)
            assertEquals(file.canonicalFile, completedStore.completedFileById(transfer.id)?.canonicalFile)
            assertEquals(listOf(file.canonicalFile), completedStore.completedFiles().map { it.canonicalFile })
            assertEquals(hash, completedStore.details(file.name)?.verifiedSha256)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun receiptHistoryRemainsPrivateAndReportsOnlyPersistedIntegrityAfterRestart() {
        val root = temporaryRoot()
        try {
            val store = HayCastFileTransferStore(root)
            fun transfer(name: String, owner: String, outgoing: Boolean, verified: Boolean): String {
                val item = store.begin(name, "video/mp4", 2, sha256 = if (verified) digest(1, 2) else "", owner = owner, outgoing = outgoing)
                store.append(item.id, 0, byteArrayOf(1, 2))
                store.complete(item.id)
                return item.id
            }
            val verifiedId = transfer("verified.mp4", "phone-a", false, true)
            val outgoingId = transfer("from-tv.mp4", "phone-a", true, false)
            val otherId = transfer("foreign.mp4", "phone-b", false, true)
            val incomplete = store.begin("partial.mp4", "video/mp4", 1, owner = "phone-a")
            val reopened = HayCastFileTransferStore(root)
            val receipts = reopened.completedReceipts("phone-a").associateBy { it.id }
            assertEquals(setOf(verifiedId, outgoingId), receipts.keys)
            assertTrue(receipts.getValue(verifiedId).verifiedAtReceipt)
            assertFalse(receipts.getValue(verifiedId).outgoing)
            assertTrue(receipts.getValue(outgoingId).outgoing)
            assertFalse(receipts.getValue(outgoingId).verifiedAtReceipt)
            assertTrue(receipts.values.all { it.completedAt != null && it.completedAt > 0 && it.bytes == 2L })
            assertFalse(receipts.containsKey(incomplete.id))
            assertTrue(reopened.completedReceipts("").isEmpty())
            assertEquals(listOf(otherId), reopened.completedReceipts("phone-b").map { it.id })
            assertTrue(reopened.deleteCompletedFileById(verifiedId))
            assertEquals(listOf(outgoingId), reopened.completedReceipts("phone-a").map { it.id })
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun canResumeWhenPauseHappensAfterLastChunkBeforeCompletion() {
        val root = temporaryRoot()
        try {
            val firstStore = HayCastFileTransferStore(root)
            val hash = digest(1, 2, 3)
            val transfer = firstStore.begin("last-chunk.mp4", "video/mp4", 3, sha256 = hash)
            firstStore.append(transfer.id, 0, byteArrayOf(1, 2, 3))

            // The browser may pause after the final chunk but before /complete.
            val restartedStore = HayCastFileTransferStore(root)
            val resumable = restartedStore.findResumable("last-chunk.mp4", 3, sha256 = hash)
            assertEquals(transfer.id, resumable?.id)
            assertEquals(3L, restartedStore.resumeOffset(transfer.id))

            val completed = restartedStore.complete(transfer.id)
            assertTrue(completed.isFile)
            assertEquals(3L, completed.length())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun completedMediaCanBeListedAndDeletedBySafeDisplayName() {
        val root = temporaryRoot()
        try {
            val store = HayCastFileTransferStore(root)
            val transfer = store.begin("holiday.mp4", "video/mp4", 3)
            store.append(transfer.id, 0, byteArrayOf(7, 8, 9))
            val completed = store.complete(transfer.id)
            assertTrue(completed.isFile)
            assertEquals(1, store.completedFiles().size)
            assertTrue(store.deleteCompletedFile("holiday.mp4"))
            assertTrue(store.completedFiles().isEmpty())
            assertFalse(store.deleteCompletedFile("holiday.mp4"))
        } finally {
            root.deleteRecursively()
        }
    }


    @Test
    fun completedMediaCanBeDeletedByOpaqueTransferIdOnly() {
        val root = temporaryRoot()
        try {
            val store = HayCastFileTransferStore(root)
            val transfer = store.begin("private-name.mp4", "video/mp4", 2)
            store.append(transfer.id, 0, byteArrayOf(4, 5))
            val completed = store.complete(transfer.id)

            assertTrue(completed.isFile)
            assertTrue(store.deleteCompletedFileById(transfer.id))
            assertFalse(completed.exists())
            assertFalse(store.deleteCompletedFileById(transfer.id))
            assertFalse(store.deleteCompletedFileById("../" + transfer.id))
            assertFalse(store.deleteCompletedFileById("not-an-id"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun reservesStorageForIncompleteTransfersAndEnforcesActiveLimit() {
        val storageRoot = temporaryRoot()
        try {
            val store = HayCastFileTransferStore(storageRoot, maxFileBytes = 10, maxStoredBytes = 5)
            store.begin("first.mp4", "video/mp4", 3)
            try {
                // The first file has not uploaded any bytes yet, but its full
                // remaining size must already be reserved.
                store.begin("second.mp4", "video/mp4", 3)
                fail("Pending transfers must reserve their remaining storage")
            } catch (_: IllegalArgumentException) {
                // Expected.
            }
        } finally {
            storageRoot.deleteRecursively()
        }

        val activeRoot = temporaryRoot()
        try {
            val store = HayCastFileTransferStore(activeRoot, maxFileBytes = 10, maxStoredBytes = 100)
            repeat(HayCastFileTransferStore.MAX_ACTIVE_TRANSFERS) { index ->
                store.begin("clip-$index.mp4", "video/mp4", 1)
            }
            try {
                store.begin("one-too-many.mp4", "video/mp4", 1)
                fail("The active transfer limit must be enforced")
            } catch (_: IllegalArgumentException) {
                // Expected.
            }
        } finally {
            activeRoot.deleteRecursively()
        }
    }


    @Test
    fun restoreRejectsTransfersThatExceedCurrentStorageLimit() {
        val root = temporaryRoot()
        try {
            val original = HayCastFileTransferStore(root, maxFileBytes = 10, maxStoredBytes = 10)
            original.begin("first.mp4", "video/mp4", 3)
            original.begin("second.mp4", "video/mp4", 3)

            // Simulate a stricter storage limit after an app restart.
            val restored = HayCastFileTransferStore(root, maxFileBytes = 10, maxStoredBytes = 5)
            assertEquals(1, restored.activeTransfers().size)
            assertTrue(restored.activeTransfers().single().fileName in setOf("first.mp4", "second.mp4"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun orphanedPartialFilesDoNotCauseValidTransfersToFailRestoreQuota() {
        val root = temporaryRoot()
        try {
            val original = HayCastFileTransferStore(root, maxFileBytes = 10, maxStoredBytes = 10)
            val valid = original.begin("valid.mp4", "video/mp4", 3)
            val orphanId = "abcdef0123456789abcdef0123456789"
            val orphan = File(root, "$orphanId.part")
            orphan.writeBytes(ByteArray(8) { 1 })

            // The orphan has no metadata and must not consume the restored
            // transfer's reserved quota before orphan cleanup runs.
            val restored = HayCastFileTransferStore(root, maxFileBytes = 10, maxStoredBytes = 5)

            assertEquals(1, restored.activeTransfers().size)
            assertEquals(valid.id, restored.activeTransfers().single().id)
            assertFalse(orphan.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun removesInterruptedTransferWithMalformedMetadata() {
        val root = temporaryRoot()
        try {
            val id = "0123456789abcdef0123456789abcdef"
            val part = File(root, "$id.part")
            part.writeBytes(byteArrayOf(1, 2, 3))
            val metadata = File(root, "$id.meta")
            Properties().apply {
                setProperty("id", id)
                setProperty("fileName", "broken.mp4")
                setProperty("mimeType", "video/mp4")
                setProperty("totalBytes", "not-a-number")
                setProperty("receivedBytes", "3")
                // Missing createdAt also makes the metadata invalid.
            }.let { properties -> metadata.outputStream().use { output -> properties.store(output, "malformed test metadata") } }

            val restored = HayCastFileTransferStore(root)

            assertTrue(restored.activeTransfers().isEmpty())
            assertFalse(part.exists())
            assertFalse(metadata.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun removesOrphanedPartialFilesWithoutMetadata() {
        val root = temporaryRoot()
        try {
            val id = "abcdef0123456789abcdef0123456789"
            val orphan = File(root, "$id.part")
            orphan.writeBytes(byteArrayOf(1, 2, 3))

            val restored = HayCastFileTransferStore(root)

            assertTrue(restored.activeTransfers().isEmpty())
            assertFalse(orphan.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsPathTraversalAndUnsupportedFileTypes() {
        val root = temporaryRoot()
        try {
            val store = HayCastFileTransferStore(root)
            // Reject paths instead of silently converting them to leaf names.
            val rejected = listOf(
                "../../özel video.mp4" to "video/mp4",
                "..\\payload.apk" to "application/vnd.android.package-archive",
                "/absolute.mp4" to "video/mp4",
                "payload.exe" to "application/octet-stream",
                "payload.apk" to "image/png"
            )
            rejected.forEach { (name, mime) ->
                try {
                    store.begin(name, mime, 1, owner = "phone-a")
                    fail("Unsafe path or unsupported file type must be rejected: $name")
                } catch (_: IllegalArgumentException) {
                    // Expected. Nothing must be staged for rejected input.
                }
            }
            assertTrue(store.activeTransfers().isEmpty())
            assertTrue(store.completedFiles().isEmpty())
            assertTrue(root.listFiles().orEmpty().none { it.isFile })

            val transfer = store.begin("özel video.mp4", "video/mp4", 1)
            assertEquals("özel video.mp4", transfer.fileName)
            assertTrue(store.cancel(transfer.id))

            // The new HayCast supports APK transfer as private, device-owned
            // data; staging does not execute or install it.
            val apkBytes = zipFixture("AndroidManifest.xml")
            val apk = store.begin("approved-file.apk", "application/vnd.android.package-archive", apkBytes.size.toLong(), owner = "phone-a")
            store.append(apk.id, 0, apkBytes)
            val staged = store.complete(apk.id)
            assertEquals(File(root, "received/packages").canonicalFile, staged.parentFile.canonicalFile)
            assertEquals("approved-file.apk", apk.fileName)
            assertEquals("${apk.id}-approved-file.apk", staged.name)
            assertArrayEquals(apkBytes, staged.readBytes())
            assertTrue(store.ownedBy(apk.id, "phone-a"))
            assertFalse(store.ownedBy(apk.id, "phone-b"))

            // A categorized APK remains private data, with durable ownership
            // metadata and explicit owner-checked reading after restart.
            val restarted = HayCastFileTransferStore(root)
            assertEquals(staged.canonicalFile, restarted.completedFileById(apk.id)?.canonicalFile)
            assertTrue(restarted.ownedBy(apk.id, "phone-a"))
            assertFalse(restarted.ownedBy(apk.id, "phone-b"))
            assertArrayEquals(apkBytes.copyOfRange(0, 1), restarted.readChunk(apk.id, "phone-a", 0, 1))
            try {
                restarted.readChunk(apk.id, "phone-b", 0, 1)
                fail("A different device must not read a staged APK")
            } catch (_: IllegalArgumentException) {
                // Expected.
            }
            assertTrue(restarted.deleteCompletedFileById(apk.id))
            assertFalse(staged.exists())
            assertFalse(File(root, "received/${apk.id}.owner").exists())
            assertTrue(restarted.completedFiles().isEmpty())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsWrongOffsetsAndIncompleteCompletion() {
        val root = temporaryRoot()
        try {
            val store = HayCastFileTransferStore(root)
            val transfer = store.begin("clip.webm", "video/webm", 4)
            try {
                store.append(transfer.id, 1, byteArrayOf(1, 2))
                fail("Out-of-order chunks must be rejected")
            } catch (_: IllegalArgumentException) {
                // Expected.
            }
            store.append(transfer.id, 0, byteArrayOf(1, 2))
            try {
                store.complete(transfer.id)
                fail("Incomplete files must not be published")
            } catch (_: IllegalArgumentException) {
                // Expected.
            }
            assertEquals(2L, store.resumeOffset(transfer.id))
            assertTrue(store.cancel(transfer.id))
            assertFalse(store.cancel(transfer.id))
        } finally {
            root.deleteRecursively()
        }
    }
    @Test
    fun rollsBackChunkWhenMetadataPersistenceFailsAndAllowsRetry() {
        val root = temporaryRoot()
        try {
            val store = HayCastFileTransferStore(root)
            val transfer = store.begin("rollback.mp4", "video/mp4", 4)
            val metadata = File(root, "${transfer.id}.meta")

            // Make metadata persistence fail after the chunk has been written.
            assertTrue(metadata.delete())
            assertTrue(metadata.mkdir())
            try {
                store.append(transfer.id, 0, byteArrayOf(1, 2))
                fail("A metadata write failure must fail the append")
            } catch (_: Exception) {
                // Expected.
            }

            val part = File(root, "${transfer.id}.part")
            assertEquals(0L, part.length())
            assertEquals(0L, store.resumeOffset(transfer.id))
            assertEquals(0L, store.activeTransfers().single().receivedBytes)

            assertTrue(metadata.delete())
            val retried = store.append(transfer.id, 0, byteArrayOf(1, 2, 3, 4))
            assertTrue(retried.isComplete)
            assertEquals(4L, store.complete(transfer.id).length())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun normalizesMimeParametersForResumableTransferMatching() {
        val root = temporaryRoot()
        try {
            val store = HayCastFileTransferStore(root)
            val hash = digest(1, 2, 3, 4)
            val original = store.begin("clip.mp4", " Video/MP4 ; codecs=avc1 ", 4, sha256 = hash)
            assertEquals("video/mp4", original.mimeType)
            assertEquals(original.id, store.findResumable("clip.mp4", 4, "video/mp4", sha256 = hash)?.id)
            assertEquals(original.id, store.findResumable("clip.mp4", 4, "VIDEO/MP4; codecs=avc1", sha256 = hash)?.id)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun doesNotResumeTransferWhenMimeTypeChanges() {
        val root = temporaryRoot()
        try {
            val store = HayCastFileTransferStore(root)
            val hash = digest(1, 2, 3, 4, 5, 6)
            val original = store.begin("shared-name.mp4", "video/mp4", 6, sha256 = hash)
            store.append(original.id, 0, byteArrayOf(1, 2, 3))

            assertEquals(null, store.findResumable("shared-name.mp4", 6, "audio/mp4", sha256 = hash))
            assertEquals(original.id, store.findResumable("shared-name.mp4", 6, "video/mp4", sha256 = hash)?.id)
            assertEquals(original.id, store.findResumable("shared-name.mp4", 6, sha256 = hash)?.id)
        } finally {
            root.deleteRecursively()
        }
    }

}
