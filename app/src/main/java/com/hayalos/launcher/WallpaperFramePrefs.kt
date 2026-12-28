package com.hayalos.launcher

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal object WallpaperFramePrefs {
    private fun prefs(context:Context)=context.getSharedPreferences("hayalos_wallpaper_frame_v1",Context.MODE_PRIVATE)
    var current by mutableStateOf(WallpaperFrame())
        private set
    fun load(context:Context):WallpaperFrame?=runCatching{
        val p=prefs(context)
        WallpaperFrame(p.getBoolean("fit",false),p.getInt("zoom",100),p.getInt("x",0),p.getInt("y",0)).also{require(it.valid())}
    }.getOrNull()
    fun refresh(context:Context){current=load(context)?:WallpaperFrame()}
    @Synchronized fun save(context:Context,expectedUri:String,expected:WallpaperFrame,next:WallpaperFrame):Boolean {
        if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN || WallpaperState.uri != expectedUri ||
            load(context) != expected || !next.valid())return false
        val ok=runCatching{prefs(context).edit().putBoolean("fit",next.fit).putInt("zoom",next.zoom)
            .putInt("x",next.x).putInt("y",next.y).commit()}.getOrDefault(false)
        if(ok && load(context)==next){current=next;return true}
        return false
    }
}
