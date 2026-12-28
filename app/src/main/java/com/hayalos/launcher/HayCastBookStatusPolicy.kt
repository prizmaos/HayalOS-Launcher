package com.hayalos.launcher

/** Coarse PDF navigation metadata only. Never carries title, file, text or note. */
internal object HayCastBookStatusPolicy {
    data class Page(val page:Int,val total:Int)
    fun visible(active:Boolean,owner:Boolean,format:String,index:Int,total:Int):Page?=
        if(active&&owner&&format=="pdf"&&total in 1..100_000&&index in 0 until total)Page(index+1,total)else null
}
