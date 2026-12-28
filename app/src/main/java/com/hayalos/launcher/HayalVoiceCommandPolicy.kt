package com.hayalos.launcher

/**
 * Local Turkish voice command parser for Quick Action Palette (SA04 / SA05).
 * Only routes to allowlisted screens, browse modes, or search queries.
 * Never executes settings mutations, external actions, or owner-only routes for non-owners.
 */
internal object HayalVoiceCommandPolicy {
    sealed class Route {
        data class SettingsSearch(val query: String) : Route()
        data class Browse(val mode: String, val filterQuery: String = "") : Route()
        data class Page(val route: String) : Route()
        data class Filter(val query: String) : Route()
    }

    private data class PageAlias(val route: String, val ownerOnly: Boolean, val aliases: Set<String>)

    private val pageAliases = listOf(
        PageAlias("home", false, setOf("ana ekran", "ana sayfa", "baslangic", "home")),
        PageAlias("apps", false, setOf("uygulamalar", "tum uygulamalar", "uygulama listesi", "hayapps")),
        PageAlias("haybook", false, setOf("haybook", "kitap", "kitaplar", "kutuphane", "kitap oku", "sesli kitap")),
        PageAlias("haycast", true, setOf("haycast", "telefon kumandasi", "ekran paylas", "ekran paylasimi", "dosya gonder")),
        PageAlias("notif", true, setOf("bildirim", "bildirimler", "bildirim merkezi")),
        PageAlias("recent", true, setOf("son uygulamalar", "acik uygulamalar")),
        PageAlias("control", true, setOf("kontrol merkezi", "hizli araclar", "hizli ayarlar")),
        PageAlias("perf", true, setOf("sistem sagligi", "performans", "ram", "ag testi", "hiz testi", "ag laboratuvari")),
        PageAlias("permissions", true, setOf("izin", "izinler", "uygulama izinleri")),
        PageAlias("update", true, setOf("guncelleme", "guncellemeler", "guncelleme merkezi", "surum kontrol")),
        PageAlias("wallpaper", true, setOf("duvar kagidi", "arka plan", "galeri")),
        PageAlias("icons", true, setOf("simge studyosu", "ikon ayarlari", "simgeler", "ikonlar")),
        PageAlias("studio", true, setOf("kisisellestirme", "tema", "tema ayarlari", "gorunum", "kart ayarlari")),
        PageAlias("safe_area", true, setOf("ekran kenari", "guvenli alan", "kalibrasyon", "ekran boyutu", "ekran boyutunu ayarla")),
        PageAlias("keytest", true, setOf("kumanda testi", "tus testi", "gamepad testi")),
        PageAlias("storage_overview", true, setOf("depolama", "depolama merkezi", "disk", "hafiza", "onbellek")),
        PageAlias("modules", true, setOf("modul", "moduller", "modul merkezi")),
        PageAlias("guide", true, setOf("rehber", "kullanim rehberi", "yardim")),
        PageAlias("about", true, setOf("hakkinda", "surum bilgisi"))
    )

    private val settingsKeywords = setOf(
        "ayar", "ayari", "ayarla", "ayarlar", "ayarlari", "ayarini", "ayarlarda", "duzenle", "degistir"
    )

    private val fillerVerbs = setOf("ac", "goster", "bul", "ara", "getir", "git", "oynat", "cal", "baslat", "dinle", "izle")

    private val channelPhonetics = mapOf(
        "sov" to "show",
        "showtv" to "show tv",
        "trthaber" to "trt haber",
        "trt1" to "trt 1",
        "trt2" to "trt 2",
        "trtspor" to "trt spor",
        "trtcocuk" to "trt cocuk",
        "trtmüzik" to "trt muzik",
        "trtmuzik" to "trt muzik",
        "kanald" to "kanal d",
        "startv" to "star tv",
        "haberturk" to "haber turk",
        "ntvspor" to "ntv spor",
        "cnnturk" to "cnn turk",
        "a haber" to "ahaber",
        "beyaztv" to "beyaz tv",
        "halktv" to "halk tv",
        "nowtv" to "now tv"
    )

    private val browsePrefixes = listOf(
        "canli tv" to "live",
        "tv" to "live",
        "kanal" to "live",
        "kanali" to "live",
        "kanallari" to "live",
        "filmler" to "movie",
        "film" to "movie",
        "filmi" to "movie",
        "diziler" to "series",
        "dizi" to "series",
        "diziyi" to "series",
        "radyolar" to "radio",
        "radyo" to "radio",
        "radyoyu" to "radio",
        "istasyon" to "radio"
    )

    private fun stripTrailingFillers(normalized: String): String {
        val tokens = normalized.split(' ').filter { it.isNotBlank() }.toMutableList()
        while (tokens.isNotEmpty() && tokens.last() in fillerVerbs) {
            tokens.removeAt(tokens.lastIndex)
        }
        return tokens.joinToString(" ").trim()
    }

    private fun extractSettingsQuery(normalized: String): String? {
        val tokens = normalized.split(' ').filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null
        val mentionsSettings = tokens.any { it in settingsKeywords }
        if (!mentionsSettings) return null
        val cleaned = tokens
            .filterNot { it in settingsKeywords || it in fillerVerbs || it in setOf("icinde", "bolumunu", "ekranini", "sayfasini", "kismini") }
            .joinToString(" ")
            .trim()
        return cleaned.ifBlank { null }
    }

