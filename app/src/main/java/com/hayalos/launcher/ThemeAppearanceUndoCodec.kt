package com.hayalos.launcher

import org.json.JSONArray
import org.json.JSONObject

/** Stored beside appearance data in the same preferences transaction. No media or credentials. */
internal object ThemeAppearanceUndoCodec {
    private const val MAX_CHARS=512_000

    fun encode(undo:ThemeAppearanceChangePolicy.Undo):String?{
        if(!ThemeAppearanceChangePolicy.validUndo(undo))return null
        val rows=JSONArray()
        undo.fields.forEach{field->
            rows.put(JSONObject().put("key",field.key).put("target",field.target)
                .put("value",field.before.value ?: JSONObject.NULL)
                .put("marker",field.before.marker ?: JSONObject.NULL))
        }
        return JSONObject().put("version",1).put("theme",undo.themeId).put("fields",rows).toString()
            .takeIf{it.length<=MAX_CHARS}
    }

    fun decode(raw:String?,expectedTheme:String):ThemeAppearanceChangePolicy.Undo?=runCatching{
        if(raw==null||raw.length>MAX_CHARS)return@runCatching null
        val root=JSONObject(raw)
        require(root.length()==3 && root.get("version")==1 && root.get("theme")==expectedTheme)
        val rows=root.getJSONArray("fields")
        require(rows.length() in 1..ThemeAppearancePresetPolicy.MAX_VALUES)
        val fields=(0 until rows.length()).map{ i->
            val row=rows.getJSONObject(i)
            require(row.length()==4)
            val rawKey=row.get("key")
            val target=row.get("target")
            val value=row.get("value")
            val marker=row.get("marker")
            require(rawKey is String && target is Int && (value===JSONObject.NULL||value is Int) && (marker===JSONObject.NULL||marker is Boolean))
            ThemeAppearanceChangePolicy.Field(rawKey,ThemeAppearanceChangePolicy.FieldState(value as? Int,marker as? Boolean),target)
        }
        ThemeAppearanceChangePolicy.Undo(expectedTheme,fields).takeIf(ThemeAppearanceChangePolicy::validUndo)
    }.getOrNull()
}
