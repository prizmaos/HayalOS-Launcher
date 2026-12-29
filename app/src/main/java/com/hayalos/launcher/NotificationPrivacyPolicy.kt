package com.hayalos.launcher

/** TV presentation only; Android notification state, DND and lock-screen settings are never changed. */
object NotificationPrivacyPolicy {
    enum class Visibility { PUBLIC, PRIVATE, SECRET, UNKNOWN }
    enum class PreviewMode(val label:String) {
        FULL("Başlık + içerik"), TITLE_ONLY("Yalnız başlık"), APP_ONLY("Yalnız uygulama"), HIDDEN("Ekranda gösterme")
    }
    data class Display(val title:String,val body:String,val imageAllowed:Boolean)
    fun decode(values:Set<String>):Map<NotificationCategoryPolicy.Group,PreviewMode> = values.mapNotNull{raw->
        val parts=raw.split(':',limit=2)
        if(parts.size!=2)null else {
            val group=NotificationCategoryPolicy.Group.entries.firstOrNull{it.name==parts[0]}
            val mode=PreviewMode.entries.firstOrNull{it.name==parts[1]}
            if(group!=null&&mode!=null&&mode!=PreviewMode.FULL)group to mode else null
        }
    }.groupBy({it.first},{it.second}).mapValues{(_,modes)->modes.maxBy{it.ordinal}}
    fun encode(values:Map<NotificationCategoryPolicy.Group,PreviewMode>):Set<String> =
        values.filterValues{it!=PreviewMode.FULL}.map{it.key.name+":"+it.value.name}.toSet()
    fun headsUpAllowed(owner:Boolean,visibility:Visibility,mode:PreviewMode):Boolean =
        owner&&visibility!=Visibility.SECRET&&mode!=PreviewMode.HIDDEN
    fun headsUp(visibility:Visibility,mode:PreviewMode,revealPrivate:Boolean,title:String,body:String):Display {
        if(visibility==Visibility.SECRET||mode==PreviewMode.HIDDEN)return Display("Bildirim gizli","",false)
        if(mode==PreviewMode.APP_ONLY||(!revealPrivate&&visibility!=Visibility.PUBLIC))return Display("Yeni bildirim","",false)
        if(mode==PreviewMode.TITLE_ONLY)return Display(title,"",false)
        return Display(title,body,true)
    }
    fun center(visibility:Visibility,maskPrivate:Boolean,title:String,body:String):Display =
        if(visibility==Visibility.SECRET||(maskPrivate&&visibility!=Visibility.PUBLIC))Display("Bildirim içeriği gizli","",false)
        else Display(title,body,true)
}
