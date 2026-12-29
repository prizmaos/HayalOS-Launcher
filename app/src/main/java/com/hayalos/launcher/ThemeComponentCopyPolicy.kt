package com.hayalos.launcher

/** Only component appearance and discrete size fields known to exist in the target renderer. */
internal object ThemeComponentCopyPolicy{
    fun compatible(values:Map<String,Int>,areas:Set<ThemeAddonCatalog.Area>):Map<String,Int> =
        values.filter{(key,value)->
            val element=key.substringBeforeLast('.')
            PortableThemeAppearancePolicy.portableKey(key,value)&&when(element){
                "top.clock","top.weather","top.prayer","top.adhan"->ThemeAddonCatalog.Area.CLASSIC_HEADER in areas
                "dock.container","dock.home"->ThemeAddonCatalog.Area.HORIZONTAL_DOCK in areas
                "html.cards"->ThemeAddonCatalog.Area.HTML_CARDS in areas
                else->false
            }
        }
    fun select(values:Map<String,Int>,components:Set<String>):Map<String,Int> =
        values.filterKeys{it.substringBeforeLast('.') in components}
}
