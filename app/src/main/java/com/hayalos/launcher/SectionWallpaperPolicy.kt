package com.hayalos.launcher

/** Theme-local, optional offline artwork. No remote URI or user data is stored. */
internal object SectionWallpaperPolicy {
    val sections=linkedMapOf("home" to "Ana sayfa","apps" to "Uygulamalar","settings" to "Ayarlar","haycast" to "HayCast","haybook" to "HayBook kitaplığı","haytv" to "HayPlayer çerçevesi")
    val opacities=listOf(15,25,35,45)
    data class Choice(val enabled:Boolean=false,val art:GalleryArt=GalleryArt.HORIZON,val palette:GalleryPalette=GalleryPalette.THEME,val opacity:Int=25){
        fun valid()=art!=GalleryArt.ALL&&opacity in opacities
        fun uri()=if(enabled&&valid())"hayal-art://gallery/${art.name}/${palette.name}" else null
    }
    fun section(route:String):String?=when(route){
        "phone_edit"->"haycast"
        "iptv","iptv_settings"->"haytv"
        "theme_settings"->"settings"
        else->route.takeIf{it in sections}
    }
    fun key(theme:String,section:String):String?=
        if(theme.matches(Regex("[a-zA-Z0-9_-]{1,100}"))&&section in sections)"scene.$theme.$section" else null
    fun encode(choice:Choice)=listOf(choice.enabled.toString(),choice.art.name,choice.palette.name,choice.opacity.toString()).joinToString("|")
    fun decode(raw:String):Choice?=runCatching{
        val parts=raw.split('|')
        require(parts.size==4)
        Choice(parts[0].toBooleanStrict(),GalleryArt.valueOf(parts[1]),GalleryPalette.valueOf(parts[2]),parts[3].toInt()).takeIf{it.valid()}
    }.getOrNull()
}
