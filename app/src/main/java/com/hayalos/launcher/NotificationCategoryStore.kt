package com.hayalos.launcher

import android.content.Context

internal object NotificationCategoryStore{
    private const val KEY="heads_up_muted_categories"
    private fun prefs(c:Context)=c.getSharedPreferences("hayalos_notifications",Context.MODE_PRIVATE)
    fun allowed(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    fun muted(c:Context)=runCatching{NotificationCategoryPolicy.decode(prefs(c).getStringSet(KEY,emptySet()).orEmpty())}.getOrDefault(emptySet())
    @Synchronized fun save(c:Context,before:Set<NotificationCategoryPolicy.Group>,next:Set<NotificationCategoryPolicy.Group>):Boolean{
        if(!allowed(c)||muted(c)!=before)return false
        return runCatching{allowed(c)&&prefs(c).edit().putStringSet(KEY,next.map{it.name}.toSet()).commit()&&muted(c)==next}.getOrDefault(false)
    }
}
