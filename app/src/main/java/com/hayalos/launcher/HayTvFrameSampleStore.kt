package com.hayalos.launcher

import android.content.Context

/** Opt-in only. One recent video timing per source; no media identity, title, URL or transmitted data. */
internal class HayTvFrameSampleStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("haytv_frame_metrics_v1", Context.MODE_PRIVATE)
    private fun owner() = AdvancedPrefs.get(app).profile == HayalProfile.MAIN
    private fun key(source: IptvSource) = HayTvSourceProbeHistory.key(source.id, source.type, source.address)

    fun enabled(): Boolean = owner() && prefs.getBoolean(ENABLED, false)

    fun setEnabled(value: Boolean) = synchronized(lock) {
        if (!owner()) return@synchronized
        if (value) prefs.edit().putBoolean(ENABLED, true).apply()
        else prefs.edit().clear().putBoolean(ENABLED, false).apply()
    }

    fun read(source: IptvSource, now: Long = System.currentTimeMillis()): HayTvFrameSample? = synchronized(lock) {
        if (!enabled()) return@synchronized null
        HayTvFrameSample.decode(runCatching { prefs.getString(key(source), null) }.getOrNull(), now)
    }

    fun record(source: IptvSource, sample: HayTvFrameSample) = synchronized(lock) {
        val now = System.currentTimeMillis()
        if (!enabled() || !sample.valid(now)) return@synchronized
        val selected = key(source)
        val records = prefs.all.asSequence().filter { it.key != ENABLED && it.key != selected }
            .mapNotNull { (key, value) -> HayTvFrameSample.decode(value as? String, now)?.let { key to it } }
            .sortedByDescending { it.second.checkedAt }.take(HayTvSourceProbeHistory.MAX_SOURCES - 1)
        val edit = prefs.edit().clear().putBoolean(ENABLED, true)
        records.forEach { (key, entry) -> edit.putString(key, entry.encode()) }
        edit.putString(selected, sample.encode()).apply()
    }

    fun clear(source: IptvSource) = synchronized(lock) {
        if (owner()) prefs.edit().remove(key(source)).apply()
    }

    private companion object {
        const val ENABLED = "enabled"
        val lock = Any()
    }
}
