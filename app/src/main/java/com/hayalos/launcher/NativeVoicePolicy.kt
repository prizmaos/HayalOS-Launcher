package com.hayalos.launcher

/** Voice dispatch is exact, review-only navigation; never invokes a system mutation. */
internal object NativeVoicePolicy {
    data class Command(val target:String,val label:String,val browse:Boolean=false,val ownerOnly:Boolean=false)
    private val commands=listOf(
        Command("home","Ana ekran"),Command("apps","Uygulamalar"),Command("haybook","HayBook"),
        Command("live","Canlı TV",true),Command("movie","Filmler",true),Command("series","Diziler",true),
        Command("radio","Radyo",true),Command("haycast","HayCast",ownerOnly=true),
        Command("settings","Ayarlar",ownerOnly=true),Command("notif","Bildirim merkezi",ownerOnly=true),
        Command("control","Kontrol merkezi",ownerOnly=true)
    )
    fun choices(owner:Boolean)=commands.filter{owner||!it.ownerOnly}
    fun aliasKey(raw:String):String? = normalizeHayVoice(raw).takeIf {
        raw.length<=64 && it.length in 9..48 && it.startsWith("hayal ") &&
            it.split(' ').size in 2..6
    }
    fun acceptConfidence(score:Float?):Boolean=score==null||score==-1f||(score.isFinite()&&score in .55f..1f)
    fun resolve(raw:String,owner:Boolean,aliases:Map<String,String>):Command? {
        if(raw.length>100)return null
        val exact=normalizeHayVoice(raw)
        val allowed=choices(owner)
        allowed.firstOrNull{
            val name=normalizeHayVoice(it.label)
            exact==name||exact=="$name ac"||exact=="$name goster"
        }?.let{return it}
        val key=aliasKey(raw)?:return null
        val target=aliases[key]?:return null
        return allowed.firstOrNull{it.target==target}
    }
}
