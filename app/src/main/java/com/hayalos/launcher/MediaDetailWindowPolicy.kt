package com.hayalos.launcher

/** Opt-in inset detail window. Narrow/short viewports retain the full layout. */
internal object MediaDetailWindowPolicy {
    data class Layout(val canCompact:Boolean,val compact:Boolean,val widthFraction:Float,val heightFraction:Float)
    fun layout(widthDp:Int,heightDp:Int,requested:Boolean):Layout{
        val canCompact=widthDp>=800 && heightDp>=440
        val compact=canCompact&&requested
        return Layout(canCompact,compact,if(compact).80f else .96f,if(compact).82f else .96f)
    }
    fun key(profile:String,theme:String):String?{
        if(profile !in setOf("MAIN","CHILD")||!theme.matches(Regex("[a-zA-Z0-9_-]{1,100}")))return null
        return "detail.window.$profile.$theme"
    }
}
