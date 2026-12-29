package com.hayalos.launcher

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

internal object PersonalInfoWidgetPrefs{
    private const val FILE="hayalos_personal_info_widgets_private"
    var revision by mutableIntStateOf(0);private set
    fun owner(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    fun read(c:Context,theme:String):List<PersonalInfoWidgetPolicy.Card>?{
        if(!owner(c)||Themes.none{it.id==theme})return null
        return runCatching{
            val raw=c.getSharedPreferences(FILE,Context.MODE_PRIVATE).getString(theme,null)?:return@runCatching emptyList()
            require(raw.length<=24_000)
            val rows=JSONArray(raw)
            require(rows.length()<=PersonalInfoWidgetPolicy.LIMIT)
            val result=(0 until rows.length()).map{i->
                val row=rows.getJSONObject(i)
                require(row.length()==7)
                val marked=row.getJSONArray("checked")
                val checks=(0 until marked.length()).map{marked.get(it) as Int}.toSet()
                require(checks.size==marked.length())
                PersonalInfoWidgetPolicy.Card(row.getString("id"),row.getString("name"),
                    PersonalInfoWidgetPolicy.Kind.valueOf(row.getString("kind")),row.getString("body"),checks,row.getLong("target"),row.getInt("refresh"))
            }
            require(result.all{it.valid()}&&result.map{it.id}.distinct().size==result.size)
            result
        }.getOrNull()
    }
    @Synchronized fun save(c:Context,theme:String,expected:List<PersonalInfoWidgetPolicy.Card>,next:List<PersonalInfoWidgetPolicy.Card>):Boolean{
        if(!owner(c)||ThemeAppearanceScope.currentId()!=theme||!PersonalInfoWidgetPolicy.changed(expected,next)||read(c,theme)!=expected)return false
        val rows=JSONArray()
        next.forEach{card->
            rows.put(JSONObject().put("id",card.id).put("name",card.name).put("kind",card.kind.name).put("body",card.body)
                .put("checked",JSONArray(card.checked.sorted())).put("target",card.targetMs).put("refresh",card.refreshSeconds))
        }
        if(!c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().putString(theme,rows.toString()).commit()||read(c,theme)!=next)return false
        revision++;return true
    }
}
