package com.hayalos.launcher

import android.content.Context

internal enum class SettingsViewMode(val label: String) {
    BASIC("Temel"),
    ADVANCED("Gelişmiş")
}

internal data class IndexedSettingRow(
    val tabId: Int,
    val tabLabel: String,
    val title: String,
    val desc: String,
    val value: String,
    val onClick: () -> Unit
)

/** Pins contain only a digest of a real catalog identity; no values, URLs or user text. */
internal object SettingsPinPolicy {
    const val LIMIT = 24
    private val valid = Regex("[a-f0-9]{64}")

    fun key(tab: Int, title: String): String? {
        if (tab <= 0 || title.isBlank() || title.length > 250) return null
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(("$tab\u0000$title").toByteArray(Charsets.UTF_8))
        return buildString(64) {
            val hex = "0123456789abcdef"
            digest.forEach { b ->
                val n = b.toInt() and 0xff
                append(hex[n ushr 4]); append(hex[n and 15])
            }
        }
    }

    fun decode(value: String): List<String> =
        value.split(',').filter { valid.matches(it) }.distinct().take(LIMIT)

    fun toggle(existing: List<String>, key: String): List<String> {
        val clean = decode(existing.joinToString(","))
        if (!valid.matches(key)) return clean
        if (key in clean) return clean.filterNot { it == key }
        return if (clean.size < LIMIT) clean + key else clean
    }

    fun resolve(rows: List<IndexedSettingRow>, pinned: List<String>): List<Pair<String,IndexedSettingRow>> {
        val byKey = rows.mapNotNull { row -> key(row.tabId,row.title)?.let { it to row } }.groupBy({it.first},{it.second})
        return decode(pinned.joinToString(",")).mapNotNull { id ->
            byKey[id]?.singleOrNull()?.let { id to it }
        }
    }
}

internal object SettingsCenterStore {
    private const val PREFS = "hayalos_settings_center"
    private const val KEY_MODE = "view_mode"
    private const val KEY_FAVORITES = "favorites"
    private const val KEY_RECENTS = "recent_tabs"
    private const val KEY_PINS = "pinned_rows_v1"
    private const val KEY_RECENT_ROWS = "recent_rows_v1"
    private const val KEY_RECENT_ROWS_ENABLED = "recent_rows_enabled_v1"
    private const val MAX_RECENTS = 6
    private fun owner(context:Context)=AdvancedPrefs.get(context).profile==HayalProfile.MAIN

