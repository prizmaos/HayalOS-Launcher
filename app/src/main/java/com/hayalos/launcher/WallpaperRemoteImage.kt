package com.hayalos.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.net.HttpURLConnection

/** Downloads only the public media host used by the existing Commons catalog. */
internal object WallpaperRemoteImage {
    private fun decode(file: File): Bitmap? {
        if (!file.isFile || file.length() !in 1..WallpaperRemotePolicy.MAX_BYTES) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (!WallpaperRemotePolicy.validDimensions(bounds.outWidth, bounds.outHeight)) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = AmbientGalleryPolicy.sampleSize(bounds.outWidth, bounds.outHeight, 1920)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeFile(file.path, options)
    }
    private fun download(raw: String, target: File) {
        var uri = WallpaperRemotePolicy.approved(raw) ?: error("Unapproved wallpaper URL")
        repeat(WallpaperRemotePolicy.MAX_REDIRECTS + 1) { n ->
            val connection = uri.toURL().openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 12000
                connection.readTimeout = 15000
                connection.instanceFollowRedirects = false
                val code = connection.responseCode
                if (code in 300..399) {
                    require(n < WallpaperRemotePolicy.MAX_REDIRECTS)
                    uri = WallpaperRemotePolicy.redirect(uri, connection.getHeaderField("Location").orEmpty())
                        ?: error("Unexpected wallpaper redirect")
                } else {
                    require(code in 200..299)
                    require(connection.contentLengthLong <= WallpaperRemotePolicy.MAX_BYTES)
                    connection.inputStream.use { input ->
                        target.outputStream().use { output -> WallpaperRemotePolicy.copyBounded(input, output) }
                    }
                    return
                }
            } finally { connection.disconnect() }
        }
        error("Too many redirects")
    }

    fun preview(context: Context, raw: String): Bitmap? = runCatching {
        if (WallpaperRemotePolicy.approved(raw) == null) return null
        val cached = File(File(context.filesDir, "wallpaper_cache"), WallpaperRemotePolicy.cacheKey(raw) + ".img")
        decode(cached)?.let { return it }
        val temp = File.createTempFile("wallpaper-preview-", ".part", context.cacheDir)
        try { download(raw, temp); decode(temp) }
        finally { temp.delete() }
    }.getOrNull()

    fun save(context: Context, raw: String): File? = runCatching {
        if (WallpaperRemotePolicy.approved(raw) == null) return null
        val dir = File(context.filesDir, "wallpaper_cache").apply { mkdirs() }
        val target = File(dir, WallpaperRemotePolicy.cacheKey(raw) + ".img")
        decode(target)?.let { it.recycle(); return target }
        val temp = File.createTempFile("wallpaper-", ".part", dir)
        try {
            download(raw, temp)
            val image = decode(temp) ?: return null
            image.recycle()
            // Use same-directory atomic publication; a failed download never touches the target.
            java.nio.file.Files.move(temp.toPath(), target.toPath(),
                java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            target
        } finally { temp.delete() }
    }.getOrNull()
}
