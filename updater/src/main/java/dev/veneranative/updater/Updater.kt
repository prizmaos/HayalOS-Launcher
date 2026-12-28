package dev.veneranative.updater

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

data class UpdaterStrings(
    val channelName: String,
    val channelDescription: String,
    val downloadTitle: String,
    val progressFormat: String
)

data class UpdaterConfig(
    val owner: String,
    val repository: String,
    val fileProviderAuthority: String,
    val scope: String,
    val strings: UpdaterStrings
)

sealed class InstallResult {
    data object Launched : InstallResult()
    data class Failure(val message: String) : InstallResult()
}

class UpdaterFileProvider : FileProvider()

class Updater private constructor(
    private val context: Context,
    private val config: UpdaterConfig
) {
    fun install(apk: File): InstallResult {
        if (!apk.isFile) {
            return InstallResult.Failure("APK dosyası bulunamadı.")
        }
        return try {
            val uri = FileProvider.getUriForFile(context, config.fileProviderAuthority, apk)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallResult.Launched
        } catch (error: Exception) {
            InstallResult.Failure(error.message ?: error.javaClass.simpleName)
        }
    }

    companion object {
        fun create(context: Context, config: UpdaterConfig): Updater =
            Updater(context.applicationContext, config)
    }
}
