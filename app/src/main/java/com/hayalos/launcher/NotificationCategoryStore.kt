package com.hayalos.launcher

import android.content.Context

internal object NotificationCategoryStore{
    private const val KEY="heads_up_muted_categories"
    private fun prefs(c:Context)=c.getSharedPreferences("hayalos_notifications",Context.MODE_PRIVATE)
    fun allowed(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    fun muted(c:Context)=runCatching{NotificationCategoryPolicy.decode(prefs(c).getStringSet(KEY,emptySet()).orEmpty())}.getOrDefault(emptySet())
    data class Presentation(val priority:Boolean=false,val chime:Boolean=false,val vibration:Boolean=false)
    fun presentation(c:Context)=runCatching{
        if(!allowed(c)) Presentation() else Presentation(prefs(c).getBoolean("heads_up_attention_first",false),prefs(c).getBoolean("heads_up_chime",false),prefs(c).getBoolean("heads_up_vibration_main",false))
    }.getOrDefault(Presentation())
    @Synchronized fun save(c:Context,before:Set<NotificationCategoryPolicy.Group>,next:Set<NotificationCategoryPolicy.Group>,
        beforePresentation:Presentation=presentation(c),nextPresentation:Presentation=beforePresentation):Boolean{
        if(!allowed(c)||muted(c)!=before||presentation(c)!=beforePresentation)return false
        return runCatching{allowed(c)&&prefs(c).edit().putStringSet(KEY,next.map{it.name}.toSet()).putBoolean("heads_up_attention_first",nextPresentation.priority).putBoolean("heads_up_chime",nextPresentation.chime).putBoolean("heads_up_vibration_main",nextPresentation.vibration).commit()&&muted(c)==next&&presentation(c)==nextPresentation}.getOrDefault(false)
    }
}
