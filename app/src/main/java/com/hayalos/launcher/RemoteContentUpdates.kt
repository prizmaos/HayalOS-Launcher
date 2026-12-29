package com.hayalos.launcher

import android.content.Context
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

data class RemoteContentResult(
    val manifestVersion: Int,
    val updatedFiles: Int,
    val unchangedFiles: Int,
    val message: String
)

internal class CatalogQuotaUnavailableException:IllegalStateException("Uzak içerik depolama kotası dolu veya alan doğrulanamadı.")

/** Downloads verified non-code content. APK releases remain the only way to change executable code. */
object RemoteContentUpdates {
    // Explicitly selected public GitHub mirror; manifest and files limited to its /main/content/ path.
    private const val MAX_MANIFEST_BYTES = 256 * 1024
    private const val MAX_CONTENT_BYTES = 2 * 1024 * 1024
    private const val MAX_FILES = 12
    private val idPattern = Regex("[a-z0-9_]{1,48}")
    private val filePattern = Regex("[a-z0-9_-]{1,64}\\.json")
    private val hashPattern = Regex("[a-fA-F0-9]{64}")

    @Synchronized
    fun checkAndInstall(context: Context, authorization:()->Boolean = { AdvancedPrefs.get(context).profile==HayalProfile.MAIN }): RemoteContentResult {
        require(authorization()) { "İçerik güncellemesi yetkisi yok." }
        val source=CatalogSourcePolicy.source(context)?:error("Kamuya açık yetkili katalog aynası tanımlanmamış.")
        val fileBase=CatalogSourcePolicy.base(source)?:error("Katalog kaynağı geçersiz.")
        fun authorized()=authorization()&&CatalogSourcePolicy.source(context)==source
        val manifestBytes = download(fileBase+"manifest.json", MAX_MANIFEST_BYTES)
        val manifest = JSONObject(manifestBytes.toString(Charsets.UTF_8))
        val version = manifest.optInt("version", -1)
        require(version >= 1) { "İçerik manifest sürümü geçersiz." }
        val entries = manifest.optJSONArray("files") ?: error("Manifest dosya listesi bulunamadı.")
        require(entries.length() in 1..MAX_FILES) { "Manifest dosya sayısı sınır dışında." }

        val directory = File(context.filesDir, "remote_content").apply { mkdirs() }
        var updated = 0
        var unchanged = 0
        val seenIds = mutableSetOf<String>()
        val seenFiles = mutableSetOf<String>()
        val stagedFiles = mutableListOf<Pair<File, File>>()
        try {
            // Validate and download every changed file before replacing any live content.
            // A bad later manifest entry must not leave the device with a half-updated catalog.
            for (index in 0 until entries.length()) {
                val item = entries.optJSONObject(index) ?: error("Manifest kaydı okunamadı.")
                val id = item.optString("id")
                val fileName = item.optString("file")
                val url = item.optString("url")
                val expectedSize = item.optLong("size", -1L)
                val expectedHash = item.optString("sha256")
                require(idPattern.matches(id)) { "İçerik kimliği geçersiz." }
                require(filePattern.matches(fileName)) { "İçerik dosya adı geçersiz." }
                require(seenIds.add(id) && seenFiles.add(fileName)) { "Manifest içinde yinelenen içerik kaydı var." }
                require(url == fileBase + fileName) { "İzin verilmeyen içerik adresi." }
                require(expectedSize in 1..MAX_CONTENT_BYTES.toLong()) { "İçerik boyutu sınır dışında." }
                require(hashPattern.matches(expectedHash)) { "İçerik SHA-256 değeri geçersiz." }

                val target = File(directory, "$id.json")
                if (target.isFile && target.length() == expectedSize && sha256(target.readBytes()).equals(expectedHash, true)) {
                    unchanged++
                    continue
                }

                require(authorized()) { "İçerik güncellemesi iptal edildi." }
                val budget=kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO){
                    StorageCategoryQuota.tryReserveGrowth(context,"catalogs",expectedSize)
                }?:throw CatalogQuotaUnavailableException()
                try{
                    val bytes = download(url, MAX_CONTENT_BYTES)
                    require(authorized()) { "İçerik güncellemesi iptal edildi." }
                    require(bytes.size.toLong() == expectedSize) { "$fileName boyut doğrulaması başarısız." }
                    require(sha256(bytes).equals(expectedHash, true)) { "$fileName SHA-256 doğrulaması başarısız." }
                    // Catalogs are data-only JSON; reject malformed payloads before staging.
                    JSONObject(bytes.toString(Charsets.UTF_8))
                    // Fresh random stage owned by this operation; record it before writing so a failed write is cleaned up.
                    val staged = File.createTempFile("."+id+"-", ".stage", directory)
                    stagedFiles += staged to target
                    staged.writeBytes(bytes)
                    require(staged.length()==expectedSize){"Geçici içerik boyutu doğrulanamadı."}
                }finally{
                    // The closed stage is now included in the next measured scan. No growth reservation remains held.
                    kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO){budget.close()}
                }
            }

            // Only after the complete manifest and every payload pass validation do we publish.
            require(authorized()) { "İçerik güncellemesi iptal edildi." }
            stagedFiles.forEach { (staged, target) ->
                try {
                    Files.move(staged.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                } catch (_: Exception) {
                    Files.move(staged.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
                }
                updated++
            }
        } finally {
            stagedFiles.forEach { (staged, _) -> if (staged.exists()) staged.delete() }
        }

        context.getSharedPreferences("hayalos_content_updates", Context.MODE_PRIVATE).edit()
            .putInt("manifest_version", version)
            .putString("last_check_source",source)
            .putLong("last_check", System.currentTimeMillis())
            .apply()
        val summary = if (updated > 0) "$updated içerik dosyası güncellendi." else "İçerikler zaten güncel."
        return RemoteContentResult(version, updated, unchanged, summary)
    }

    fun readText(context: Context, id: String): String? {
        if (!idPattern.matches(id)) return null
        val file = File(File(context.filesDir, "remote_content"), "$id.json")
        if (!file.isFile || file.length() !in 1..MAX_CONTENT_BYTES.toLong()) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    fun lastCheck(context: Context): Long {
        val source=CatalogSourcePolicy.source(context)?:return 0L
        val p=context.getSharedPreferences("hayalos_content_updates",Context.MODE_PRIVATE)
        return if(p.getString("last_check_source",null)==source)p.getLong("last_check",0L)else 0L
    }

    private fun download(url: String, maxBytes: Int): ByteArray {
        var connection: HttpURLConnection? = null
        return try {
            require(url.startsWith("https://", ignoreCase = true)) { "İçerik kaynağı güvenli HTTPS olmalı." }
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 12000
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "HayalOS-ContentUpdater/1")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("Accept-Encoding", "identity")
            }
            require(connection.responseCode == HttpURLConnection.HTTP_OK) { "İçerik sunucusuna ulaşılamadı (${connection.responseCode})." }
            val declared = connection.contentLengthLong
            require(declared <= maxBytes.toLong()) { "Sunucudan gelen dosya izin verilen boyutu aşıyor." }
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= maxBytes) { "İndirilen dosya boyut sınırını aştı." }
                    output.write(buffer, 0, count)
                }
            }
            output.toByteArray()
        } finally {
            connection?.disconnect()
        }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
