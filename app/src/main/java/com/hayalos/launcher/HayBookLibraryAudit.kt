package com.hayalos.launcher

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

internal enum class HayBookAuditKind(val label: String) {
    MISSING("Dosya bulunamadı"), UNREADABLE("Dosya okunamıyor"), OUTSIDE("Kitaplık dışı dosya"),
    EMPTY("Boş dosya"), COVER("Yerel kapak bulunamadı"), METADATA("Eksik bilgi"), DUPLICATE("Aynı dosya içeriği")
}
internal data class HayBookAuditFinding(val title: String, val kind: HayBookAuditKind, val detail: String)
internal data class HayBookAuditReport(
    val records: Int, val checked: Int, val hashChecked: Int, val hashSkipped: Int,
    val findings: List<HayBookAuditFinding>
)

/** Read-only local audit; hashes only equal-size candidates, with a finite IO budget. */
internal object HayBookLibraryAudit {
    private const val HASH_BUDGET = 512L * 1024 * 1024
    private const val MAX_RECORDS = 2000

    suspend fun scan(records: List<HayBookRecord>, root: File, budget: Long = HASH_BUDGET): HayBookAuditReport =
        withContext(Dispatchers.IO) {
            val canonicalRoot = root.canonicalFile
            fun safeFile(path: String): File? = runCatching { File(path).canonicalFile }.getOrNull()
                ?.takeIf { it.path.startsWith(canonicalRoot.path + File.separator) }
            val findings = mutableListOf<HayBookAuditFinding>()
            val groups = linkedMapOf<Long, MutableList<Pair<HayBookRecord, File>>>()
            val selected = records.take(MAX_RECORDS)
            for (record in selected) {
                ensureActive()
                val title = record.title.ifBlank { "Başlıksız kitap" }
                val file = safeFile(record.file)
                when {
                    file == null -> findings += HayBookAuditFinding(title, HayBookAuditKind.OUTSIDE, "Yalnız HayBook klasörü denetlenir.")
                    !file.isFile -> findings += HayBookAuditFinding(title, HayBookAuditKind.MISSING, "Kayıt korunuyor; dosyayı yeniden ekleyebilirsin.")
                    !file.canRead() -> findings += HayBookAuditFinding(title, HayBookAuditKind.UNREADABLE, "Yerel okuma izni veya dosya durumu kontrol edilmeli.")
                    file.length() == 0L -> findings += HayBookAuditFinding(title, HayBookAuditKind.EMPTY, "Dosya 0 bayt.")
                    else -> groups.getOrPut(file.length()) { mutableListOf() }.add(record to file)
                }
                if (record.title.isBlank() || record.author.isBlank())
                    findings += HayBookAuditFinding(title, HayBookAuditKind.METADATA, "Başlık veya yazar bilgisi eksik.")
                if (record.cover.isNotBlank() && safeFile(record.cover)?.isFile != true)
                    findings += HayBookAuditFinding(title, HayBookAuditKind.COVER, "Kayıtlı kapak dosyası bulunamadı; varsayılan kapak kullanılabilir.")
            }
            var remaining = budget.coerceIn(0L, HASH_BUDGET)
            var hashed = 0
            var skipped = 0
            val buffer = ByteArray(64 * 1024)
            for ((size, candidates) in groups) {
                if (candidates.size < 2) continue
                val equalHashes = linkedMapOf<String, MutableList<HayBookRecord>>()
                for ((record, file) in candidates) {
                    ensureActive()
                    if (size > remaining) { skipped++; continue }
                    remaining -= size
                    val stamp = file.lastModified()
                    val digest = MessageDigest.getInstance("SHA-256")
                    // A file may disappear/change during scanning; do not report unverified equality.
                    val hash = try {
                        var consumed = 0L
                        file.inputStream().use { input ->
                            while (true) {
                                ensureActive()
                                val read = input.read(buffer)
                                if (read < 0) break
                                consumed += read
                                check(consumed <= size)
                                digest.update(buffer, 0, read)
                            }
                        }
                        if (consumed != size || file.length() != size || file.lastModified() != stamp) null
                        else digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
                    } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                    catch (_: Exception) { null }
                    if (hash == null) { skipped++; continue }
                    hashed++
                    equalHashes.getOrPut(hash) { mutableListOf() }.add(record)
                }
                equalHashes.values.filter { it.size > 1 }.forEach { same ->
                    val first = same.first().title.ifBlank { "Başlıksız kitap" }
                    findings += HayBookAuditFinding(first, HayBookAuditKind.DUPLICATE,
                        "${same.size} kayıt • " + same.joinToString(", ") { it.title.ifBlank { "Başlıksız kitap" } }.take(240))
                }
            }
            HayBookAuditReport(records.size, selected.size, hashed, skipped, findings)
        }
}
