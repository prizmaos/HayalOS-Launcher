package com.hayalos.launcher

import java.io.File
import java.io.RandomAccessFile
import java.util.zip.ZipFile

/** Bounded container signature checks, NOT a malware scan, decoder test or APK installation check. */
internal object HayCastContentTypePolicy {
    private val declaredImages = mapOf(
        "jpg" to setOf("image/jpeg", "image/jpg"),
        "jpeg" to setOf("image/jpeg", "image/jpg"),
        "png" to setOf("image/png"),
        "webp" to setOf("image/webp"),
        "gif" to setOf("image/gif"),
        "bmp" to setOf("image/bmp", "image/x-ms-bmp")
    )
    private val zipRequired = mapOf(
        "apk" to listOf("AndroidManifest.xml"),
        "docx" to listOf("[Content_Types].xml", "word/document.xml"),
        "xlsx" to listOf("[Content_Types].xml", "xl/workbook.xml"),
        "pptx" to listOf("[Content_Types].xml", "ppt/presentation.xml")
    )

    private val mediaContainers = mapOf(
        "mp4" to "iso", "m4v" to "iso", "mov" to "iso", "m4a" to "iso",
        "mkv" to "ebml", "webm" to "ebml", "avi" to "avi",
        "ts" to "ts", "mpeg" to "mpeg", "mpg" to "mpeg",
        "mp3" to "mp3", "aac" to "aac", "ogg" to "ogg", "opus" to "ogg",
        "wav" to "wav", "flac" to "flac"
    )

    private val declaredMedia = mapOf(
        "mp4" to setOf("video/mp4"), "m4v" to setOf("video/mp4", "video/x-m4v"),
        "mov" to setOf("video/quicktime", "video/mp4"), "mkv" to setOf("video/x-matroska", "video/matroska"),
        "webm" to setOf("video/webm"), "avi" to setOf("video/x-msvideo", "video/avi", "video/msvideo"),
        "ts" to setOf("video/mp2t", "video/mpeg"), "mpeg" to setOf("video/mpeg"), "mpg" to setOf("video/mpeg"),
        "mp3" to setOf("audio/mpeg", "audio/mp3"), "m4a" to setOf("audio/mp4", "audio/x-m4a", "audio/m4a"),
        "aac" to setOf("audio/aac", "audio/aacp", "audio/x-aac"), "ogg" to setOf("audio/ogg", "application/ogg"),
        "opus" to setOf("audio/opus", "audio/ogg", "application/ogg"),
        "wav" to setOf("audio/wav", "audio/x-wav", "audio/wave", "audio/vnd.wave"),
        "flac" to setOf("audio/flac", "audio/x-flac")
    )

    fun declaredMediaTypeMatches(extension: String, mime: String): Boolean =
        declaredMedia[extension]?.let { mime == "application/octet-stream" || mime in it } ?: false

    fun declaredImageTypeMatches(extension: String, mime: String): Boolean =
        declaredImages[extension]?.let { mime == "application/octet-stream" || mime in it } ?: true

