package com.hayalos.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import com.hayalos.launcher.HayTvWatchCollectionPolicy.Collection

internal object HayTvWatchCollections {
    private fun prefs(context: Context) = context.getSharedPreferences("haytv_watch_collections_local_v1", Context.MODE_PRIVATE)
    fun allowed(context: Context) = canManageHayTvSources(context)

    @Synchronized fun read(context: Context): List<Collection>? {
        if (!allowed(context)) return null
        return runCatching {
            val raw = prefs(context).getString("collections", "[]") ?: "[]"
            require(raw.length <= 150_000)
            val json = JSONArray(raw)
            require(json.length() <= HayTvWatchCollectionPolicy.MAX_COLLECTIONS)
            val result = (0 until json.length()).map { i ->
                val row = json.getJSONObject(i)
                require(row.keys().asSequence().toSet() == setOf("id","name","items"))
                val items = row.getJSONArray("items")
                require(items.length() <= HayTvWatchCollectionPolicy.MAX_ITEMS)
                Collection(row.get("id") as String, row.get("name") as String,
                    (0 until items.length()).map { items.get(it) as String })
            }
            require(HayTvWatchCollectionPolicy.valid(result))
            result
        }.getOrNull()
    }
    @Synchronized fun create(context: Context, collection: Collection): Boolean {
        val current = read(context) ?: return false
        return write(context, current + collection)
    }
    @Synchronized fun replace(context: Context, expected: Collection, replacement: Collection?): Boolean {
        val current = read(context) ?: return false
        if (expected !in current) return false
        if (replacement != null && expected.id != replacement.id) return false
        return write(context, current.mapNotNull { if (it == expected) replacement else it })
    }
    private fun write(context: Context, collections: List<Collection>): Boolean {
        if (!allowed(context) || !HayTvWatchCollectionPolicy.valid(collections)) return false
        return runCatching {
            val json = JSONArray().apply { collections.forEach { c ->
                put(JSONObject().put("id", c.id).put("name", c.name).put("items",JSONArray(c.items)))
            } }
            prefs(context).edit().putString("collections",json.toString()).commit()
        }.getOrDefault(false)
    }

    /** Only current catalog entries of still approved sources are eligible. No stream URL is persisted. */
    data class Candidate(val key: String, val entry: IptvEntry, val sourceName: String)
    private fun approvedSources(context: Context, sources: List<IptvSource>): Map<String,IptvSource> {
        if (!allowed(context)) return emptyMap()
        val builtin = (HAYALOS_BUILTIN_IPTV_SOURCES + HAYALOS_OPEN_FILMS).associateBy { it.id }
        val saved = IptvVault.load(context).associateBy { it.id }
        return sources.filter { source ->
            val known = builtin[source.id]
            if (known != null) known == source && HayTvSourceConsent.builtInAllowed(context,known)
            else saved[source.id] == source
        }.associateBy { it.id }
    }
    private fun locked(context: Context) = context.getSharedPreferences("haytv_player",Context.MODE_PRIVATE)
        .getStringSet("locked_channels",emptySet()).orEmpty().toSet()
    private fun candidate(entry: IptvEntry, approved: Map<String,IptvSource>, locks: Set<String>): Candidate? {
        val source = approved[entry.sourceId] ?: return null
        if ("${entry.sourceId}|${entry.id}" in locks) return null
        val key = HayTvWatchCollectionPolicy.contentKey(source.id,source.type,source.address,source.username,entry.kind,entry.id) ?: return null
        if (entry.kind != "series" && entry.streamUrl.isBlank() && source.type !in setOf("stremio","stalker")) return null
        return Candidate(key,entry,source.name)
    }

    fun candidates(context: Context, entries: List<IptvEntry>, sources: List<IptvSource>): List<Candidate> {
        val approved = approvedSources(context,sources)
        val locks = locked(context)
        return entries.asSequence().filter { it.kind in setOf("movie","series","episode") }
            .take(HayTvWatchCollectionPolicy.MAX_CATALOG).mapNotNull { candidate(it,approved,locks) }
            .distinctBy { it.key }.toList()
    }
    fun resolveFresh(context: Context, expected: Candidate, entries: List<IptvEntry>, sources: List<IptvSource>): IptvEntry? {
        if (!allowed(context)) return null
        val source = approvedSources(context,sources)
        val current = entries.firstOrNull { it.sourceId == expected.entry.sourceId && it.id == expected.entry.id && it.kind == expected.entry.kind } ?: return null
        val checked = candidate(current,source,locked(context)) ?: return null
        return current.takeIf { checked.key == expected.key }
    }
}