    fun viewMode(context: Context): SettingsViewMode {
        if(!owner(context))return SettingsViewMode.BASIC
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_MODE, SettingsViewMode.ADVANCED.name)
        return runCatching { SettingsViewMode.valueOf(raw.orEmpty()) }.getOrDefault(SettingsViewMode.ADVANCED)
    }

    fun setViewMode(context: Context, mode: SettingsViewMode) {
        if(!owner(context))return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_MODE, mode.name).apply()
    }

    fun favoriteTabs(context: Context): Set<Int> =
        if(!owner(context))emptySet() else context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_FAVORITES, emptySet()).orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()

    fun toggleFavoriteTab(context: Context, tabId: Int): Set<Int> {
        if(!owner(context))return emptySet()
        val next = favoriteTabs(context).toMutableSet()
        if (!next.add(tabId)) next.remove(tabId)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet(KEY_FAVORITES, next.map { it.toString() }.toSet()).apply()
        return next
    }

    fun recentTabs(context: Context): List<Int> {
        if(!owner(context))return emptyList()
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_RECENTS, "").orEmpty()
        return raw.split(',').mapNotNull { it.toIntOrNull() }.distinct().take(MAX_RECENTS)
    }

    fun recordRecentTab(context: Context, tabId: Int): List<Int> {
        if(!owner(context))return emptyList()
        val updated = (listOf(tabId) + recentTabs(context).filter { it != tabId }).take(MAX_RECENTS)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_RECENTS, updated.joinToString(",")).apply()
        return updated
    }

    fun pinnedRows(context: Context): List<String> =
        if(!owner(context))emptyList() else SettingsPinPolicy.decode(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PINS, "").orEmpty())

    fun setPinnedRows(context: Context, keys: List<String>): List<String> {
        if(!owner(context))return emptyList()
        val safe = SettingsPinPolicy.decode(keys.joinToString(","))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_PINS, safe.joinToString(",")).apply()
        return safe
    }

    fun rowHistoryEnabled(context: Context): Boolean =
        owner(context) && context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_RECENT_ROWS_ENABLED, false)

    fun setRowHistoryEnabled(context: Context, enabled: Boolean) {
        if(!owner(context))return
        val edit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_RECENT_ROWS_ENABLED, enabled)
        if (!enabled) edit.remove(KEY_RECENT_ROWS)
        edit.apply()
    }

    fun recentRows(context: Context): List<String> = if (!rowHistoryEnabled(context)) emptyList() else
        SettingsRecentPolicy.decode(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_RECENT_ROWS, "").orEmpty())

    fun recordRecentRow(context: Context, key: String): List<String> {
        if(!owner(context))return emptyList()
        val next = SettingsRecentPolicy.record(recentRows(context), key, rowHistoryEnabled(context))
        if (rowHistoryEnabled(context)) context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_RECENT_ROWS, next.joinToString(",")).apply()
        return next
    }

    fun clearRecentRows(context: Context) {
        if(!owner(context))return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_RECENT_ROWS).apply()
    }

    fun pushRecentList(existing: List<Int>, tabId: Int, limit: Int = MAX_RECENTS): List<Int> =
        (listOf(tabId) + existing.filter { it != tabId }).take(limit)

    fun filterRows(
        rows: List<IndexedSettingRow>,
        query: String,
        mode: SettingsViewMode
    ): List<IndexedSettingRow> {
        val q = query.trim()
        val scoped = if (q.isNotEmpty() || mode == SettingsViewMode.ADVANCED) rows else rows.filter { row ->
            !isAdvancedOnlyRow(row.title)
        }
        if (q.isEmpty()) return scoped
        val normQuery = foldForSearch(q)
        if (normQuery.isBlank()) return emptyList()
        val terms = normQuery.split(' ').distinct()
        return scoped.mapNotNull { row ->
            val title = foldForSearch(row.title)
            val category = foldForSearch(row.tabLabel)
            val description = foldForSearch(row.desc)
            val value = foldForSearch(row.value)
            if (!terms.all { title.contains(it) || category.contains(it) || description.contains(it) || value.contains(it) }) {
                return@mapNotNull null
            }
            val rank = when {
                title == normQuery -> 0
                title.startsWith(normQuery) -> 1
                title.contains(normQuery) -> 2
                terms.all { title.contains(it) } -> 3
                terms.all { title.contains(it) || category.contains(it) } -> 4
                terms.all { title.contains(it) || category.contains(it) || description.contains(it) } -> 5
                else -> 6
            }
            rank to row
        }.sortedBy { it.first }.map { it.second }
    }

    private val combiningMarks = Regex("\\p{M}+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")
    private fun foldForSearch(text: String): String =
        java.text.Normalizer.normalize(
            text.lowercase(java.util.Locale.ROOT).replace('ı', 'i'),
            java.text.Normalizer.Form.NFD
        ).replace(combiningMarks, "").replace(separators, " ").trim()

    fun isAdvancedOnlyRow(title: String): Boolean {
        val lower = title.lowercase()
        return listOf(
            "geliştirici",
            "çökme ve tanılama",
            "performance lab",
            "yenileme aralığı",
            "hesap eşitleme",
            "yazdırma",
            "veri kullanımı",
            "şeffaflığı",
            "yoğunluğu",
            "kenarlığı",
            "iç boşluğu",
            "köşe yuvarlaklığı",
            "tuş eşleme",
            "tuş test"
        ).any { lower.contains(it) }
    }
}


