package com.hayalos.launcher

import android.content.Context
import androidx.compose.runtime.*

internal object SectionWallpaperPrefs{
    private const val FILE="hayalos_section_wallpaper"
    var revision by mutableIntStateOf(0)
        private set
    private fun owner(context:Context)=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    fun read(context:Context,theme:String,section:String):SectionWallpaperPolicy.Choice?{
        if(!owner(context))return null
        val key=SectionWallpaperPolicy.key(theme,section)?:return null
        val p=context.getSharedPreferences(FILE,Context.MODE_PRIVATE)
        return runCatching{
            if(!p.contains(key))SectionWallpaperPolicy.Choice()
            else p.getString(key,null)?.let(SectionWallpaperPolicy::decode)
        }.getOrNull()
    }
    @Synchronized fun save(context:Context,theme:String,section:String,expected:SectionWallpaperPolicy.Choice,next:SectionWallpaperPolicy.Choice):Boolean{
        if(!owner(context)||ThemeAppearanceScope.currentId()!=theme||!next.valid()||read(context,theme,section)!=expected)return false
        if(next.photoId!=expected.photoId&&!PersonalWallpaperAccess.canSelect(context,next.photoId))return false
        val key=SectionWallpaperPolicy.key(theme,section)?:return false
        val p=context.getSharedPreferences(FILE,Context.MODE_PRIVATE)
        if(!p.edit().putString(key,SectionWallpaperPolicy.encode(next)).commit()||read(context,theme,section)!=next)return false
        revision++
        return true
    }
}
