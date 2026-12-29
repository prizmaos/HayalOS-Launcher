package com.hayalos.launcher

import java.io.File
import java.io.RandomAccessFile
import java.util.Properties
import java.util.UUID
import java.security.MessageDigest
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/**
 * Private-cache staging area for HayCast uploads.
 *
 * Uploads are written in bounded chunks to .part files. A small private metadata
 * file makes an interrupted transfer resumable after the app process restarts.
 * Completed media remains in app-private storage and is never executed or installed.
 */
internal class HayCastFileTransferStore(
    private val root: File,
    private val maxFileBytes: Long = DEFAULT_MAX_FILE_BYTES,
    private val maxChunkBytes: Int = DEFAULT_MAX_CHUNK_BYTES,
    private val maxStoredBytes: Long = MAX_STORED_BYTES
) {
    data class Transfer(
        val id: String,
        val fileName: String,
        val mimeType: String,
        val totalBytes: Long,
        val receivedBytes: Long,
        val createdAt: Long,
        val sha256: String = "",
        val owner: String = "",
        val outgoing: Boolean = false
    ) {
        val isComplete: Boolean get() = receivedBytes == totalBytes
    }

    data class FileDetails(val file:File,val name:String,val mime:String,val bytes:Long,val completedAt:Long,
        val direction:String,val verifiedSha256:String?)
    /** Owner-scoped persisted transfer receipts, without paths, token or content. */
    data class CompletedReceipt(val id: String, val name: String, val bytes: Long, val outgoing: Boolean,
        val mime: String, val category: String, val completedAt: Long?, val verifiedAtReceipt: Boolean)
    private data class Entry(
        val transfer: Transfer,
        val partFile: File,
        val metadataFile: File
    )

    private val entries = LinkedHashMap<String, Entry>()
    @Volatile private var quotaContext:Context?=null
    private val payloadReservations=linkedMapOf<String,StorageCategoryQuota.Reservation>()
    @Synchronized fun setQuotaContext(context:Context){quotaContext=context.applicationContext}
    private fun reservePayload(id:String,bytes:Long):Boolean {
        val context=quotaContext?:return true // Pure local-store tests and legacy initialization; production wiring attaches context before writes.
        if(payloadReservations.containsKey(id))return true
        val reservation=runBlocking(Dispatchers.IO){StorageCategoryQuota.tryReserveGrowth(context,"transfer_payloads",bytes)}?:return false
        payloadReservations[id]=reservation
        return true
    }
    private fun reserveInterrupted():Boolean{
        var all=true
        entries.values.forEach{entry->
            val remaining=(entry.transfer.totalBytes-entry.partFile.length()).coerceAtLeast(0)
            if(!reservePayload(entry.transfer.id,remaining))all=false
        }
        return all
    }
    private fun consumePayload(id:String,bytes:Long){payloadReservations[id]?.let{reservation->runBlocking(Dispatchers.IO){reservation.written(bytes)}}}
    private fun releasePayload(id:String){payloadReservations.remove(id)?.let{reservation->runBlocking(Dispatchers.IO){reservation.close()}}}
    private val completedDirectory = File(root, "received")
    private val history=HayCastTransferHistory(completedDirectory)
    private data class ReadProgress(val owner:String,val served:Long,val atNanos:Long)
    private val readProgress=LinkedHashMap<String,ReadProgress>()
    private val readProgressTtlNanos=15L*60*1000000000L

    init {
        require(maxFileBytes > 0L)
        require(maxChunkBytes in 1..DEFAULT_MAX_CHUNK_BYTES)
        require(maxStoredBytes > 0L)
        root.mkdirs()
        completedDirectory.mkdirs()
        restoreInterruptedTransfers()
    }

    @Synchronized
    fun importGeneratedFile(source: File): File {
        require(source.isFile && source.length() in 1..maxFileBytes) { "Kayıt dosyası aktarım sınırının dışında." }
        val mime = when (source.extension.lowercase()) {
            "mp4" -> "video/mp4"
            "wav" -> "audio/wav"
            else -> "application/octet-stream"
        }
        val transfer = begin(source.name, mime, source.length())
        try {
            source.inputStream().use { input ->
                val buffer = ByteArray(maxChunkBytes.coerceAtMost(512 * 1024))
                var offset = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (count == 0) continue
                    append(transfer.id, offset, buffer.copyOf(count))
                    offset += count
                }
            }
            return complete(transfer.id)
        } catch (error: Exception) {
            cancel(transfer.id)
            throw error
        }
    }

    @Synchronized
    fun begin(fileName: String, mimeType: String, totalBytes: Long, sha256: String = "", owner: String = "", outgoing: Boolean = false): Transfer {
        val digest = normalizeHash(sha256)
        require(owner.length <= 128 && (!outgoing || owner.isNotBlank()))
        require(totalBytes in 1..maxFileBytes) { "Dosya boyutu izin verilen sınırın dışında." }
        require(completedFiles().size + entries.size < 256) { "Dosya alanı en fazla 256 öğe tutabilir." }
        require(entries.size < MAX_ACTIVE_TRANSFERS) { "Aynı anda en fazla $MAX_ACTIVE_TRANSFERS aktarım kuyruğa alınabilir." }
        val storedBytes = directFiles(root).filterNot { it.name.endsWith(".meta") }.sumOf { it.length() } +
            completedStorageBytes()
        // Reserve the not-yet-uploaded portion of every active transfer as well as
        // the new file, so several empty/partial uploads cannot overbook private storage.
        val reservedBytes = entries.values.sumOf { entry ->
            (entry.transfer.totalBytes - entry.partFile.length()).coerceAtLeast(0L)
        }
        require(root.usableSpace >= reservedBytes + totalBytes) { "Cihazda yeterli boş alan yok." }
        require(storedBytes + reservedBytes + totalBytes <= maxStoredBytes) { "HayCast özel depolama alanı dolu. Önce eski aktarımları temizleyin." }
        val safeName = sanitizeFileName(fileName)
        require(isSupportedMedia(safeName, mimeType)) { "Bu dosya türü HayCast aktarımında desteklenmiyor." }
        if(HayBookProtectedProgressCodec.isProtectedName(safeName))require(owner.isNotBlank()&&digest.matches(Regex("[a-f0-9]{64}"))&&HayBookProtectedProgressCodec.sizeValid(totalBytes)){"Şifreli ilerleme için doğru SHA-256, cihaz sahibi ve boyut gerekli."}
        require(reserveInterrupted()){"Mevcut yarım aktarımlar için yerel kota dolu; önce alanı veya kota sınırını kontrol edin."}

        val id = UUID.randomUUID().toString().replace("-", "")
        val part = File(root, "$id.part")
        val metadata = File(root, "$id.meta")
        require(reservePayload(id,totalBytes)){"HayCast yerel aktarım kotası dolu veya alan doğrulanamadı."}
        val transfer = Transfer(
            id = id,
            fileName = safeName,
            mimeType = mimeType.substringBefore(';').trim().lowercase().take(120),
            totalBytes = totalBytes,
            receivedBytes = 0L,
            createdAt = System.currentTimeMillis(),
            sha256 = digest, owner = owner, outgoing = outgoing
        )
        val entry = Entry(transfer, part, metadata)
        var partCreated=false
        try {
            check(!metadata.exists()){"Aktarım kimliği zaten var."}
            partCreated=part.createNewFile()
            check(partCreated) { "Aktarım dosyası oluşturulamadı." }
            persist(entry)
            entries[id] = entry
            return transfer
        } catch (error: Exception) {
            if(partCreated){part.delete();metadata.delete()}
            releasePayload(id)
            throw error
        }
    }

    @Synchronized
    fun findResumable(fileName: String, totalBytes: Long, mimeType: String? = null, sha256: String = "", owner: String = ""): Transfer? {
        val digest = normalizeHash(sha256)
        if (digest.isBlank()) return null
        val safeName = runCatching { sanitizeFileName(fileName) }.getOrNull() ?: return null
        val normalizedMime = mimeType?.substringBefore(';')?.trim()?.lowercase()
        return entries.values.firstOrNull {
            it.transfer.owner == owner && !it.transfer.outgoing && it.transfer.fileName == safeName && it.transfer.totalBytes == totalBytes && it.transfer.sha256 == digest &&
                (normalizedMime == null || it.transfer.mimeType == normalizedMime) &&
                it.partFile.isFile && it.partFile.length() == it.transfer.receivedBytes
        }?.transfer
    }

    @Synchronized
    fun resumeById(id: String, fileName: String, mimeType: String, totalBytes: Long, sha256: String): Transfer? {
        val entry = entries[id] ?: return null
        val safeName = sanitizeFileName(fileName)
        val mime = mimeType.substringBefore(';').trim().lowercase().take(120)
        val digest = normalizeHash(sha256)
        return entry.transfer.takeIf {
            it.fileName == safeName && it.mimeType == mime && it.totalBytes == totalBytes &&
                it.sha256 == digest && entry.partFile.isFile && entry.partFile.length() == it.receivedBytes
        }
    }

    @Synchronized
    fun append(id: String, offset: Long, chunk: ByteArray): Transfer {
        val entry = entries[id] ?: throw IllegalArgumentException("Aktarım bulunamadı veya süresi doldu.")
        require(chunk.isNotEmpty() && chunk.size <= maxChunkBytes) { "Aktarım parçası boyutu geçersiz." }
        require(entry.partFile.isFile&&!Files.isSymbolicLink(root.toPath())&&!Files.isSymbolicLink(entry.partFile.toPath())&&entry.partFile.canonicalFile.parentFile==root.canonicalFile){"Aktarım dosyası güvenli değil."}
        val currentLength = entry.partFile.length()
        require(offset == currentLength && offset == entry.transfer.receivedBytes) {
            "Aktarım konumu uyuşmuyor. Devam noktası: $currentLength"
        }
        require(currentLength + chunk.size <= entry.transfer.totalBytes) { "Dosya boyutu bildirilen sınırı aşıyor." }
        reserveInterrupted() // Restored transfers reserve remaining bytes before an upload resumes.
        require(reservePayload(id,entry.transfer.totalBytes-currentLength)){"HayCast yerel aktarım kotası dolu; mevcut yarım dosya korunuyor."}

        RandomAccessFile(entry.partFile, "rw").use { output ->
            output.seek(currentLength)
            output.write(chunk)
            output.fd.sync()
        }
        val updated = entry.copy(transfer = entry.transfer.copy(receivedBytes = entry.partFile.length()))
        try {
            persist(updated)
        } catch (error: Exception) {
            // Keep the data file and its durable metadata at the same offset.
            // Otherwise a failed metadata write would make this transfer impossible
            // to resume or append to safely.
            runCatching {
                RandomAccessFile(entry.partFile, "rw").use { rollback ->
                    rollback.setLength(currentLength)
                    rollback.fd.sync()
                }
            }.exceptionOrNull()?.let(error::addSuppressed)
            throw error
        }
        entries[id] = updated
        // Only release credit after the exact written bytes and durable offset are confirmed.
        if(entry.partFile.length()==currentLength+chunk.size)consumePayload(id,chunk.size.toLong())
        return updated.transfer
    }

    @Synchronized
    fun resumeOffset(id: String): Long =
        entries[id]?.let { entry ->
            val actual = entry.partFile.length()
            if (actual == entry.transfer.receivedBytes && actual <= entry.transfer.totalBytes) actual else 0L
        } ?: throw IllegalArgumentException("Aktarım bulunamadı veya süresi doldu.")

    @Synchronized
    fun complete(id: String): File {
        val entry = entries[id] ?: throw IllegalArgumentException("Aktarım bulunamadı veya süresi doldu.")
        val actualLength = entry.partFile.length()
        require(actualLength == entry.transfer.totalBytes && actualLength == entry.transfer.receivedBytes) {
            "Aktarım tamamlanmadı; ${entry.transfer.totalBytes - actualLength} bayt kaldı."
        }
        // Reject replaced paths before reading the payload or computing its hash.
        require(entry.partFile.isFile && !Files.isSymbolicLink(entry.partFile.toPath())) { "Aktarım dosyası güvenli değil." }
        if (!HayCastContentTypePolicy.matches(entry.partFile, entry.transfer.fileName)) {
            cancel(id)
            throw IllegalArgumentException("Dosya içeriği uzantısıyla uyuşmuyor veya desteklenen kapsayıcı geçersiz. Aktarım kaldırıldı.")
        }
        if(HayBookProtectedProgressCodec.isProtectedName(entry.transfer.fileName))require(entry.transfer.sha256.matches(Regex("[a-f0-9]{64}"))&&HayBookProtectedProgressCodec.sizeValid(actualLength)){"Şifreli ilerleme bütünlük bilgisi geçersiz."}
        if (entry.transfer.sha256.isNotBlank() && hash(entry.partFile) != entry.transfer.sha256) {
            cancel(id)
            throw IllegalArgumentException("Dosya bütünlüğü doğrulanamadı (SHA-256 uyuşmuyor). Aktarım kaldırıldı.")
        }
        val category=HayCastStorageCategory.of(entry.transfer.fileName)
        val directory=safeCategoryDirectory(category,true) ?: error("Dosya kategorisi güvenli şekilde açılamadı.")
        val destination = File(directory, "$id-${entry.transfer.fileName}")
        val ownerFile=File(completedDirectory,"$id.owner")
        check(!destination.exists()&&!Files.isSymbolicLink(destination.toPath())&&
            !ownerFile.exists()&&!Files.isSymbolicLink(ownerFile.toPath())&&
            !Files.isSymbolicLink(entry.partFile.toPath())) { "Dosya kimliği veya yolu geçersiz." }
        Files.move(entry.partFile.toPath(),destination.toPath())
        var ownerCreated=false
        try {
            // Publish ownership before consuming the partial metadata; absent ownership fails closed.
            check(ownerFile.createNewFile()){"Dosya kimliği zaten var."}
            ownerCreated=true
            java.io.FileOutputStream(ownerFile).use { out ->
                Properties().apply {
                    setProperty("owner", entry.transfer.owner)
                    setProperty("outgoing", entry.transfer.outgoing.toString())
                    setProperty("mime", entry.transfer.mimeType)
                    setProperty("completedAt",System.currentTimeMillis().toString())
                    if(entry.transfer.sha256.isNotBlank())setProperty("verifiedSha256",entry.transfer.sha256)
                }.store(out, "HayCast private ownership")
                out.fd.sync()
            }
        } catch (error: Exception) {
            if(ownerCreated)ownerFile.delete()
            runCatching{Files.move(destination.toPath(),entry.partFile.toPath())}.exceptionOrNull()?.let(error::addSuppressed)
            throw error
        }
        entry.metadataFile.delete()
        entries.remove(id)
        releasePayload(id)
        if(entry.transfer.owner.isNotBlank())recordHistory(id,entry.transfer.owner,"stored",entry.transfer.fileName,actualLength,entry.transfer.outgoing)
        return destination
    }

    @Synchronized
    fun cancel(id: String): Boolean {
        val entry = entries.remove(id) ?: return false
        entry.partFile.delete()
        entry.metadataFile.delete()
        releasePayload(id)
        return true
    }

    /** Only known one-level categories and the legacy flat folder are considered. */
    private fun validCompletedRoot():Boolean=runCatching{
        completedDirectory.isDirectory&&!Files.isSymbolicLink(completedDirectory.toPath())&&
            completedDirectory.canonicalFile.parentFile==root.canonicalFile
    }.getOrDefault(false)

    private fun safeCategoryDirectory(category:HayCastStorageCategory,create:Boolean):File?=runCatching{
        if(!validCompletedRoot())return null
        val directory=File(completedDirectory,category.folder)
        if(Files.isSymbolicLink(directory.toPath()))return null
        if(create&&!directory.exists()&&!directory.mkdir())return null
        directory.takeIf{it.isDirectory&&!Files.isSymbolicLink(it.toPath())&&
            it.canonicalFile.parentFile==completedDirectory.canonicalFile}
    }.getOrNull()

    private fun directFiles(directory:File):List<File> = runCatching{
        directory.listFiles().orEmpty().filter{file->
            file.isFile&&!Files.isSymbolicLink(file.toPath())&&file.canonicalFile.parentFile==directory.canonicalFile
        }
    }.getOrDefault(emptyList())

    private fun completedStorageBytes():Long{
        if(!validCompletedRoot())return 0L
        return directFiles(completedDirectory).sumOf{it.length()}+
            HayCastStorageCategory.entries.mapNotNull{safeCategoryDirectory(it,false)}.sumOf{dir->directFiles(dir).sumOf{it.length()}}
    }

    @Synchronized
    fun completedFileById(id: String): File? {
        if (!id.matches(Regex("[a-f0-9]{32}"))) return null
        return completedFiles().filter{it.name.startsWith("$id-")}.singleOrNull()
    }

    @Synchronized
    fun completedFiles(): List<File> {
        if(!validCompletedRoot())return emptyList()
        val candidates=directFiles(completedDirectory)+
            HayCastStorageCategory.entries.mapNotNull{safeCategoryDirectory(it,false)}.flatMap(::directFiles)
        // Do not expose an ambiguous ID, even if a damaged directory has duplicate copies.
        return candidates.filter{it.name.matches(Regex("[a-f0-9]{32}-.+"))&&!it.name.endsWith(".part")&&!it.name.endsWith(".owner")}
            .groupBy{it.name.substringBefore('-')}.values.mapNotNull{it.singleOrNull()}.sortedByDescending{it.lastModified()}
    }

    @Synchronized
    fun completedReceipts(owner: String): List<CompletedReceipt> {
        if (owner.isBlank()) return emptyList()
        return completedFiles().mapNotNull { file ->
            val id = file.name.substringBefore('-')
            if (entries.containsKey(id)) return@mapNotNull null
            val meta = ownership(id)?.takeIf { it.getProperty("owner") == owner } ?: return@mapNotNull null
            val size = file.length().takeIf { it in 1..maxFileBytes } ?: return@mapNotNull null
            val completedAt = meta.getProperty("completedAt")?.toLongOrNull()?.takeIf { it > 0 }
            val verifiedAtReceipt = meta.getProperty("verifiedSha256")?.matches(Regex("[a-f0-9]{64}")) == true
            CompletedReceipt(id, file.name.substringAfter('-'), size, meta.getProperty("outgoing") == "true",
                meta.getProperty("mime")?.take(120) ?: "application/octet-stream",
                HayCastStorageCategory.of(file.name).folder, completedAt, verifiedAtReceipt)
        }
    }

    @Synchronized
    fun details(fileName:String):FileDetails?{
        val id=fileName.substringBefore('-')
        val file=completedFileById(id)?.takeIf{it.name==fileName}?:return null
        val meta=ownership(id)
        val direction=when{
            meta?.getProperty("outgoing")=="true"->"TV → Telefon"
            !meta?.getProperty("owner").isNullOrBlank()->"Telefon → TV"
            else->"Yerel / eski dosya"
        }
        val verified=meta?.getProperty("verifiedSha256")?.takeIf{it.matches(Regex("[a-f0-9]{64}"))}
        val date=meta?.getProperty("completedAt")?.toLongOrNull()?.takeIf{it>0}?:file.lastModified()
        return FileDetails(file,file.name.substringAfter('-'),meta?.getProperty("mime")?.take(120)?:"application/octet-stream",file.length(),date,direction,verified)
    }

    @Synchronized
    fun deleteCompletedFile(fileName: String): Boolean {
        val candidates=completedFiles()
        // Full canonical generated name can be longer than a user-supplied leaf.
        val exact=candidates.singleOrNull{it.name==fileName}
        if(exact!=null)return removeCompleted(exact)
        val safeName=sanitizeFileName(fileName)
        val target=candidates.filter{it.name.endsWith("-$safeName")}.singleOrNull()?:return false
        return removeCompleted(target)
    }

    @Synchronized
    fun deleteCompletedFileById(id: String): Boolean = completedFileById(id)?.let(::removeCompleted)?:false

    /** Local owner storage page: exact generated filename and displayed receipt fields. */
    @Synchronized
    fun deleteCompletedFileIfUnchanged(expected:FileDetails):Boolean {
        val current=details(expected.file.name)?:return false
        if(current!=expected||entries.containsKey(expected.file.name.substringBefore('-')))return false
        val progress=readProgress[expected.file.name.substringBefore('-')]
        if(progress!=null&&System.nanoTime()-progress.atNanos in 0L..readProgressTtlNanos)return false
        return removeCompleted(current.file)
    }

    private fun removeCompleted(target: File): Boolean {
        val current=completedFileById(target.name.substringBefore('-'))?:return false
        if(current!=target)return false
        val id=target.name.substringBefore('-')
        val meta=ownership(id)
        val ownerId=meta?.getProperty("owner").orEmpty()
        val name=target.name.substringAfter('-')
        val size=target.length()
        val removed = target.delete()
        if (removed) {
            readProgress.remove(id)
            if(ownerId.isNotBlank())recordHistory(id,ownerId,"deleted",name,size,meta?.getProperty("outgoing")=="true")
            val owner=File(completedDirectory,id+".owner")
            if(!Files.isSymbolicLink(owner.toPath())&&owner.canonicalFile.parentFile==completedDirectory.canonicalFile)owner.delete()
        }
        return removed
    }

    private fun ownership(id: String): Properties? {
        if (!id.matches(Regex("[a-f0-9]{32}"))||!validCompletedRoot()) return null
        return runCatching {
            val owner=File(completedDirectory,"$id.owner")
            if(!owner.isFile||Files.isSymbolicLink(owner.toPath())||owner.canonicalFile.parentFile!=completedDirectory.canonicalFile)return null
            Properties().apply { owner.inputStream().use { load(it) } }
        }.getOrNull()
    }

    @Synchronized
    fun ownedBy(id: String, owner: String): Boolean =
        owner.isNotBlank() && (entries[id]?.transfer?.owner ?: ownership(id)?.getProperty("owner")) == owner

    @Synchronized fun isProtectedProgress(id:String):Boolean = entries[id]?.transfer?.fileName?.let(HayBookProtectedProgressCodec::isProtectedName)
        ?:completedFileById(id)?.name?.let(HayBookProtectedProgressCodec::isProtectedName)?:false
    @Synchronized
    fun isOutgoing(id: String): Boolean = entries[id]?.transfer?.outgoing
        ?: (ownership(id)?.getProperty("outgoing") == "true")

    @Synchronized
    fun mimeOf(id: String): String = ownership(id)?.getProperty("mime") ?: "application/octet-stream"

    @Synchronized
    fun readChunk(id: String, owner: String, offset: Long, limit: Int): ByteArray {
        require(ownedBy(id, owner)) { "Dosya bu cihaza ait değil." }
        val file = completedFileById(id) ?: throw IllegalArgumentException("Dosya bulunamadı.")
        require(offset in 0 until file.length() && limit in 1..256 * 1024) { "İndirme konumu geçersiz." }
        val bytes=RandomAccessFile(file, "r").use { input ->
            input.seek(offset)
            ByteArray(minOf(limit.toLong(), file.length() - offset).toInt()).also { input.readFully(it) }
        }
        // A last-range request alone proves nothing. Record only contiguous bytes
        // actually read from offset zero, with a process-local expiry.
        val now=System.nanoTime()
        readProgress.entries.removeAll{now-it.value.atNanos !in 0L..readProgressTtlNanos}
        val previous=readProgress[id]
        if(offset==0L)readProgress[id]=ReadProgress(owner,bytes.size.toLong(),now)
        else if(previous?.owner==owner&&previous.served==offset)readProgress[id]=ReadProgress(owner,offset+bytes.size,now)
        return bytes
    }

    /** Event history is available only to the matching authorized owner. */
    @Synchronized
    fun transferHistory(owner:String):List<HayCastTransferHistory.Event> =
        if(validCompletedRoot())history.events(owner)else emptyList()

    /**
     * Explicit browser acknowledgment. A completed contiguous range delivery by
     * the TV is required; never infer that a browser's download manager saved data.
     * picker_written means the browser reported a successful writable close.
     */
    @Synchronized
    fun acknowledgeDownload(id:String,owner:String,bytes:Long,state:String):Boolean {
        if(state!="picker_written"&&state!="browser_received"||!ownedBy(id,owner))return false
        val file=completedFileById(id)?:return false
        if(bytes<=0||file.length()!=bytes)return false
        val old=history.events(owner).any{it.id==id&&it.state==state&&it.bytes==bytes}
        if(old)return true // idempotent retry of a previously recorded event
        val progress=readProgress[id]?:return false
        if(progress.owner!=owner||progress.served!=bytes||System.nanoTime()-progress.atNanos !in 0L..readProgressTtlNanos)return false
        val result=recordHistory(id,owner,state,file.name.substringAfter('-'),bytes,isOutgoing(id))
        if(result)readProgress.remove(id)
        return result
    }

    private fun recordHistory(id:String,owner:String,state:String,name:String,bytes:Long,outgoing:Boolean):Boolean {
        if(!validCompletedRoot())return false
        val now=System.currentTimeMillis()
        return history.record(owner,HayCastTransferHistory.Event(id,state,HayCastStorageCategory.of(name).folder,bytes,outgoing,now),now)
    }

    @Synchronized
    fun activeTransfers(): List<Transfer> = entries.values
        .map { it.transfer.copy(receivedBytes = it.partFile.length()) }
        .sortedBy { it.createdAt }

    private fun persist(entry: Entry) {
        val properties = Properties().apply {
            setProperty("id", entry.transfer.id)
            setProperty("fileName", entry.transfer.fileName)
            setProperty("mimeType", entry.transfer.mimeType)
            setProperty("totalBytes", entry.transfer.totalBytes.toString())
            setProperty("receivedBytes", entry.partFile.length().toString())
            setProperty("createdAt", entry.transfer.createdAt.toString())
            setProperty("sha256", entry.transfer.sha256)
            setProperty("owner", entry.transfer.owner)
            setProperty("outgoing", entry.transfer.outgoing.toString())
        }
        val temp = File(root, entry.transfer.id + ".meta.tmp")
        try {
            java.io.FileOutputStream(temp).use { output -> properties.store(output, "HayCast transfer metadata"); output.fd.sync() }
            Files.move(temp.toPath(), entry.metadataFile.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally { temp.delete() }
    }

    private fun restoreInterruptedTransfers() {
        root.listFiles { file -> file.isFile && file.name.endsWith(".meta") }
            .orEmpty()
            .forEach { metadata ->
                runCatching {
                    val properties = Properties().apply { metadata.inputStream().use { input -> load(input) } }
                    val id = properties.getProperty("id").orEmpty()
                    require(id.matches(Regex("[a-f0-9]{32}")))
                    val name = sanitizeFileName(properties.getProperty("fileName").orEmpty())
                    val mime = properties.getProperty("mimeType").orEmpty().lowercase()
                    val total = properties.getProperty("totalBytes")?.toLongOrNull() ?: throw IllegalArgumentException("Aktarım boyutu metadata içinde geçersiz.")
                    val recorded = properties.getProperty("receivedBytes")?.toLongOrNull() ?: throw IllegalArgumentException("Aktarım konumu metadata içinde geçersiz.")
                    val created = properties.getProperty("createdAt")?.toLongOrNull() ?: throw IllegalArgumentException("Aktarım tarihi metadata içinde geçersiz.")
                    val part = File(root, "$id.part")
                    val actual = part.length()
                    require(total in 1..maxFileBytes && actual == recorded && actual <= total)
                    require(isSupportedMedia(name, mime) && part.isFile && !Files.isSymbolicLink(part.toPath()))
                    require(!entries.containsKey(id)) { "Yinelenen aktarım kimliği." }
                    require(entries.size < MAX_ACTIVE_TRANSFERS) { "Etkin aktarım sınırı aşıldı." }
                    // Do not count unprocessed .part files here: their metadata may
                    // still be waiting in this restore pass. Count completed media and
                    // already-accepted reservations, then reserve this candidate's full size.
                    val completedBytes = completedStorageBytes()
                    val acceptedBytes = entries.values.sumOf { it.transfer.totalBytes }
                    require(completedBytes + acceptedBytes + total <= maxStoredBytes) {
                        "Geri yüklenen aktarım depolama sınırını aşıyor."
                    }
                    val digest = normalizeHash(properties.getProperty("sha256", ""))
                    if(HayBookProtectedProgressCodec.isProtectedName(name))require(digest.matches(Regex("[a-f0-9]{64}"))&&HayBookProtectedProgressCodec.sizeValid(total)&&properties.getProperty("owner","").isNotBlank())
                    val transfer = Transfer(id, name, mime, total, actual, created, digest, properties.getProperty("owner", ""), properties.getProperty("outgoing") == "true")
                    entries[id] = Entry(transfer, part, metadata)
                }.onFailure {
                    metadata.delete()
                    val id = metadata.name.removeSuffix(".meta")
                    if (id.matches(Regex("[a-f0-9]{32}"))) File(root, "$id.part").delete()
                }
            }

        root.listFiles { file -> file.isFile && file.name.endsWith(".meta.tmp") }.orEmpty().forEach { it.delete() }
        // A crash or damaged metadata can leave a .part file with no valid
        // resumable entry. Remove those orphans so they cannot consume the
        // private transfer quota indefinitely.
        root.listFiles { file -> file.isFile && file.name.endsWith(".part") }
            .orEmpty()
            .forEach { part ->
                val id = part.name.removeSuffix(".part")
                if (id !in entries) part.delete()
            }
    }

    private fun normalizeHash(raw: String): String {
        val value=raw.trim().lowercase(java.util.Locale.ROOT)
        require(value.isBlank() || value.matches(Regex("[a-f0-9]{64}"))) { "SHA-256 biçimi geçersiz." }
        return value
    }

    private fun hash(file: File): String {
        val digest=MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer=ByteArray(64*1024)
            while(true){val count=input.read(buffer);if(count<0)break;digest.update(buffer,0,count)}
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun sanitizeFileName(raw: String): String {
        require(!raw.contains('/') && !raw.contains('\\') && !raw.any { it.isISOControl() }) { "Dosya yolu geçersiz." }
        val leaf = raw.replace('\\', '/').substringAfterLast('/').trim()
        val safe = leaf.replace(Regex("[^\\p{L}\\p{N}._ -]"), "_")
            .trim('.', ' ')
            .take(120)
        require(safe.isNotBlank() && safe != "." && safe != "..") { "Dosya adı geçersiz." }
        return safe
    }

    private fun isSupportedMedia(fileName: String, mimeType: String): Boolean {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        val video = setOf("mp4", "m4v", "mkv", "webm", "mov", "avi", "ts", "mpeg", "mpg")
        val audio = setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac")
        val image = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")
        val documents = mapOf("pdf" to "application/pdf", "txt" to "text/plain", "csv" to "text/csv",
            "doc" to "application/msword", "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "xls" to "application/vnd.ms-excel", "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "apk" to "application/vnd.android.package-archive", "url" to "text/plain", "haysecure" to "application/octet-stream")
        val normalizedMime = mimeType.substringBefore(';').trim().lowercase()
        if (!HayCastContentTypePolicy.declaredImageTypeMatches(extension, normalizedMime)) return false
        documents[extension]?.let { return normalizedMime == "application/octet-stream" || normalizedMime == it }
        val expectedPrefix = when (extension) {
            in video -> "video/"
            in audio -> "audio/"
            in image -> "image/"
            else -> return false
        }
        return normalizedMime == "application/octet-stream" || normalizedMime.startsWith(expectedPrefix)
    }

    companion object {
        const val DEFAULT_MAX_FILE_BYTES = 512L * 1024L * 1024L
        const val DEFAULT_MAX_CHUNK_BYTES = 1024 * 1024
        const val MAX_ACTIVE_TRANSFERS = 3
        const val MAX_STORED_BYTES = 1024L * 1024L * 1024L
    }
}
