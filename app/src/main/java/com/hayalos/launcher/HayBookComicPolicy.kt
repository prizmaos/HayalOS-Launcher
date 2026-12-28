package com.hayalos.launcher

import java.security.MessageDigest

/** CBZ page order and non-destructive, bounded bitmap viewport. Logical page indices remain unchanged. */
internal object HayBookComicPolicy {
    val zoomLevels=listOf(100,150,200)
    data class View(val rtl:Boolean=false,val zoom:Int=100,val x:Int=1,val y:Int=1){
        fun valid()=zoom in zoomLevels&&x in 0..2&&y in 0..2
    }
    data class Geometry(val x:Int,val y:Int,val width:Int,val height:Int)
    fun visualPages(first:Int,spread:Boolean,rtl:Boolean)=
        if(!spread)listOf(first) else if(rtl)listOf(first+1,first) else listOf(first,first+1)
    fun physicalDelta(delta:Int,rtl:Boolean)=if(rtl)-delta else delta
    fun geometry(width:Int,height:Int,view:View):Geometry?{
        if(width<=0||height<=0||!view.valid())return null
        val w=(width.toLong()*100/view.zoom).toInt().coerceAtLeast(1)
        val h=(height.toLong()*100/view.zoom).toInt().coerceAtLeast(1)
        return Geometry(((width-w).toLong()*view.x/2).toInt(),((height-h).toLong()*view.y/2).toInt(),w,h)
    }
    fun key(profile:String,book:String):String?{
        if(profile !in setOf("MAIN","CHILD")||book.isBlank()||book.length>256)return null
        val hash=MessageDigest.getInstance("SHA-256").digest(book.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it.toInt() and 255)}
        return "comic.view.$profile.$hash"
    }
    fun encode(view:View)="${view.rtl},${view.zoom},${view.x},${view.y}"
    fun decode(raw:String?):View=runCatching{
        val p=raw?.split(',')?:return@runCatching View()
        require(p.size==4&&p[0] in setOf("true","false"))
        View(p[0]=="true",p[1].toInt(),p[2].toInt(),p[3].toInt()).takeIf{it.valid()}?:View()
    }.getOrDefault(View())
}
