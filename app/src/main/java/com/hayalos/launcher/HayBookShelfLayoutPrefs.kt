package com.hayalos.launcher

/** Scoped optional geometry for actual book shelves; default = approved theme layout. */
internal data class HayBookShelfLayoutPrefs(val width:Int=100,val height:Int=100,
    val favorites:Boolean=true,val children:Boolean=true,val heritage:Boolean=true,val suggested:Boolean=true,
    val order:List<String> = DEFAULT_ORDER){
    companion object{val DEFAULT_ORDER=listOf("favorites","suggested","children","heritage")}
    fun valid()=width in setOf(85,100,115)&&height in setOf(85,100,115)&&order.size==4&&order.toSet()==DEFAULT_ORDER.toSet()
    fun move(id:String,delta:Int):HayBookShelfLayoutPrefs{
        val at=order.indexOf(id);val to=at+delta
        if(at<0||delta !in setOf(-1,1)||to !in order.indices)return this
        val next=order.toMutableList();next.removeAt(at);next.add(to,id);return copy(order=next)
    }
    fun columns(default:Int,wide:Boolean):Int=if(!wide||width==100)default else
        (default+if(width==85)1 else -1).coerceIn(2,7)
    fun widthFactor()=width/100f
    fun heightFactor()=height/100f
}
