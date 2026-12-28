package com.hayalos.launcher

/** Local, opt-in setting navigation history. No setting values, timestamps, queries or raw titles. */
internal object SettingsRecentPolicy {
    const val LIMIT = 12
    fun decode(raw: String): List<String> = SettingsPinPolicy.decode(raw).take(LIMIT)

    fun record(existing: List<String>, key: String, enabled: Boolean): List<String> {
        if (!enabled) return emptyList()
        val clean = decode(existing.joinToString(","))
        if (SettingsPinPolicy.decode(key) != listOf(key)) return clean
        return (listOf(key) + clean.filterNot { it == key }).take(LIMIT)
    }

    fun resolve(rows: List<IndexedSettingRow>, recent: List<String>): List<Pair<String, IndexedSettingRow>> =
        SettingsPinPolicy.resolve(rows, decode(recent.joinToString(",")))
}
