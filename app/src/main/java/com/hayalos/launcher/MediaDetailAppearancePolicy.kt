package com.hayalos.launcher

/** Only optional decoration/actions are configurable. Playback, source, info and close stay available. */
internal object MediaDetailAppearancePolicy{
    val scales=listOf(100,110,120)
    data class Settings(val showFavorite:Boolean=true,val showWatchlist:Boolean=true,val showNavigation:Boolean=true,val showSimilar:Boolean=true,val textScale:Int=100){
        fun valid()=textScale in scales
    }
    fun key(profile:String,theme:String)=MediaDetailWindowPolicy.key(profile,theme)?.replace("detail.window.","detail.presentation.")
    fun canCompact(scale:Int)=scale in listOf(100,110)
    fun encode(s:Settings)=listOf(s.showFavorite,s.showWatchlist,s.showNavigation,s.showSimilar,s.textScale).joinToString("|")
    fun decode(raw:String?):Settings?=runCatching{
        val p=raw?.split('|')?:return@runCatching null
        if(p.size!=5)return@runCatching null
        Settings(p[0].toBooleanStrict(),p[1].toBooleanStrict(),p[2].toBooleanStrict(),p[3].toBooleanStrict(),p[4].toInt()).takeIf{it.valid()}
    }.getOrNull()
}
