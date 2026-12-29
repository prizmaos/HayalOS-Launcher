package com.hayalos.launcher

/** Image palette suggestions are explicitly applied to stable renderer keys, not individual media IDs. */
internal object WallpaperAppearancePalettePolicy{
    val shelves=linkedMapOf("movie" to "Film kategorileri","series" to "Dizi kategorileri","live" to "TV kategorileri",
        "radio" to "Radyo kategorileri","favorite_tv" to "Favori TV kategorileri","favorite_radio" to "Favori radyo kategorileri")
    const val DOCK="dock.container"
    fun proposals(swatch:WallpaperPalettePolicy.Swatch):Map<String,Int>{
        val rgb=swatch.argb or (0xFF shl 24)
        val ink=ThemeContrastPolicy.evaluate(rgb,0xFFFFFFFF.toInt(),rgb).recommendedForeground
        val values=linkedMapOf<String,Int>()
        shelves.keys.forEach{ id->
            values["shelf-palette.$id.background"]=rgb
            values["shelf-palette.$id.foreground"]=ink
        }
        values["$DOCK.background"]=(rgb and 0x00FFFFFF) or (0x44 shl 24)
        values["$DOCK.border"]=rgb
        return values
    }
    fun label(component:String)=if(component==DOCK)"Dock rengi ve çerçevesi" else shelves[component.removePrefix("shelf-palette.") ]?:component
    fun effective(individual:Int,individualChanged:Boolean,shared:Int,sharedChanged:Boolean):Int?=
        if(individualChanged)individual else if(sharedChanged)shared else null
}
