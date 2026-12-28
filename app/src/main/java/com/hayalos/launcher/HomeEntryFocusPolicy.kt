package com.hayalos.launcher

internal object HomeEntryFocusPolicy {
    enum class Mode(val label:String){DEFAULT("Varsayılan"),TOP("Üst menü"),DOCK("Dock"),CONTINUE("İzlemeye devam"),LAST("Son ana ekran odağı")}
    private val fixed=setOf("top_nav","nova_navigation","scenic_navigation","premium_shortcuts","dock","continue_shelf","scenic_featured_posters")
    fun isHomeSection(section:String)=section in fixed || section.startsWith("shelf_")&&section.contains('_')&&section.length<=150&&!section.contains("dialog",ignoreCase=true)
    fun sections(mode:Mode,last:String?):List<String> = when(mode){
        Mode.DEFAULT->emptyList()
        Mode.TOP->listOf("top_nav","nova_navigation","scenic_navigation","premium_shortcuts")
        Mode.DOCK->listOf("dock")
        Mode.CONTINUE->listOf("continue_shelf","scenic_featured_posters")
        Mode.LAST->listOfNotNull(last?.takeIf(::isHomeSection))
    }
}
