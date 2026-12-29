package com.hayalos.launcher

import android.content.Context

internal object NotificationCategoryStore{
    private const val KEY="heads_up_muted_categories"
    private fun prefs(c:Context)=c.getSharedPreferences("hayalos_notifications",Context.MODE_PRIVATE)
    fun allowed(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    fun muted(c:Context)=runCatching{if(!allowed(c))emptySet()else NotificationCategoryPolicy.decode(prefs(c).getStringSet(KEY,emptySet()).orEmpty())}.getOrDefault(emptySet())
    private val defaultPriority=setOf(NotificationCategoryPolicy.Group.CALL,NotificationCategoryPolicy.Group.REMINDER,NotificationCategoryPolicy.Group.SYSTEM)
    data class Presentation(val priority:Boolean=false,val chime:Boolean=false,val vibration:Boolean=false,
        val priorityGroups:Set<NotificationCategoryPolicy.Group> = NotificationCategoryStore.defaultPriority,
        val categoryPrivacy:Map<NotificationCategoryPolicy.Group,NotificationPrivacyPolicy.PreviewMode> = emptyMap(),
        val revealPrivateHeadsUp:Boolean=false,val maskPrivateCenter:Boolean=false,val showCriticalLocal:Boolean=false){
        fun mode(category:NotificationCategoryPolicy.Group)=categoryPrivacy[category]?:NotificationPrivacyPolicy.PreviewMode.FULL
    }
    fun presentation(c:Context)=runCatching{
        if(!allowed(c)) Presentation() else {
            val p=prefs(c)
            Presentation(p.getBoolean("heads_up_attention_first",false),p.getBoolean("heads_up_chime",false),p.getBoolean("heads_up_vibration_main",false),
                NotificationCategoryPolicy.decode(p.getStringSet("heads_up_priority_groups",defaultPriority.map{it.name}.toSet()).orEmpty()),
                NotificationPrivacyPolicy.decode(p.getStringSet("heads_up_privacy_categories",emptySet()).orEmpty()),
                p.getBoolean("heads_up_reveal_private",false),p.getBoolean("notification_center_mask_private",false),p.getBoolean("quiet_local_critical",false))
        }
    }.getOrDefault(Presentation())
    @Synchronized fun save(c:Context,before:Set<NotificationCategoryPolicy.Group>,next:Set<NotificationCategoryPolicy.Group>,
        beforePresentation:Presentation=presentation(c),nextPresentation:Presentation=beforePresentation):Boolean{
        if(!allowed(c)||muted(c)!=before||presentation(c)!=beforePresentation)return false
        return runCatching{allowed(c)&&prefs(c).edit().putStringSet(KEY,next.map{it.name}.toSet()).putBoolean("heads_up_attention_first",nextPresentation.priority).putBoolean("heads_up_chime",nextPresentation.chime).putBoolean("heads_up_vibration_main",nextPresentation.vibration)
            .putStringSet("heads_up_priority_groups",nextPresentation.priorityGroups.map{it.name}.toSet())
            .putStringSet("heads_up_privacy_categories",NotificationPrivacyPolicy.encode(nextPresentation.categoryPrivacy))
            .putBoolean("heads_up_reveal_private",nextPresentation.revealPrivateHeadsUp)
            .putBoolean("notification_center_mask_private",nextPresentation.maskPrivateCenter).putBoolean("quiet_local_critical",nextPresentation.showCriticalLocal).commit()&&muted(c)==next&&presentation(c)==nextPresentation}.getOrDefault(false)
    }
}
