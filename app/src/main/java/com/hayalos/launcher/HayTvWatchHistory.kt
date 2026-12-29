package com.hayalos.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal data class HayTvWatchedItem(val sourceId: String,val itemId: String,val seriesId: String,val title: String,val subtitle: String,val artwork: String,val kind: String,val positionMs: Long,val durationMs: Long,val watchedAt: Long)

/** Playback metadata only; never persist stream URLs or source credentials here. */
internal object HayTvWatchHistory {
    private fun prefs(context: Context) = context.getSharedPreferences("haytv_player",Context.MODE_PRIVATE)
    @Synchronized
    fun read(context: Context, profile: String = AdvancedPrefs.get(context).profile.name): List<HayTvWatchedItem> {
        if (profile != AdvancedPrefs.get(context).profile.name) return emptyList()
        val key = HayTvHistoryScope.historyKey(profile) ?: return emptyList()
        return runCatching {
        val a = JSONArray(prefs(context).getString(key,"[]") ?: "[]")
        (0 until a.length()).mapNotNull { i ->
            val j = a.optJSONObject(i) ?: return@mapNotNull null
            val s = j.optString("source");val id = j.optString("item");val t = j.optString("title")
            if(s.isBlank() || id.isBlank() || t.isBlank()) return@mapNotNull null
            HayTvWatchedItem(s,id,j.optString("series"),t,j.optString("subtitle"),j.optString("art"),j.optString("kind"),j.optLong("position"),j.optLong("duration"),j.optLong("time"))
        }.sortedByDescending { it.watchedAt }
        }.getOrDefault(emptyList())
    }
    private fun write(context: Context, items: List<HayTvWatchedItem>, profile: String) {
        val key = HayTvHistoryScope.historyKey(profile) ?: return
        val a = JSONArray()
        items.take(60).forEach { e -> a.put(JSONObject().put("source",e.sourceId).put("item",e.itemId).put("series",e.seriesId).put("title",e.title).put("subtitle",e.subtitle).put("art",e.artwork).put("kind",e.kind).put("position",e.positionMs).put("duration",e.durationMs).put("time",e.watchedAt)) }
        prefs(context).edit().putString(key,a.toString()).apply()
    }
    @Synchronized
    fun record(context: Context,item: IptvEntry,seriesTitle: String?,position: Long,duration: Long,
               profile: String = AdvancedPrefs.get(context).profile.name) {
        if (HayTvHistoryScope.historyKey(profile) == null || profile != AdvancedPrefs.get(context).profile.name) return
        if(item.sourceId.isBlank() || item.id.isBlank() || item.name.isBlank() || item.sourceId in setOf("external-share","haytv-recording",HAYTV_LOCAL_SAF_SOURCE) || item.kind !in setOf("movie","episode","live")) return
        val remaining=read(context, profile).filterNot { it.sourceId==item.sourceId && it.itemId==item.id }
        if(item.kind!="live" && duration>0L && position>=duration-minOf(30_000L,duration/20)) {write(context,remaining,profile);return}
        val title=if(item.kind=="episode" && !seriesTitle.isNullOrBlank() && !item.name.contains(seriesTitle,true)) "$seriesTitle • ${item.name}" else item.name
        val row=HayTvWatchedItem(item.sourceId,item.id,item.seriesId,title,item.group,item.logo.takeIf { it.startsWith("https://",true)||it.startsWith("http://",true) }.orEmpty(),item.kind,position.coerceAtLeast(0L),duration.coerceAtLeast(0L),System.currentTimeMillis())
        write(context,listOf(row)+remaining,profile)
    }
    @Synchronized
    fun clear(context: Context, profile: String = AdvancedPrefs.get(context).profile.name) {
        if (profile != AdvancedPrefs.get(context).profile.name) return
        HayTvHistoryScope.historyKey(profile)?.let { prefs(context).edit().remove(it).apply() }
    }
}
