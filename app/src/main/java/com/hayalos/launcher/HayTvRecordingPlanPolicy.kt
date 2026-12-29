package com.hayalos.launcher

import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

/** Half-open recording intervals and strict local date/time parsing. */
internal object HayTvRecordingPlanPolicy {
    const val ACTIVE_LIMIT=20
    const val OVERLAP_LIMIT=4
    enum class Rejection(val label:String){
        TIME("Geçerli bir başlangıç ve bitiş seç. Kayıt süresi 1–120 dakika olmalı."),
        CAPACITY("En fazla 20 etkin arka plan kaydı planlanabilir."),
        OVERLAP("Bu zaman aralığında aynı anda dört kayıt zaten planlandı."),
        DUPLICATE("Bu içeriğin aynı kayıt planı zaten var."),
        SOURCE("Bu kayıt için geçerli kaynak ve içerik gerekli.")
    }
    data class Window(val start:Long,val end:Long)
    data class ClockFields(val date:String,val start:String,val end:String)
    private val dateFormat=DateTimeFormatter.ofPattern("uuuu-MM-dd",Locale.ROOT).withResolverStyle(ResolverStyle.STRICT)
    private val clockFormat=DateTimeFormatter.ofPattern("HH:mm",Locale.ROOT)
    fun defaults(now:Long,zone:ZoneId=ZoneId.systemDefault()):ClockFields{
        val start=Instant.ofEpochMilli(now).atZone(zone).plusMinutes(1).withSecond(0).withNano(0)
        return ClockFields(start.toLocalDate().format(dateFormat),start.format(clockFormat),start.plusMinutes(30).format(clockFormat))
    }
    fun relativeDate(now:Long,days:Int,zone:ZoneId=ZoneId.systemDefault()):String=
        Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(days.toLong()).format(dateFormat)
    private fun clock(raw:String):LocalTime?{
        if(!raw.matches(Regex("[0-9]{2}:[0-9]{2}")))return null
        return runCatching{LocalTime.of(raw.substring(0,2).toInt(),raw.substring(3).toInt())}.getOrNull()
    }
    fun clockWindow(date:String,start:String,end:String,zone:ZoneId=ZoneId.systemDefault()):Window?=runCatching{
        if(!date.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")))return null
        val day=LocalDate.parse(date,dateFormat)
        val first=clock(start)?:return null
        val last=clock(end)?:return null
        val startLocal=day.atTime(first)
        val endLocal=(if(last.isBefore(first))day.plusDays(1)else day).atTime(last)
        // A skipped or ambiguous local clock time must not silently shift the user's recording.
        val firstOffset=zone.rules.getValidOffsets(startLocal).singleOrNull()?:return null
        val lastOffset=zone.rules.getValidOffsets(endLocal).singleOrNull()?:return null
        Window(startLocal.toInstant(firstOffset).toEpochMilli(),endLocal.toInstant(lastOffset).toEpochMilli())
            .takeIf{it.end>it.start}
    }.getOrNull()
    fun validated(start:Long?,end:Long?,now:Long):Window?{
        if(start==null||end==null||now<0L||start<0L||start<now-60000L||end<=now)return null
        val actual=start.coerceAtLeast(now)
        return Window(actual,end).takeIf{end-actual in 60000L..7200000L}
    }
    fun rejection(plans:List<HayTvRecordPlan>,source:String,item:String,start:Long,end:Long,now:Long):Rejection?{
        if(source.isBlank()||item.isBlank())return Rejection.SOURCE
        if(now<0L||start<0L||start<now-60000L||end<=now||end-start !in 60000L..7200000L)return Rejection.TIME
        val window=Window(start.coerceAtLeast(now),end)
        val active=plans.filter{it.active&&it.end>now}
        if(active.any{it.sourceId==source&&it.itemId==item&&it.end==window.end&&
                it.start>=0L&&kotlin.math.abs(it.start-window.start)<=60000L})return Rejection.DUPLICATE
        if(active.size>=ACTIVE_LIMIT)return Rejection.CAPACITY
        val events=active.filter{it.start<window.end&&it.end>window.start}.flatMap{
            listOf(maxOf(it.start,window.start) to 1,minOf(it.end,window.end) to -1)
        }.sortedWith(compareBy<Pair<Long,Int>>{it.first}.thenBy{it.second})
        var overlap=0
        events.forEach{(_,delta)->overlap+=delta;if(overlap>=OVERLAP_LIMIT)return Rejection.OVERLAP}
        return null
    }
    // A job cancelled from Android notification may never enter doWork/finally.
    enum class JobState{ENQUEUED,BLOCKED,RUNNING,CANCELLED,FAILED,SUCCEEDED,MISSING}
    fun terminalStatus(plan:HayTvRecordPlan,state:JobState,now:Long):String?{
        if(!plan.active)return null
        return when(state){
            JobState.CANCELLED->"Kayıt iptal edildi; varsa yerel bölümler korunur."
            JobState.FAILED->"Android kayıt işi başarısız oldu; varsa yerel kayıt korunur."
            JobState.SUCCEEDED->"Android kayıt işi tamamlandı; yerel kayıt ve hedef durumunu kontrol et."
            JobState.MISSING->if(plan.created>0L&&now>=plan.created&&now-plan.created>=120000L||
                plan.created==0L&&plan.end>0L&&now>=plan.end) "Android iş kaydı bulunamadı; bu plan artık etkin değil." else null
            else->null
        }
    }
    fun remainingLocalSeconds(end:Long,now:Long):Int?=if(now<0L||end<=now)null else (end-now).takeIf{it>=1000L}?.let{
        (it/1000L+if(it%1000L==0L)0L else 1L).coerceAtMost(7200L).toInt()
    }
}
