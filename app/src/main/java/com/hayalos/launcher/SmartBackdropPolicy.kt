package com.hayalos.launcher

internal object SmartBackdropPolicy {
    enum class Mode(val label:String){OFF("Kapalı"),STATIC("Sabit"),ADAPTIVE("Akıllı")}
    data class Settings(val mode:Mode=Mode.OFF,val strength:Int=8){
        fun valid()=strength in setOf(4,8,12,16)
    }
    data class Effect(val blurDp:Int,val dim:Float)
    fun settings(raw:String):Settings?{
        val parts=raw.split('|');if(parts.size!=2)return null
        val mode=Mode.entries.firstOrNull{it.name==parts[0]}?:return null
        val strength=parts[1].toIntOrNull()?:return null
        return Settings(mode,strength).takeIf{it.valid()&&strength.toString()==parts[1]}
    }
    fun effect(settings:Settings,region:String?,dialog:Boolean,blurSupported:Boolean):Effect{
        if(!settings.valid()||settings.mode==Mode.OFF)return Effect(0,0f)
        val factor=when{
            settings.mode==Mode.STATIC->1f
            dialog->1f
            region=="header"->.45f
            region=="body"->.80f
            else->.60f
        }
        val radius=(settings.strength*factor).toInt().coerceAtLeast(1)
        val dim=(radius/16f)*(if(blurSupported).15f else .30f)
        return Effect(if(blurSupported)radius else 0,dim.coerceIn(0f,.30f))
    }
}
