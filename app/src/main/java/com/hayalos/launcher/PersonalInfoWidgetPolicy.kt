package com.hayalos.launcher

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

internal object PersonalInfoWidgetPolicy{
    const val LIMIT=6
    enum class Kind(val label:String){NOTE("Not"),CHECKLIST("Kontrol listesi"),COUNTDOWN("Geri sayım")}
    data class Card(val id:String,val name:String,val kind:Kind,val body:String="",val checked:Set<Int> = emptySet(),
        val targetMs:Long=0,val refreshSeconds:Int=30){
        fun lines()=body.lineSequence().map{it.trim()}.filter{it.isNotBlank()}.toList()
        fun valid():Boolean{
            if(!id.matches(Regex("[a-f0-9]{32}"))||name!=name.trim()||name.length !in 1..36||
                name.any{it.isISOControl()}||body.length>200||body.any{it.isISOControl()&&it!='\n'}||refreshSeconds !in setOf(15,30,60))return false
            return when(kind){
                Kind.NOTE->body.isNotBlank()&&checked.isEmpty()&&targetMs==0L
                Kind.CHECKLIST->lines().size in 1..6&&lines().all{it.length<=64}&&checked.all{it in lines().indices}&&targetMs==0L
                Kind.COUNTDOWN->checked.isEmpty()&&targetMs in 946684800000L..4102444800000L
            }
        }
    }
    fun parseTarget(value:String,zone:ZoneId):Long?=runCatching{
        LocalDateTime.parse(value,DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT))
            .atZone(zone).toInstant().toEpochMilli().takeIf{it in 946684800000L..4102444800000L}
    }.getOrNull()
    fun targetText(value:Long,zone:ZoneId):String=runCatching{
        java.time.Instant.ofEpochMilli(value).atZone(zone).format(DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm"))
    }.getOrDefault("")
    fun remaining(target:Long,now:Long):String{
        val mins=((target-now).coerceAtLeast(0L)+59_999L)/60_000L
        return if(mins<=0)"Süre doldu" else "${mins/1440} gün · ${(mins/60)%24} sa · ${mins%60} dk"
    }
    fun changed(old:List<Card>,new:List<Card>)=new.size<=LIMIT&&new.all(Card::valid)&&new.map{it.id}.distinct().size==new.size&&old!=new
}
