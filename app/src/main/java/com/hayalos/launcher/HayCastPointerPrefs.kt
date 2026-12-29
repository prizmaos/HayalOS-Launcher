package com.hayalos.launcher

import android.content.Context

/** Explicit owner opt-in; never enables Android accessibility by itself. */
internal object HayCastPointerPrefs{
    private fun prefs(context:Context)=context.applicationContext.getSharedPreferences("haycast_pointer_v1",Context.MODE_PRIVATE)
    fun enabled(context:Context)=runCatching{prefs(context).getBoolean("enabled",false)}.getOrDefault(false)
    fun set(context:Context,value:Boolean):Boolean=prefs(context).edit().putBoolean("enabled",value).commit()&&enabled(context)==value
}
