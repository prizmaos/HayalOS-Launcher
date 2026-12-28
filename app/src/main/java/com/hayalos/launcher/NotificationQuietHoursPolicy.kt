package com.hayalos.launcher

import java.util.Calendar
import java.util.Locale

/** Suppresses only HayalOS heads-up cards, never Android DND, notification storage or safety indicators. */
internal object NotificationQuietHoursPolicy {
    data class Window(val enabled:Boolean=false,val start:Int=22*60,val end:Int=7*60){
        fun valid()=start in 0..1439&&end in 0..1439&&start!=end
    }
    fun active(window:Window,minute:Int):Boolean{
        if(!window.enabled||!window.valid()||minute !in 0..1439)return false
        return if(window.start<window.end)minute in window.start until window.end else minute>=window.start||minute<window.end
    }
    fun localMinute():Int=Calendar.getInstance().let{it.get(Calendar.HOUR_OF_DAY)*60+it.get(Calendar.MINUTE)}
    fun label(minute:Int):String=String.format(Locale.ROOT,"%02d:%02d",minute.coerceIn(0,1439)/60,minute.coerceIn(0,1439)%60)
    fun parseMinute(raw:String):Int?{
        if(!raw.matches(Regex("[0-9]{2}:[0-9]{2}")))return null
        val h=raw.substring(0,2).toInt();val m=raw.substring(3,5).toInt()
        return (h*60+m).takeIf{h in 0..23&&m in 0..59}
    }
    fun encode(w:Window)="${w.enabled},${w.start},${w.end}"
    fun decode(raw:String?):Window=runCatching{
        val f=raw?.split(',')?:return@runCatching Window()
        require(f.size==3&&f[0] in setOf("true","false"))
        Window(f[0]=="true",f[1].toInt(),f[2].toInt()).takeIf{it.valid()}?:Window()
    }.getOrDefault(Window())
}
