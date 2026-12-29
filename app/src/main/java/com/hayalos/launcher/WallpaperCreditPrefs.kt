package com.hayalos.launcher

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

internal object WallpaperCreditPrefs {
    private const val HISTORY="wallpaper_credit_history_v1"
    data class Selection(val credit:WallpaperCredit,val selectedAt:Long)
    fun history(prefs:SharedPreferences):List<Selection> = runCatching {
        val raw=prefs.getString(HISTORY,"[]").orEmpty()
        if(raw.length>65_536)return emptyList()
        val array=JSONArray(raw)
        if(array.length()>20)return emptyList()
        (0 until array.length()).mapNotNull { i->
            val item=array.optJSONObject(i)?:return@mapNotNull null
            val c=WallpaperCreditPolicy.fromMetadata(item.optString("title"),item.optString("license"),item.optString("artist"))?:return@mapNotNull null
            val at=item.optLong("at",-1)
            if(at<=0L||at>System.currentTimeMillis()+86_400_000L)null else Selection(c,at)
        }.distinctBy{it.credit.page}
    }.getOrDefault(emptyList())

    /** A successful wallpaper selection commits the attribution and its receipt together; no file URI is retained in history. */
    fun recordSelection(prefs:SharedPreferences,editor:SharedPreferences.Editor,credit:WallpaperCredit,now:Long):SharedPreferences.Editor {
        require(WallpaperCreditPolicy.valid(credit)&&now>0)
        val entries=(listOf(Selection(credit,now))+history(prefs).filterNot{it.credit.page==credit.page}).take(20)
        val array=JSONArray()
        entries.forEach{item->array.put(JSONObject().put("title",item.credit.title).put("artist",item.credit.artist)
            .put("license",item.credit.license).put("at",item.selectedAt))}
        return editor.putString(HISTORY,array.toString())
    }
    fun clearHistory(prefs:SharedPreferences):Boolean=prefs.edit().remove(HISTORY).commit()

    fun read(prefs:SharedPreferences,uri:String?):WallpaperCredit?=runCatching{
        if(uri.isNullOrBlank()||prefs.getString("wallpaper_credit_uri",null)!=uri)return null
        val credit=WallpaperCredit(prefs.getString("wallpaper_credit_title","").orEmpty(),prefs.getString("wallpaper_credit_license","").orEmpty(),
            prefs.getString("wallpaper_credit_artist","").orEmpty(),prefs.getString("wallpaper_credit_page","").orEmpty())
        credit.takeIf(WallpaperCreditPolicy::valid)
    }.getOrNull()
    fun write(editor:SharedPreferences.Editor,uri:String,credit:WallpaperCredit):SharedPreferences.Editor {
        require(WallpaperCreditPolicy.valid(credit))
        return editor.putString("wallpaper_credit_uri",uri).putString("wallpaper_credit_title",credit.title)
            .putString("wallpaper_credit_license",credit.license).putString("wallpaper_credit_artist",credit.artist).putString("wallpaper_credit_page",credit.page)
    }
    fun clear(editor:SharedPreferences.Editor):SharedPreferences.Editor = editor.remove("wallpaper_credit_uri")
        .remove("wallpaper_credit_title").remove("wallpaper_credit_license").remove("wallpaper_credit_artist").remove("wallpaper_credit_page")
}