/** A view-only subdivision of the existing catalog; no rows are duplicated or lost. */
internal data class SettingsAreaScope(val id: String, val label: String)
internal object SettingsAppearanceScopes {
    const val ALL = "all"
    fun options(tab: Int): List<SettingsAreaScope> = when (tab) {
        HayalSettingsCatalog.TAB_TOP_MENU_ICONS -> listOf(
            SettingsAreaScope(ALL, "Tümü"), SettingsAreaScope("visibility", "Düğme görünürlüğü"),
            SettingsAreaScope("frame", "Üst menü çerçevesi")
        ) + HayalSettingsCatalog.topIconLabels.map { SettingsAreaScope(it.first, it.second) }
        HayalSettingsCatalog.TAB_SHELVES_CARDS -> listOf(
            SettingsAreaScope(ALL, "Tümü"), SettingsAreaScope("sections", "Bölümler ve boyutlar"),
            SettingsAreaScope("order", "Raf sıralaması")
        ) + HayalSettingsCatalog.shelfLabels.filterNot { it.first == "widgets" }.map { SettingsAreaScope(it.first, it.second) }
        else -> emptyList()
    }

    fun matches(tab: Int, scope: String, title: String): Boolean {
        if (scope == ALL) return true
        return when (tab) {
            HayalSettingsCatalog.TAB_TOP_MENU_ICONS -> when (scope) {
                "visibility" -> title.startsWith("Üst gezinme:") || title.startsWith("Üst durum:")
                "frame" -> title.startsWith("Üst menü ")
                else -> HayalSettingsCatalog.topIconLabels.firstOrNull { it.first == scope }
                    ?.let { title.startsWith(it.second + " ikonu • ") } ?: false
            }
            HayalSettingsCatalog.TAB_SHELVES_CARDS -> when (scope) {
                "sections" -> title.startsWith("Bölüm görünürlüğü:") || title.startsWith("Bölüm boyutu:")
                "order" -> title.startsWith("Raf sırası:")
                else -> HayalSettingsCatalog.shelfLabels.firstOrNull { it.first == scope }
                    ?.let { title.startsWith(it.second + " • ") } ?: false
            }
            else -> true
        }
    }

    /** Detailed per-component controls use the same real catalog as SettingsPage. */
    fun editorTab(title: String): Int {
        val field = title.substringAfter(" • ", title).lowercase(java.util.Locale.forLanguageTag("tr-TR"))
        return when {
            title.startsWith("Üst gezinme:") || title.startsWith("Üst durum:") -> 5
            field.contains("konumu") -> 2
            field.contains("renk") || field.contains("rengi") -> 3
            field.contains("gölge") || field.contains("parlama") -> 8
            field.contains("çerçeve") && !field.contains("zemini") || field.contains("köşe") ||
                (field.contains("şekil") || field.contains("şekli")) || field.contains("halka") -> 7
            field.contains("zemin") || field.contains("saydamlığı") || field.contains("karartma") ||
                field.contains("geçiş stili") -> 4
            field.contains("yazı") || field.contains("etiket") || field.contains("sadece simge") -> 6
            field.contains("ikon") || field == "stil" || field.contains("kategori noktaları") -> 5
            field.contains("boyut") || field.contains("genişli") || field.contains("yüksekli") || field.contains("ölçeği") ||
                field.contains("boşluğu") || field.contains("sayısı") || field.contains("iç payı") -> 1
            else -> 0
        }
    }
}

internal class SettingsUndoEntry(val label: String, val undo: () -> Unit)

internal class SettingsUndoStack(private val maxEntries: Int = 10) {
    private val entries = ArrayDeque<SettingsUndoEntry>()

    fun push(label: String, undo: () -> Unit) {
        entries.addLast(SettingsUndoEntry(label, undo))
        while (entries.size > maxEntries) entries.removeFirst()
    }

    fun popAndUndo(): String? {
        val entry = entries.removeLastOrNull() ?: return null
        entry.undo()
        return entry.label
    }

    fun clear() { entries.clear() }

    fun peekLabel(): String? = entries.lastOrNull()?.label
    val size: Int get() = entries.size
}
