package com.hayalos.launcher

import org.json.JSONArray
import org.json.JSONObject

/** Newest first, bounded, exact prior states; malformed existing history is never overwritten. */
internal object ThemeAppearanceRevisionHistory {
    const val LIMIT=5
    private const val MAX_CHARS=1_000_000
    data class Revision(val timestamp:Long,val undo:ThemeAppearanceChangePolicy.Undo)
    fun push(previous:List<Revision>,next:Revision):List<Revision>? {
        if(next.timestamp<0L||!ThemeAppearanceChangePolicy.validUndo(next.undo)||
            previous.any{it.undo.themeId!=next.undo.themeId||it.timestamp<0L||!ThemeAppearanceChangePolicy.validUndo(it.undo)})return null
        return (listOf(next)+previous).take(LIMIT)
    }
    fun pop(previous:List<Revision>,expected:ThemeAppearanceChangePolicy.Undo):List<Revision>? =
        if(previous.firstOrNull()?.undo==expected)previous.drop(1)else null
    fun encode(history:List<Revision>,themeId:String):String?{
        if(history.size>LIMIT||history.any{it.timestamp<0||it.undo.themeId!=themeId})return null
        val rows=JSONArray()
        history.forEach{revision->
            val raw=ThemeAppearanceUndoCodec.encode(revision.undo)?:return null
            rows.put(JSONObject().put("at",revision.timestamp).put("undo",raw))
        }
        return JSONObject().put("version",1).put("theme",themeId).put("entries",rows).toString().takeIf{it.length<=MAX_CHARS}
    }
    fun decode(raw:String,themeId:String):List<Revision>?=runCatching{
        require(raw.length<=MAX_CHARS)
        val root=JSONObject(raw)
        require(root.length()==3&&root.get("theme")==themeId&&root.get("version")==1)
        val rows=root.getJSONArray("entries")
        require(rows.length()<=LIMIT)
        (0 until rows.length()).map{i->
            val row=rows.getJSONObject(i)
            require(row.length()==2)
            val timestamp=row.get("at")
            require(timestamp is Long||timestamp is Int)
            val at=(timestamp as Number).toLong()
            require(at>=0)
            val undo=ThemeAppearanceUndoCodec.decode(row.getString("undo"),themeId)?:error("bad appearance revision")
            Revision(at,undo)
        }
    }.getOrNull()
}
