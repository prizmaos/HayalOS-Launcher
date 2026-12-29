package com.hayalos.launcher

/** Only optional decoration/actions are configurable. Playback, source, info and close stay available. */
internal object MediaDetailAppearancePolicy{
    val scales=listOf(100,110,120)
    enum class Template(val title:String) {
        THEME("Temanın düzeni"), POSTER_LEFT("Sol afiş"), POSTER_RIGHT("Sağ afiş"),
        CINEMA("Geniş sinema"), STACKED("Alt alta")
    }
    enum class Density(val title:String) { THEME("Temanın aralığı"), COMPACT("Sıkı"), SPACIOUS("Ferah") }
    data class Settings(
        val showFavorite:Boolean=true,val showWatchlist:Boolean=true,
        val showNavigation:Boolean=true,val showSimilar:Boolean=true,val textScale:Int=100,
        val template:Template=Template.THEME,val density:Density=Density.THEME,val highContrast:Boolean=false
    ){
        fun valid()=textScale in scales
    }
    fun key(profile:String,theme:String)=MediaDetailWindowPolicy.key(profile,theme)?.replace("detail.window.","detail.presentation.")
    fun canCompact(scale:Int)=scale in listOf(100,110)
    fun encode(s:Settings)=listOf(s.showFavorite,s.showWatchlist,s.showNavigation,s.showSimilar,s.textScale,s.template.name,s.density.name,s.highContrast).joinToString("|")
    fun decode(raw:String?):Settings?=runCatching{
        val p=raw?.split('|')?:return@runCatching null
        // Preserve older records with their original theme-derived appearance.
        if(p.size !in setOf(5,7,8))return@runCatching null
        Settings(p[0].toBooleanStrict(),p[1].toBooleanStrict(),p[2].toBooleanStrict(),p[3].toBooleanStrict(),p[4].toInt(),
            if(p.size>=7)Template.valueOf(p[5])else Template.THEME,
            if(p.size>=7)Density.valueOf(p[6])else Density.THEME,
            if(p.size==8)p[7].toBooleanStrict()else false).takeIf{it.valid()}
    }.getOrNull()
}
