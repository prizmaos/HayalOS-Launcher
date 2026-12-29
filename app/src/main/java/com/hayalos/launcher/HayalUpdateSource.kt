package com.hayalos.launcher

/** Separate signed-APK distribution from the private source repository.
 * Public builds never require or transmit a GitHub credential.
 */
internal enum class HayalUpdateSource(val id: String) {
    PUBLIC("prizmaos/HayalOS-Updates"),
    PRIVATE(GeminiRelease.SOURCE_ID);

    val web: String get() = "https://github.com/$id/releases"
    private val api: String get() = "https://api.github.com/repos/$id/releases"
    private val versionTag = Regex("""v[0-9]+(?:\.[0-9]+){1,3}-(?:ci|debug)\.[0-9]+""")

    fun tagUrl(tag: String): String {
        // Keep existing authenticated component/book catalogue tag support unchanged.
        if (this == PRIVATE) return GeminiRelease.tagUrl(tag)
        require(tag == "latest" || (versionTag.matches(tag) && !tag.contains("-debug.")))
        return "$api/tags/$tag"
    }

    fun isAssetApi(url: String): Boolean = Regex("""${Regex.escape(api)}/assets/[0-9]+""").matches(url)

    fun accepts(tag: String, name: String, assetUrl: String, apiUrl: String, pageUrl: String): Boolean {
        if (!versionTag.matches(tag) || (this == PUBLIC && tag.contains("-debug."))) return false
        val allowed = GeminiRelease.assetNames(tag.drop(1), listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64"))
        return name in allowed && assetUrl == "$web/download/$tag/$name" &&
            isAssetApi(apiUrl) && pageUrl == "$web/tag/$tag"
    }

    fun accepts(tag: String, assetUrl: String, apiUrl: String, pageUrl: String): Boolean =
        accepts(tag, assetUrl.substringAfterLast('/'), assetUrl, apiUrl, pageUrl)

    fun credential(privateToken: String): String = if (this == PRIVATE) privateToken else ""

    companion object {
        fun select(channel: String, hasPrivateCredential: Boolean, preferPrivateCi:Boolean=false): HayalUpdateSource {
            require(channel == "ci" || channel == "debug")
            // A saved component/book credential is not consent to switch signed production APK distribution.
            return if (channel == "debug" || (preferPrivateCi && hasPrivateCredential)) PRIVATE else PUBLIC
        }
    }
}
