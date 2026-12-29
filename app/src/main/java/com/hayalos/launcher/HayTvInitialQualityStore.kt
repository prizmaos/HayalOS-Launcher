package com.hayalos.launcher

import android.content.Context

/** Separate private owner-only prefs, never contains URL text, headers, media title or credentials. */
internal class HayTvInitialQualityStore(context:Context){
    private val app=context.applicationContext
    private val prefs=app.getSharedPreferences("haytv_initial_quality_samples_v1",Context.MODE_PRIVATE)
    private fun owner()=AdvancedPrefs.get(app).profile==HayalProfile.MAIN
    private fun validKey(key:String)=key.matches(Regex("[0-9a-f]{64}"))
    fun enabled()=owner()&&runCatching{prefs.getBoolean("enabled",false)}.getOrDefault(false)
    fun enable(value:Boolean):Boolean=synchronized(lock){
        if(!owner())return@synchronized false
        // Disable also clears samples: no hidden retention after opt-out.
        val edit=prefs.edit()
        if(!value)edit.clear()
        owner()&&edit.putBoolean("enabled",value).commit()
    }
    fun read(key:String,now:Long):List<HayTvInitialQualityPolicy.Sample> = synchronized(lock){
        if(!enabled()||!validKey(key))return@synchronized emptyList()
        HayTvInitialQualityPolicy.decode(runCatching{prefs.getString(key,"").orEmpty()}.getOrDefault(""),now)
    }
    fun record(key:String,sample:HayTvInitialQualityPolicy.Sample,now:Long):Boolean=synchronized(lock){
        if(!enabled()||!validKey(key))return@synchronized false
        val old=read(key,now)
        val next=HayTvInitialQualityPolicy.normalize(listOf(sample)+old,now)
        if(next==old||next.isEmpty())return@synchronized false
        val other=prefs.all.entries.asSequence().filter{it.key!=key&&validKey(it.key)}.mapNotNull{(k,v)->
            val rows=HayTvInitialQualityPolicy.decode(v as? String?:return@mapNotNull null,now)
            if(rows.isEmpty())null else k to rows
        }.sortedByDescending{it.second.first().time}.take(HayTvInitialQualityPolicy.MAX_SOURCES-1).toList()
        if(!enabled())return@synchronized false
        val edit=prefs.edit().clear().putBoolean("enabled",true)
        other.forEach{(k,v)->edit.putString(k,HayTvInitialQualityPolicy.encode(v))}
        edit.putString(key,HayTvInitialQualityPolicy.encode(next)).apply()
        true
    }
    fun clear():Boolean=synchronized(lock){
        if(!owner())return@synchronized false
        val value=enabled();prefs.edit().clear().putBoolean("enabled",value).commit()
    }
    companion object{private val lock=Any()}
}
