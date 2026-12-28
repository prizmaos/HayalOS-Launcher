package com.hayalos.launcher

import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.security.MessageDigest

internal object WallpaperRemotePolicy {
    const val MAX_BYTES = 16L * 1024L * 1024L
    const val MAX_REDIRECTS = 3
    fun approved(raw: String): URI? = runCatching {
        require(raw.length in 1..4096)
        val uri = URI(raw)
        require(uri.scheme.equals("https", true) &&
            uri.host.equals("upload.wikimedia.org", true) &&
            uri.userInfo == null && (uri.port == -1 || uri.port == 443) &&
            uri.fragment == null && !uri.path.isNullOrBlank() &&
            uri.path.startsWith("/") && !uri.path.contains('\\') &&
            uri.path.split('/').none { it == ".." || it == "." })
        uri
    }.getOrNull()
    fun redirect(from: URI, location: String): URI? = runCatching {
        approved(from.resolve(location).toString())
    }.getOrNull()
    fun cacheKey(raw: String): String = MessageDigest.getInstance("SHA-256")
        .digest(raw.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }
    fun validDimensions(width: Int, height: Int): Boolean =
        width in 1..32768 && height in 1..32768 && width.toLong() * height <= 100_000_000L
    fun copyBounded(input: InputStream, output: OutputStream, limit: Long = MAX_BYTES): Long {
        require(limit in 1..MAX_BYTES)
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), limit - total + 1).toInt())
            if (read < 0) break
            if (read == 0) {
                val one = input.read()
                if (one < 0) break
                require(total < limit) { "Wallpaper exceeds size limit" }
                output.write(one)
                total++
            } else {
                require(total + read <= limit) { "Wallpaper exceeds size limit" }
                output.write(buffer, 0, read)
                total += read
            }
        }
        require(total > 0L) { "Empty wallpaper" }
        return total
    }
}
