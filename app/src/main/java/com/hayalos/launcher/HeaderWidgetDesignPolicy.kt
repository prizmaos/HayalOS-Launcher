package com.hayalos.launcher

internal object HeaderWidgetDesignPolicy{
    enum class WeatherMode(val label:String){FORECAST("Günlük tahmin"),CURRENT("Sadece şu an")}
    enum class PrayerMode(val label:String){NEXT("Sonraki vakit"),COUNTDOWN("Kalan süre")}
    data class Design(val weather:WeatherMode=WeatherMode.FORECAST,val days:Int=5,val city:Boolean=true,val glyph:Boolean=true,
        val prayer:PrayerMode=PrayerMode.NEXT,val prayerName:Boolean=true){
        fun valid()=days in setOf(3,5)
    }
    fun encode(d:Design)=if(d.valid())listOf(d.weather.name,d.days,d.city,d.glyph,d.prayer.name,d.prayerName).joinToString("|")else null
    fun decode(raw:String):Design?=runCatching{
        val p=raw.split('|');require(p.size==6)
        Design(WeatherMode.valueOf(p[0]),p[1].toInt(),p[2].toBooleanStrict(),p[3].toBooleanStrict(),PrayerMode.valueOf(p[4]),p[5].toBooleanStrict()).takeIf{it.valid()&&encode(it)==raw}
    }.getOrNull()
    fun prayerRemaining(now:Long,next:Long?):String=next?.let{ val minutes=((it-now).coerceAtLeast(0L)+59_999L)/60_000L; if(minutes>=60)"${minutes/60} sa ${minutes%60} dk"else"$minutes dk"}?:"—"
}
