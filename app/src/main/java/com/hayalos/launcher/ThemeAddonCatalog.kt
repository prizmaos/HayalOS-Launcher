package com.hayalos.launcher

/** Small built-in, data-only catalogue. No executable, URLs, media, private IDs or external assets. */
internal object ThemeAddonCatalog{
    enum class Area(val label:String){
        CLASSIC_HEADER("Klasik yatay üst menü"),
        HORIZONTAL_DOCK("Yatay dock"),
        HTML_CARDS("Geniş HTML afiş alanı")
    }
    data class Pack(val id:String,val version:Int,val name:String,val description:String,val area:Area,val values:Map<String,Int>)
    private val packs=listOf(
        Pack("clock-quiet",1,"Sade bilgi şeridi","Saat ve hava kutularını biraz sıkıştırır; bağımsız kutu hareketini kapatır.",Area.CLASSIC_HEADER,
            mapOf("top.clock.width" to 1,"top.clock.height" to 1,"top.clock.animation" to 0,"top.weather.width" to 1,"top.weather.height" to 1,"top.weather.animation" to 0)),
        Pack("dock-soft",1,"Yumuşak dock","Yatay dock çerçevesine koyu saydam zemin ve yuvarlak köşe verir.",Area.HORIZONTAL_DOCK,
            mapOf("dock.container.background" to 0xAA172338.toInt(),"dock.container.border" to 0x996FA6D4.toInt(),"dock.container.radius" to 4,"dock.container.width" to 2)),
        Pack("dock-outline",1,"İnce dock çerçevesi","Yatay dock için ince, sade dış çerçeve.",Area.HORIZONTAL_DOCK,
            mapOf("dock.container.background" to 0x332A3548,"dock.container.border" to 0x997C8DA8.toInt(),"dock.container.radius" to 1,"dock.container.width" to 2)),
        Pack("html-banner",1,"Geniş HTML afişleri","Geniş HTML katalog düzeninde afiş genişliğini ve gölgesini değiştirir.",Area.HTML_CARDS,
            mapOf("html.cards.width" to 4,"html.cards.shadow" to 1))
    )
    fun list(areas:Set<Area>):List<Pack> = packs.filter{it.area in areas&&valid(it)}
    fun valid(p:Pack)=p.id.matches(Regex("[a-z0-9-]{1,32}"))&&p.version==1&&
        ThemeAppearancePresetPolicy.validName(p.name)==p.name&&p.values.isNotEmpty()&&p.values.size<=32&&
        p.values.all{(k,v)->PortableThemeAppearancePolicy.portableKey(k,v)}
    fun reviewedValues(theme:String,id:String,areas:Set<Area>):Map<String,Int>?{
        val selected=list(areas).singleOrNull{it.id==id}?:return null
        val encoded=PortableThemeAppearancePolicy.encode(theme,selected.values)?:return null
        val decoded=PortableThemeAppearancePolicy.decode(encoded,theme)?:return null
        return decoded.takeIf{it==selected.values}
    }
}
