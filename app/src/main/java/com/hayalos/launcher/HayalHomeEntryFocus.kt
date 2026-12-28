package com.hayalos.launcher

import android.content.Context

internal object HayalHomeEntryFocus {
    private data class Target(val section:String,val key:String)
    private val last=mutableMapOf<HayalProfile,Target>()
    private fun prefs(c:Context)=c.getSharedPreferences("hayalos_home_entry_focus",Context.MODE_PRIVATE)
    fun read(c:Context):HomeEntryFocusPolicy.Mode{
        val profile=AdvancedPrefs.get(c).profile
        if(profile==HayalProfile.GUEST)return HomeEntryFocusPolicy.Mode.DEFAULT
        return runCatching{HomeEntryFocusPolicy.Mode.valueOf(prefs(c).getString(profile.name,"DEFAULT")?:"DEFAULT")}.getOrDefault(HomeEntryFocusPolicy.Mode.DEFAULT)
    }
    fun cycle(c:Context):Boolean{
        val profile=AdvancedPrefs.get(c).profile
        if(profile==HayalProfile.GUEST)return false
        val options=HomeEntryFocusPolicy.Mode.entries
        val next=options[(options.indexOf(read(c))+1)%options.size]
        return prefs(c).edit().putString(profile.name,next.name).commit()
    }
    fun rememberHomeFocus(c:Context,section:String,key:String){
        val profile=AdvancedPrefs.get(c).profile
        if(profile!=HayalProfile.GUEST&&key.isNotBlank()&&HomeEntryFocusPolicy.isHomeSection(section))last[profile]=Target(section,key)
    }
    fun restore(c:Context,epoch:Long):Boolean{
        val profile=AdvancedPrefs.get(c).profile
        val mode=read(c)
        val target=last[profile]
        for(section in HomeEntryFocusPolicy.sections(mode,target?.section)){
            if(HayalFocusHub.userNavigationEpoch()!=epoch)return false
            val available=HayalFocusHub.requesters.sectionEntries(section).filter{it.visible&&it.enabled&&it.ref.get()!=null}
            val preferred=if(mode==HomeEntryFocusPolicy.Mode.LAST&&target?.section==section)available.firstOrNull{it.key==target.key}else null
            val selected=preferred?:available.minByOrNull{if(it.index>=0)it.index else Int.MAX_VALUE}?:continue
            val result=HayalFocusHub.requestRestore(section,selected.key,expectedEpoch=epoch,fallbackToNearest=false)
            if(result==FocusRestoreResult.OK||result==FocusRestoreResult.FALLBACK_NEAREST)return true
        }
        return false
    }
}
