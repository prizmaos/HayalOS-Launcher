package com.hayalos.launcher

import android.content.Context

internal object WidgetWeatherRefreshPrefs {
    val intervals=listOf(30,60,120)
    private fun prefs(c:Context)=c.getSharedPreferences("hayal_widget_weather_refresh_v1",Context.MODE_PRIVATE)
    fun minutes(c:Context)=prefs(c).getInt("minutes",30).takeIf{it in intervals}?:30
    fun cycle(c:Context):Boolean{
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN)return false
        val next=intervals[(intervals.indexOf(minutes(c))+1)%intervals.size]
        return prefs(c).edit().putInt("minutes",next).commit()
    }
}

/** Shared provider cache: selecting a longer cadence or revisiting widgets never creates another request. */
internal class WidgetWeatherProviderCache(private val maxCities:Int=8) {
    private data class Entry(val weather:Weather?,val checkedAt:Long,val failures:Int)
    private val rows=LinkedHashMap<City,Entry>(16,.75f,true)
    private var lastRequestAt:Long?=null
    @Synchronized fun get(city:City,minutes:Int,clock:()->Long,fetch:()->Weather?):Weather? {
        val now=clock()
        val interval=(minutes.takeIf{it in WidgetWeatherRefreshPrefs.intervals}?:30)*60_000L
        val previous=rows[city]
        if(previous!=null){
            val age=now-previous.checkedAt
            if(previous.weather!=null && age in 0L until interval)return previous.weather
            if(previous.weather==null && age in 0L until failureDelay(previous.failures))return null
        }
        // City changes must not create bursts of network requests, even across cache evictions.
        if(lastRequestAt?.let{now-it in 0L until 30_000L}==true)return null
        lastRequestAt=now
        val result=fetch()
        val failures=if(result==null)((previous?.failures?:0)+1).coerceAtMost(5)else 0
        rows[city]=Entry(result,clock(),failures)
        while(rows.size>maxCities.coerceIn(1,16))rows.remove(rows.keys.first())
        return result
    }
    internal fun failureDelay(failures:Int)=minOf(30*60_000L,120_000L shl (failures-1).coerceIn(0,4))
}
