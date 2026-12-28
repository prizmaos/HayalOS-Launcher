package com.hayalos.launcher

/** One authoritative scene plan, reused for preview, actual apply and conflict-safe undo. */
internal object ScenePresetPolicy{
    private val widgets=listOf("wClock","wWeather","wPrayer","wSystem","wMedia","wRecent","wFav","wQuick","wDock","wAnalog","wCalendar","wTimer","wQuran","wContinue")
    val sceneNames=linkedMapOf("cinema" to "Sinema","game" to "Oyun","night" to "Gece","minimal" to "Minimal","saver" to "Tasarruf","default" to "Varsayılan","work" to "Çalışma","family" to "Aile","music" to "Müzik","travel" to "Seyahat","focus" to "Odak","reading" to "Okuma","presentation" to "Sunum")
    data class Preview(val id:String,val before:Map<String,Any>,val after:Map<String,Any>)
    fun plan(id:String,themeIndex:(String)->Int):Map<String,Any>{
        val v=linkedMapOf<String,Any>();widgets.forEach{v[it]=true}
        fun hide(vararg keys:String){keys.forEach{v[it]=false}}
        fun theme(name:String){v["theme"]=themeIndex(name)}
        fun modules(vararg pairs:Pair<String,Boolean>){pairs.forEach{(k,b)->v["module.$k"]=b}}
        when(id){
            "cinema"->{theme("midnight");v["glass"]=0;v["anim"]=true;hide("wSystem","wQuick","wPrayer","wTimer")}
            "game"->{theme("skin-mosaic-pro");v["focusGrow"]=2;v["anim"]=true;hide("wPrayer","wCalendar")}
            "night"->{theme("midnight");v["anim"]=false;v["glass"]=1}
            "minimal"->{theme("skin-ivory-lounge");hide("wSystem","wQuick","wMedia","wRecent","wTimer","wCalendar","wAnalog")}
            "saver"->{v["anim"]=false;v["boot"]=false;v["glass"]=0;v["focusGrow"]=0}
            "work"->{theme("skin-ivory-lounge");modules("lifestyle" to true,"prayer" to false,"media" to false);hide("wPrayer","wQuran","wMedia","wContinue");v["anim"]=true;v["focusGrow"]=1}
            "family"->{theme("skin-ivory-lounge");modules("lifestyle" to true,"prayer" to true,"media" to true);hide("wSystem","wQuick","wTimer")}
            "music"->{theme("midnight");modules("lifestyle" to true,"prayer" to false,"media" to true);hide("wPrayer","wQuran","wSystem","wTimer")}
            "travel"->{theme("skin-ivory-lounge");modules("lifestyle" to true,"prayer" to false,"media" to false);hide("wPrayer","wQuran","wSystem","wMedia","wContinue","wTimer")}
            "focus"->{theme("midnight");v["anim"]=false;v["boot"]=false;v["glass"]=0;v["focusGrow"]=0;modules("prayer" to false,"media" to false);hide("wWeather","wPrayer","wQuran","wSystem","wQuick","wMedia","wContinue","wRecent","wTimer","wAnalog")}
            "reading"->{theme("midnight");modules("lifestyle" to true,"prayer" to true,"media" to false);hide("wSystem","wQuick","wMedia","wContinue","wRecent","wTimer")}
            "presentation"->{theme("midnight");v["bigText"]=true;v["anim"]=true;v["glass"]=2;modules("prayer" to false,"media" to false);hide("wPrayer","wQuran","wSystem","wMedia","wContinue","wRecent","wTimer")}
            else->{v["theme"]=0;v["anim"]=true;v["boot"]=true;v["glass"]=1;v["focusGrow"]=1;v["bigText"]=false;modules("lifestyle" to true,"prayer" to true,"news" to false,"sports" to false,"finance" to false,"media" to true)}
        }
        return v
    }
    fun preview(id:String,current:Map<String,Any>,resolved:Map<String,Any>):Preview?{
        if(id !in sceneNames||!current.keys.containsAll(resolved.keys))return null
        val changed=resolved.filter{(k,v)->current[k]!=v}
        return Preview(id,changed.keys.associateWith{current.getValue(it)},changed)
    }
    fun matches(current:Map<String,Any>,expected:Map<String,Any>)=expected.all{(key,value)->current[key]==value}
    val labels=mapOf("theme" to "Tema","glass" to "Cam efekti","anim" to "Animasyon","boot" to "Açılış efekti","focusGrow" to "Odak büyümesi","bigText" to "Büyük yazı","wClock" to "Saat","wWeather" to "Hava durumu","wPrayer" to "Namaz widget'ı","wSystem" to "Sistem kartı","wMedia" to "Medya kartı","wRecent" to "Son uygulamalar","wFav" to "Favoriler","wQuick" to "Hızlı menü","wDock" to "Dock","wAnalog" to "Analog saat","wCalendar" to "Takvim","wTimer" to "Zamanlayıcı","wQuran" to "Kur’an kartı","wContinue" to "Devam et","module.lifestyle" to "Yaşam kartları","module.prayer" to "Dinî modül","module.media" to "Medya modülü","module.news" to "Eski haber anahtarı","module.sports" to "Eski spor anahtarı","module.finance" to "Eski finans anahtarı")
}
