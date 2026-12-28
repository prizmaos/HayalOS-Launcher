package com.hayalos.launcher

import android.content.Context

/** Separate from source vault and backups; only owner-initiated TCP diagnostics persist. */
internal class HayTvSourceProbeHistoryStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("haytv_source_probe_history_v1", Context.MODE_PRIVATE)

    private fun owner() = AdvancedPrefs.get(app).profile == HayalProfile.MAIN
    private fun key(source: IptvSource) = HayTvSourceProbeHistory.key(source.id, source.type, source.address)

    fun read(source: IptvSource, now: Long = System.currentTimeMillis()): List<SourceProbeCheck> = synchronized(lock) {
        if (!owner()) return@synchronized emptyList()
        val key = key(source)
        val raw = runCatching { prefs.getString(key, null) }.getOrNull() ?: return@synchronized emptyList()
        HayTvSourceProbeHistory.decode(raw, now)
    }

    fun record(source: IptvSource, row: SourceProbeCheck): List<SourceProbeCheck> = synchronized(lock) {
        val now = System.currentTimeMillis()
        if (!owner()) return@synchronized emptyList()
        val key = key(source)
        val rows = HayTvSourceProbeHistory.normalize(listOf(row) + read(source, now), now)
        val others = prefs.all.asSequence().filter { it.key != key }.mapNotNull { (k, v) ->
            val records = (v as? String)?.let { HayTvSourceProbeHistory.decode(it, now) }.orEmpty()
            if (records.isEmpty()) null else k to records
        }.sortedByDescending { it.second.first().checkedAt }.take(HayTvSourceProbeHistory.MAX_SOURCES - 1).toMap()
        // One bounded atomic update; expired and oldest histories are removed.
        val edit = prefs.edit().clear()
        others.forEach { (k, records) -> edit.putString(k, HayTvSourceProbeHistory.encode(records)) }
        if (rows.isNotEmpty()) edit.putString(key, HayTvSourceProbeHistory.encode(rows))
        edit.apply()
        rows
    }

    fun clear(source: IptvSource) = synchronized(lock) {
        if (owner()) prefs.edit().remove(key(source)).apply()
    }

    private companion object { val lock = Any() }
}
