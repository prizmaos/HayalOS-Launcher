package com.hayalos.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import com.hayalos.launcher.HayTvSceneBookmarkPolicy.Bookmark

/** Owner-only private preferences, intentionally not part of source/remote export. */
internal object HayTvSceneBookmarkStore {
    private const val KEY = "marks"
    private fun prefs(c: Context) = c.getSharedPreferences("haytv_scene_bookmarks_local_v1", Context.MODE_PRIVATE)
    fun allowed(c: Context) = HayalSections.enabled(c, "player") && AdvancedPrefs.get(c).profile == HayalProfile.MAIN

    private fun parse(o: JSONObject): Bookmark {
        require(o.keys().asSequence().toSet() == setOf("key", "positionMs", "durationMs", "note"))
        fun number(field: String): Long = when (val n = o.get(field)) {
            is Int -> n.toLong()
            is Long -> n
            else -> error("Invalid number")
        }
        return Bookmark(o.get("key") as String, number("positionMs"), number("durationMs"), o.get("note") as String)
            .also { require(it.valid()) }
    }
    /** A null result means inaccessible or corrupt. Don't silently replace it. */
    @Synchronized private fun read(c: Context): List<Bookmark>? {
        if (!allowed(c)) return null
        return runCatching {
            val raw = prefs(c).getString(KEY, "[]") ?: "[]"
            require(raw.length <= 100_000)
            val array = JSONArray(raw)
            require(array.length() <= HayTvSceneBookmarkPolicy.MAX_TOTAL)
            val marks = (0 until array.length()).map { parse(array.getJSONObject(it)) }
            require(marks.indices.all { i -> HayTvSceneBookmarkPolicy.canAdd(marks.take(i), marks[i]) })
            marks
        }.getOrNull()
    }

    @Synchronized fun forContent(c: Context, mediaKey: String): List<Bookmark>? =
        read(c)?.filter { it.mediaKey == mediaKey }?.sortedBy { it.positionMs }

    @Synchronized fun add(c: Context, mark: Bookmark): Boolean {
        val marks = read(c) ?: return false
        if (!HayTvSceneBookmarkPolicy.canAdd(marks, mark)) return false
        return write(c, marks + mark)
    }

    /** One reviewed batch transaction. Other media marks and original notes remain untouched. */
    @Synchronized fun addBatch(c:Context,expected:List<Bookmark>,additions:List<Bookmark>,current:HayTvSceneBookmarkPolicy.Playback):Boolean{
        if(!allowed(c)||!current.valid()||additions.isEmpty()||additions.size>HayTvSceneBookmarkPolicy.MAX_PER_CONTENT)return false
        val stored=read(c)?:return false
        if(stored.filter{it.mediaKey==current.scope.mediaKey}.sortedBy{it.positionMs}!=expected)return false
        val next=stored.toMutableList()
        for(mark in additions){
            if(!HayTvSceneBookmarkPolicy.canJump(mark,current)||!HayTvSceneBookmarkPolicy.canAdd(next,mark))return false
            next.add(mark)
        }
        return allowed(c)&&write(c,next)&&read(c)==next
    }

    @Synchronized fun remove(c: Context, expected: Bookmark): Boolean {
        val marks = read(c) ?: return false
        if (!(expected in marks)) return false
        return write(c, marks.filterNot { it == expected })
    }

    private fun write(c: Context, marks: List<Bookmark>): Boolean {
        if (!allowed(c)) return false
        val array = JSONArray().apply {
            marks.forEach { mark ->
                put(JSONObject().put("key", mark.mediaKey).put("positionMs", mark.positionMs)
                    .put("durationMs", mark.durationMs).put("note", mark.note))
            }
        }
        return runCatching { prefs(c).edit().putString(KEY, array.toString()).commit() }.getOrDefault(false)
    }
}
