package com.hayalos.launcher

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Private per-player-session copies: bounded, never writes to the original file or follows network URIs. */
internal class HayTvSrtOffsetCache(context: Context) {
    private val app = context.applicationContext
    private val generated = mutableSetOf<File>()
    private var closed = false
    private var savedBytes = 0L

    /** Invoke only on Dispatchers.IO. Throws on a malformed, inaccessible, unsupported or oversized file. */
    fun create(original: Uri, offsetMs: Int): File {
        require(original.scheme == "content" && offsetMs != 0)
        val bytes = app.contentResolver.openInputStream(original)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count == 0 || out.size() > HayTvSrtOffsetPolicy.MAX_BYTES - count) error("Subtitle size limit")
                out.write(buffer, 0, count)
            }
            out.toByteArray()
        } ?: error("Subtitle unavailable")
        val text = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
        val shifted = HayTvSrtOffsetPolicy.shift(text, offsetMs)?.toByteArray(Charsets.UTF_8)
            ?: error("Unsupported SRT")
        require(shifted.size <= HayTvSrtOffsetPolicy.MAX_BYTES)
        return synchronized(this) {
            check(!closed && generated.size < 48 && savedBytes + shifted.size <= 24L * 1024 * 1024)
            val file = File.createTempFile("haytv-subtitle-", ".srt", app.cacheDir)
            try {
                file.writeBytes(shifted)
                generated.add(file)
                savedBytes += shifted.size
                file
            } catch (e: Exception) {
                file.delete()
                throw e
            }
        }
    }

    @Synchronized fun discard(file: File) {
        if (file in generated) {
            val length = file.length()
            if (!file.exists() || file.delete()) {
                generated.remove(file)
                savedBytes = (savedBytes - length).coerceAtLeast(0)
            }
        }
    }

    /** A bounded set of temporary copies remains until the player session is disposed. */
    fun close() {
        val files = synchronized(this) { closed = true; generated.toList().also { generated.clear(); savedBytes = 0 } }
        files.forEach { it.delete() }
    }
}
