package com.hayalos.launcher

import android.content.Context

internal object NotificationQuietHoursStore{
    private const val KEY="heads_up_quiet_window"
    private fun prefs(c:Context)=c.getSharedPreferences("hayalos_notifications",Context.MODE_PRIVATE)
    fun read(c:Context)=runCatching{NotificationQuietHoursPolicy.decode(prefs(c).getString(KEY,null))}.getOrDefault(NotificationQuietHoursPolicy.Window())
    fun allowed(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    @Synchronized fun save(c:Context,before:NotificationQuietHoursPolicy.Window,next:NotificationQuietHoursPolicy.Window):Boolean{
        if(!allowed(c)||!next.valid()||read(c)!=before)return false
        return runCatching{allowed(c)&&prefs(c).edit().putString(KEY,NotificationQuietHoursPolicy.encode(next)).commit()&&read(c)==next}.getOrDefault(false)
    }
}
