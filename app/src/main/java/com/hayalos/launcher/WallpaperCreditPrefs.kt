package com.hayalos.launcher

import android.content.SharedPreferences

internal object WallpaperCreditPrefs {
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
