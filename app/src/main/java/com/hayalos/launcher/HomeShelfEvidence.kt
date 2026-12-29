package com.hayalos.launcher

import android.content.Context
import java.security.MessageDigest

/** Observed changes on a complete displayed shelf, never a claim about release date. */
internal object HomeShelfEvidence {
    const val WINDOW_MS=7L*24*60*60*1000
    const val MAX_IDS=4096
    data class Observation(val seen:Map<String,Long>,val saturated:Boolean=false)
    data class Result(val updated:Observation,val newIds:Set<String>)
    fun fingerprint(source:String,id:String,kind:String):String?{
        if(id.isBlank()||kind !in setOf("movie","series","live"))return null
        val raw=listOf(source,id,kind).joinToString("\u0000")
        return hash(raw)
    }
    private fun hash(raw:String)=MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it.toInt() and 255)}
    fun observe(old:Observation?,available:Set<String>,now:Long):Result{
        if(now<=0L||available.isEmpty())return Result(old?:Observation(emptyMap()),emptySet())
        if(available.size>MAX_IDS||old?.saturated==true||old!=null&&(old.seen.keys+available).size>MAX_IDS)
            return Result(Observation(emptyMap(),true),emptySet())
        // First successful observation is a baseline. Do not label pre-existing content new.
        val updated=if(old==null)available.associateWith{0L}else old.seen+available.filterNot{it in old.seen}.associateWith{now}
        return Result(Observation(updated),available.filterTo(mutableSetOf()){
            val at=updated[it]?:0L;at>0L&&at<=now&&now-at<WINDOW_MS
        })
    }
    fun encode(o:Observation)=if(o.saturated)"SATURATED" else o.seen.entries.sortedBy{it.key}.joinToString(";"){it.key+":"+it.value}
    fun decode(raw:String?):Observation?=runCatching{
        if(raw==null)return@runCatching null
        if(raw=="SATURATED")return@runCatching Observation(emptyMap(),true)
        if(raw.isBlank()||raw.length>MAX_IDS*90)return@runCatching Observation(emptyMap(),true)
        val entries=raw.split(';')
        require(entries.size<=MAX_IDS)
        val map=entries.associate { entry->
            val parts=entry.split(':');require(parts.size==2&&parts[0].matches(Regex("[a-f0-9]{64}")))
            parts[0] to parts[1].toLong().also{require(it>=0L)}
        }
        require(map.size==entries.size);Observation(map)
    }.getOrElse{Observation(emptyMap(),true)}
    @Synchronized fun readAndObserve(context:Context,theme:String,shelf:String,ids:Set<String>,now:Long):Set<String>{
        if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN||ids.isEmpty()||theme.isBlank()||shelf.isBlank())return emptySet()
        val prefs=context.getSharedPreferences("hayal_home_shelf_evidence_v1",Context.MODE_PRIVATE)
        val key=hash(theme+"\u0000"+shelf)
        return runCatching{
            val previous=decode(prefs.getString(key,null))
            val result=observe(previous,ids,now)
            if(previous!=result.updated){
                if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN||!prefs.edit().putString(key,encode(result.updated)).commit())return emptySet()
            }
            result.newIds
        }.getOrDefault(emptySet())
    }
}
