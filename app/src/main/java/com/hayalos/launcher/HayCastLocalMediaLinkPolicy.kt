package com.hayalos.launcher

import java.net.URI
import java.util.Locale

/** Private IPv4 literal links only; no DNS, scanning, credentials or page scraping. */
internal object HayCastLocalMediaLinkPolicy {
    private fun ipv4(host: String): List<Int>? {
        val parts = host.split('.')
        if (parts.size != 4 || parts.any { !it.matches(Regex("0|[1-9][0-9]{0,2}")) }) return null
        return parts.map { it.toIntOrNull()?.takeIf { n -> n in 0..255 } ?: return null }
    }
    private fun privateAddress(parts: List<Int>): Boolean =
        parts[0] == 10 || parts[0] == 172 && parts[1] in 16..31 || parts[0] == 192 && parts[1] == 168

    fun isPrivateLiteral(raw: String): Boolean = runCatching {
        val host = URI(raw).host ?: return@runCatching false
        ipv4(host)?.let(::privateAddress) == true
    }.getOrDefault(false)

    fun approvedLink(raw: String, tvAddress: String): String? = runCatching {
        if (raw.length !in 9..4096 || raw.any { it.isISOControl() }) return@runCatching null
        val uri = URI(raw)
        val host = ipv4(uri.host ?: return@runCatching null) ?: return@runCatching null
        val tv = ipv4(tvAddress) ?: return@runCatching null
        if (!privateAddress(host) || !privateAddress(tv) || host.take(3) != tv.take(3) ||
            host[3] !in 1..254 || host == tv || uri.scheme?.lowercase(Locale.ROOT) !in setOf("http", "https") ||
            uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null ||
            uri.port != -1 && uri.port !in 1..65535) return@runCatching null
        val ext = uri.path.orEmpty().substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext !in setOf("mp4","m4v","mkv","webm","mov","ts","mpeg","mpg","avi","mp3","m4a","aac","ogg","opus","wav","flac")) return@runCatching null
        uri.toASCIIString()
    }.getOrNull()
}
