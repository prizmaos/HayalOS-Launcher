package com.hayalos.launcher

internal object SceneAtmospherePolicy {
    enum class Effect(val label:String) { OFF("Kapalı"), RAIN("Yağmur"), SNOW("Kar"), STARS("Yıldızlar"), WAVES("Dalgalar"), SUNSET("Gün batımı") }
    val intensities=listOf(10,20,30)
    val shades=listOf(15,20,30,40)
    data class Settings(val effect:Effect=Effect.OFF,val intensity:Int=20,val nightEnabled:Boolean=false,val startHour:Int=22,val endHour:Int=6,val shade:Int=30){
        fun valid()=intensity in intensities&&shade in shades&&startHour in 0..23&&endHour in 0..23&&startHour!=endHour
    }
    /** A local-time fade, independent of the device brightness or video. */
    fun nightAlpha(s:Settings,minute:Int):Float{
        if(!s.valid()||!s.nightEnabled||minute !in 0..1439)return 0f
        val start=s.startHour*60
        val duration=(s.endHour*60-start+1440)%1440
        val elapsed=(minute-start+1440)%1440
        if(elapsed>=duration)return 0f
        val fade=minOf(30,duration/2).coerceAtLeast(1)
        return minOf(1f,elapsed.toFloat()/fade,(duration-elapsed).toFloat()/fade)*s.shade/100
    }
    fun animate(effect:Effect,motion:Boolean,foreground:Boolean)=motion&&foreground&&effect in setOf(Effect.RAIN,Effect.SNOW,Effect.STARS,Effect.WAVES)
    fun particleCount(effect:Effect,animated:Boolean)=if(effect in setOf(Effect.RAIN,Effect.SNOW,Effect.STARS))if(animated)18 else 8 else 0
    fun encode(s:Settings)=listOf(s.effect.name,s.intensity,s.nightEnabled,s.startHour,s.endHour,s.shade).joinToString("|")
    fun decode(raw:String):Settings?=runCatching{
        val p=raw.split('|');require(p.size==6)
        Settings(Effect.valueOf(p[0]),p[1].toInt(),p[2].toBooleanStrict(),p[3].toInt(),p[4].toInt(),p[5].toInt()).takeIf{it.valid()}
    }.getOrNull()
}
