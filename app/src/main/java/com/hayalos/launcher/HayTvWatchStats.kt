package com.hayalos.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.LocalDate

/** Local aggregate elapsed playback only; completion identities are hashed, no titles or URLs. */
internal object HayTvWatchStats {
    private fun prefs(c:Context)=c.getSharedPreferences("haytv_player",Context.MODE_PRIVATE)
    private fun day()=LocalDate.now().toEpochDay()
    private fun key(context:Context,profile:String):String?{
        if(profile!=AdvancedPrefs.get(context).profile.name)return null
        return HayTvHistoryScope.statsKey(profile)
    }
    private fun read(context:Context,key:String):List<HayTvWatchStatsPolicy.Day>?=runCatching{
        val raw=prefs(context).getString(key,"[]")?:"[]"
        require(raw.length<=300_000)
        val a=JSONArray(raw);require(a.length()<=HayTvWatchStatsPolicy.MAX_DAYS)
        val rows=(0 until a.length()).map{i->
            val obj=a.getJSONObject(i)
            val durations=obj.getJSONObject("ms")
            fun ids(name:String):Set<String>{
                val list=obj.getJSONArray(name);require(list.length()<=HayTvWatchStatsPolicy.MAX_COMPLETED_PER_KIND)
                return (0 until list.length()).map{list.getString(it)}.toSet()
            }
            HayTvWatchStatsPolicy.Day(obj.getLong("d"),durations.keys().asSequence().associateWith{durations.getLong(it)},ids("m"),ids("e")).also{require(it.valid())}
        }
        require(rows.map{it.epochDay}.distinct().size==rows.size)
        rows
    }.getOrNull()
    private fun write(context:Context,profile:String,storageKey:String,rows:List<HayTvWatchStatsPolicy.Day>){
        if(key(context,profile)!=storageKey)return
        val a=JSONArray()
        rows.forEach{row->
            val time=JSONObject();row.durations.forEach{(kind,ms)->time.put(kind,ms)}
            a.put(JSONObject().put("d",row.epochDay).put("ms",time).put("m",JSONArray(row.movies.toList())).put("e",JSONArray(row.episodes.toList())))
        }
        prefs(context).edit().putString(storageKey,a.toString()).apply()
    }
    @Synchronized fun sample(context:Context,profile:String,item:IptvEntry,elapsed:Long){
        val key=key(context,profile)?:return
        if(item.sourceId.isBlank()||item.sourceId in setOf("external-share","haytv-recording",HAYTV_LOCAL_SAF_SOURCE)||item.kind !in HayTvWatchStatsPolicy.kinds||elapsed !in 1L..HayTvWatchStatsPolicy.MAX_SAMPLE_MS)return
        val old=read(context,key)?:return
        write(context,profile,key,HayTvWatchStatsPolicy.addTime(old,day(),item.kind,elapsed))
    }
    @Synchronized fun completed(context:Context,profile:String,item:IptvEntry){
        val key=key(context,profile)?:return
        if(item.sourceId.isBlank()||item.id.isBlank()||item.sourceId in setOf("external-share","haytv-recording",HAYTV_LOCAL_SAF_SOURCE)||item.kind !in setOf("movie","episode"))return
        val identity="${item.sourceId.length}:${item.sourceId}${item.id.length}:${item.id}"
        val digest=MessageDigest.getInstance("SHA-256").digest(identity.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it.toInt() and 255)}
        val old=read(context,key)?:return
        write(context,profile,key,HayTvWatchStatsPolicy.complete(old,day(),item.kind,digest))
    }
    @Synchronized fun summary(context:Context,profile:String,days:Int):HayTvWatchStatsPolicy.Summary?{
        val key=key(context,profile)?:return null
        return read(context,key)?.let{HayTvWatchStatsPolicy.summary(it,day(),days)}
    }
    @Synchronized fun clear(context:Context,profile:String):Boolean{
        val key=key(context,profile)?:return false
        return prefs(context).edit().remove(key).commit()
    }
}