    private fun canonicalizeChannelText(raw: String): String {
        val base = normalizeHayVoice(raw)
        if (base.isBlank()) return ""
        val collapsed = base.replace(" ", "")
        channelPhonetics[base]?.let { return it }
        channelPhonetics[collapsed]?.let { return it }
        val replacedTokens = base.split(' ').filter { it.isNotBlank() }.joinToString(" ") { token ->
            channelPhonetics[token] ?: token
        }
        return channelPhonetics[replacedTokens] ?: channelPhonetics[replacedTokens.replace(" ", "")] ?: replacedTokens
    }

    fun parseSingle(raw: String, owner: Boolean): Route? {
        val normalized = normalizeHayVoice(raw).take(100)
        if (normalized.isBlank()) return null
        val stripped = stripTrailingFillers(normalized)
        if (stripped.isBlank()) return null

        // Exact direct alias to a safe page (e.g. "ekran boyutunu ayarla" -> safe_area or settings)
        pageAliases.firstOrNull { alias ->
            stripped in alias.aliases || normalized in alias.aliases
        }?.let { match ->
            if (!QuickPalettePolicy.safePage(match.route)) return null
            if (match.ownerOnly && !owner) return null
            return Route.Page(match.route)
        }

        // Explicit settings search phrase (SA04): always open settings search without mutating values.
        if (stripped == "ayarlar" || stripped == "ayar" || stripped == "hayalos ayarlari") {
            return if (owner) Route.Page("settings") else null
        }
        extractSettingsQuery(normalized)?.let { q ->
            if (!owner) return null
            val tokens = normalized.split(' ').filter { it.isNotBlank() }.toSet()
            val explicitSearch = "ayarlarda" in tokens || "ara" in tokens || "bul" in tokens
            // Prefer exact dedicated page only when user did not explicitly ask to search inside Settings.
            if (!explicitSearch) {
                pageAliases.firstOrNull { it.route != "home" && q in it.aliases }?.let { match ->
                    if (QuickPalettePolicy.safePage(match.route)) return Route.Page(match.route)
                }
            }
            return Route.SettingsSearch(q.take(64))
        }

        // Browse mode / channel / radio search (SA05)
        for ((prefix, mode) in browsePrefixes) {
            if (stripped == prefix) {
                return if (QuickPalettePolicy.safeBrowse(mode)) Route.Browse(mode) else null
            }
            if (stripped.startsWith("$prefix ")) {
                val remainder = stripTrailingFillers(stripped.removePrefix("$prefix ")).trim()
                return if (QuickPalettePolicy.safeBrowse(mode)) {
                    Route.Browse(mode, remainder.take(64))
                } else null
            }
        }

        // Check trailing browse word, e.g. "trt haber kanali", "slow turk radyo"
        for ((suffix, mode) in listOf(
            "kanali" to "live", "kanal" to "live",
            "radyosu" to "radio", "radyo" to "radio",
            "filmi" to "movie", "film" to "movie",
            "dizisi" to "series", "dizi" to "series"
        )) {
            if (stripped.endsWith(" $suffix")) {
                val remainder = stripped.removeSuffix(" $suffix").trim()
                if (remainder.isNotBlank() && QuickPalettePolicy.safeBrowse(mode)) {
                    return Route.Browse(mode, remainder.take(64))
                }
            }
        }

        // Partial page match if owner has permission and phrase is unambiguous.
        val pageHits = pageAliases.filter { alias ->
            (!alias.ownerOnly || owner) &&
                QuickPalettePolicy.safePage(alias.route) &&
                alias.aliases.any { it.contains(stripped) && stripped.length >= 4 }
        }
        if (pageHits.size == 1) {
            return Route.Page(pageHits.first().route)
        }

        // Fallback: filter the quick palette so user explicitly picks among matching apps/pages.
        return Route.Filter(stripped.take(64))
    }

    fun parse(alternatives: List<String>, owner: Boolean): Route? {
        val candidates = alternatives.take(5).mapNotNull { it.takeIf { s -> s.isNotBlank() } }
        if (candidates.isEmpty()) return null
        val parsed = candidates.mapNotNull { parseSingle(it, owner) }
        // Prioritize specific structured matches over generic Filter fallbacks.
        return parsed.firstOrNull { it !is Route.Filter } ?: parsed.firstOrNull()
    }

    /**
     * Turkish accent-, case-, and spacing-tolerant channel/category matching (SA05).
     * Preserves multiple hits so the UI can ask the user to choose rather than silently guessing.
     */
    fun resolveVoiceChannelMatches(query: String, candidates: List<String>, maxResults: Int = 20): List<String> {
        val cleanQuery = canonicalizeChannelText(query)
        if (cleanQuery.isBlank() || candidates.isEmpty()) return emptyList()
        val queryCompact = cleanQuery.replace(" ", "")
        val queryTokens = cleanQuery.split(' ').filter { it.isNotBlank() }

        return candidates.asSequence()
            .distinct()
            .mapNotNull { raw ->
                val norm = canonicalizeChannelText(raw)
                if (norm.isBlank()) return@mapNotNull null
                val compact = norm.replace(" ", "")
                val score = when {
                    norm == cleanQuery || compact == queryCompact -> 100
                    norm.startsWith(cleanQuery) || compact.startsWith(queryCompact) -> 85
                    queryTokens.isNotEmpty() && queryTokens.all { tok -> norm.contains(tok) || compact.contains(tok) } -> 70
                    norm.contains(cleanQuery) || compact.contains(queryCompact) -> 55
                    else -> return@mapNotNull null
                }
                raw to score
            }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first.length }.thenBy { it.first })
            .map { it.first }
            .take(maxResults.coerceIn(1, 50))
            .toList()
    }
}
