package com.hayalos.launcher

internal object TopComponentOrderPolicy{
    enum class Group(val label:String){STATUS("Bilgi şeridi"),NAV("Gezinme")}
    val status=listOf("weather","prayer","adhan","qr","clock","notifications","wifi","sound")
    private val nav=setOf("home","movies","series","live","tv","radio","haybook","haycast","apps","list","recent","search","settings","games")
    fun valid(group:Group,ids:List<String>):Boolean=
        ids.size<=(if(group==Group.STATUS)status.size else nav.size)&&ids.distinct().size==ids.size&&
            ids.all{it in (if(group==Group.STATUS)status else nav)}
    fun <T> reorder(items:List<T>,order:List<String>,key:(T)->String):List<T>{
        if(order.isEmpty())return items
        return items.withIndex().sortedWith(compareBy<IndexedValue<T>>{order.indexOf(key(it.value)).let{rank->if(rank<0)Int.MAX_VALUE else rank}}.thenBy{it.index}).map{it.value}
    }
    fun move(ids:List<String>,id:String,delta:Int):List<String>{
        val index=ids.indexOf(id)
        if(index<0)return ids
        val target=(index+delta.coerceIn(-1,1)).coerceIn(0,ids.lastIndex)
        if(index==target)return ids
        return ids.toMutableList().apply{add(target,removeAt(index))}
    }
    fun navigation(theme:String):List<String> = when(theme){
        "gold-parchment"->listOf("home","tv","apps","games","settings","search","haybook","haycast")
        "watercolor"->listOf("home","movies","series","live","apps","settings","haybook","haycast","search","recent")
        "skin-ivory-lounge"->listOf("home","live","haybook","apps","settings")
        "skin-mosaic-pro"->listOf("home","live","haybook","apps")
        "skin-aurora-glass","skin-obsidian-cinema","skin-solar-luxe"->listOf("home","tv","haybook","haycast","apps","settings")
        "skin-web-signature-studio"->listOf("home","apps","tv","haycast","radio")
        "skin-web-aurora-experience"->listOf("home","movies","series","apps","settings")
        "skin-nova-command"->listOf("home","live","tv","haybook","haycast","apps","search")
        "skin-terra-atelier"->listOf("home","tv","haybook","haycast","apps","settings")
        "skin-gold-aurora"->listOf("home","movies","series","radio","apps","list","settings")
        "skin-gold-vista"->listOf("home","movies","search","series","tv","radio","settings","apps","haybook","haycast","recent")
        "skin-aurora-tv"->listOf("home","movies","series","radio","apps","settings","tv","haybook","haycast","recent","search")
        else->listOf("home","tv","haybook","haycast","apps","recent","search")
    }
    fun label(id:String)=when(id){
        "home"->"Ana ekran";"movies"->"Filmler";"series"->"Diziler";"live"->"Canlı TV";"tv"->"HayPlayer"
        "radio"->"Radyo";"haybook"->"HayBook";"haycast"->"HayCast";"apps"->"Uygulamalar";"list"->"Listem"
        "games"->"Oyunlar";"recent"->"Açıklar";"search"->"Arama";"settings"->"Ayarlar";"weather"->"Hava durumu";"prayer"->"Namaz"
        "adhan"->"Ezan";"qr"->"QR";"clock"->"Saat";"notifications"->"Bildirimler";"wifi"->"Wi-Fi";"sound"->"Ses";else->id
    }
}
