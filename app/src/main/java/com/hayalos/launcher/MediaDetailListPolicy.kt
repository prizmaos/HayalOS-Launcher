package com.hayalos.launcher

/** Preserve original owner keys; child never inherits owner's private lists. */
internal object MediaDetailListPolicy {
    fun key(profile:String,flag:String,item:String):String?{
        if(flag !in setOf("fav","watch")||item.isBlank()||item.length>2048)return null
        return when(profile){
            "MAIN"->"$flag.$item"
            "CHILD"->"child.$flag.$item"
            else->null
        }
    }
}