    fun matches(file: File, displayName: String): Boolean {
        val extension = displayName.substringAfterLast('.', "").lowercase()
        if(extension=="haysecure")return HayBookProtectedProgressCodec.headerMatches(file)
        if (extension !in declaredImages && extension != "pdf" && extension !in zipRequired && extension !in mediaContainers) return true
        return runCatching {
            if (!file.isFile) return false
            val header = file.inputStream().use { input ->
                val bytes = ByteArray(minOf(file.length(), 1024L).toInt())
                var offset = 0
                while (offset < bytes.size) {
                    val read = input.read(bytes, offset, bytes.size - offset)
                    if (read <= 0) break
                    offset += read
                }
                bytes.copyOf(offset)
            }
            fun at(offset: Int, vararg bytes: Int): Boolean =
                offset >= 0 && header.size >= offset + bytes.size &&
                    bytes.indices.all { (header[offset + it].toInt() and 0xff) == bytes[it] }
            fun ascii(offset: Int, value: String): Boolean =
                at(offset, *value.map { it.code }.toIntArray())
            // Strong signatures identify different content without claiming
            // a successful decoder probe. Unrecognized audio/video headers
            // are accepted for compatibility with raw/fragmented streams.
            val recognizedContainer = when {
                ascii(0, "%PDF-") -> "pdf"
                at(0, 0xff, 0xd8, 0xff) || at(0, 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a) ||
                    ascii(0, "GIF87a") || ascii(0, "GIF89a") || ascii(0, "BM") && header.size >= 14 || ascii(0, "RIFF") && ascii(8, "WEBP") -> "image"
                at(0, 0x50, 0x4b, 0x03, 0x04) -> "zip"
                ascii(4, "ftyp") || ascii(4, "moov") || ascii(4, "mdat") -> "iso"
                at(0, 0x1a, 0x45, 0xdf, 0xa3) -> "ebml"
                ascii(0, "RIFF") && ascii(8, "AVI ") -> "avi"
                ascii(0, "RIFF") && ascii(8, "WAVE") -> "wav"
                ascii(0, "OggS") -> "ogg"
                ascii(0, "fLaC") -> "flac"
                ascii(0, "ID3") -> "mp3"
                at(0, 0x7f, 0x45, 0x4c, 0x46) || ascii(0, "MZ") -> "executable"
                at(0, 0xd0, 0xcf, 0x11, 0xe0, 0xa1, 0xb1, 0x1a, 0xe1) -> "ole"
                at(0, 0x00, 0x00, 0x01, 0xba) || at(0, 0x00, 0x00, 0x01, 0xb3) -> "mpeg"
                at(0, 0x47) && at(188, 0x47) && at(376, 0x47) -> "ts"
                else -> null
            }
            when (extension) {
                "jpg", "jpeg" -> at(0, 0xff, 0xd8, 0xff)
                "png" -> at(0, 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)
                "gif" -> ascii(0, "GIF87a") || ascii(0, "GIF89a")
                "webp" -> ascii(0, "RIFF") && ascii(8, "WEBP") &&
                    (ascii(12, "VP8 ") || ascii(12, "VP8L") || ascii(12, "VP8X"))
                "bmp" -> ascii(0, "BM") && header.size >= 14
                "pdf" -> (0..(header.size - 8)).any { offset ->
                    ascii(offset, "%PDF-") && (header[offset + 5].toInt() and 0xff) in 48..57 &&
                        header[offset + 6].toInt() == 46 && (header[offset + 7].toInt() and 0xff) in 48..57
                }
                in zipRequired -> at(0, 0x50, 0x4b, 0x03, 0x04) &&
                    boundedZipDirectory(file) && requiredZipEntries(file, zipRequired.getValue(extension))
                else -> {
                    val textPrefix = header.toString(Charsets.UTF_8).trimStart('\uFEFF', ' ', '\r', '\n', '\t').lowercase()
                    val obviousWebPage = textPrefix.startsWith("<!doctype html") ||
                        textPrefix.startsWith("<html") || textPrefix.startsWith("<script") ||
                        textPrefix.startsWith("<?xml")
                    !obviousWebPage && (recognizedContainer == null || recognizedContainer == mediaContainers[extension])
                }
            }
        }.getOrDefault(false)
    }

    /**
     * Refuse multi-disk/ZIP64 or excessive central directories before opening
     * ZipFile. No member entry is decompressed or executed.
     */
    private fun boundedZipDirectory(file: File): Boolean = RandomAccessFile(file, "r").use { input ->
        val length = input.length()
        if (length < 22) return@use false
        val size = minOf(length, 65557L).toInt()
        val tail = ByteArray(size)
        input.seek(length - size)
        input.readFully(tail)
        fun u8(i: Int) = tail[i].toInt() and 0xff
        fun u16(i: Int) = u8(i) or (u8(i + 1) shl 8)
        fun u32(i: Int): Long = u16(i).toLong() or (u16(i + 2).toLong() shl 16)
        for (i in (size - 22) downTo 0) {
            if (u32(i) != 0x06054b50L || i + 22 + u16(i + 20) != size) continue
            val entries = u16(i + 10)
            val centralSize = u32(i + 12)
            val centralOffset = u32(i + 16)
            val eocdOffset = length - size + i
            return@use u16(i + 4) == 0 && u16(i + 6) == 0 &&
                u16(i + 8) == entries && entries in 1..20000 &&
                centralSize in 46L..(32L * 1024 * 1024) &&
                centralOffset > 0 && centralOffset + centralSize == eocdOffset
        }
        false
    }

    private fun requiredZipEntries(file: File, names: List<String>): Boolean =
        ZipFile(file).use { zip ->
            names.all { name ->
                zip.getEntry(name)?.let { entry -> !entry.isDirectory && entry.size in 1L..(512L * 1024 * 1024) } == true
            }
        }
}
