package com.hayalos.launcher

internal object ShelfCategoryStylePolicy{
    enum class Position(val label:String){ABOVE("Kartların üstü"),BELOW("Kartların altı")}
    enum class Marker(val label:String){INHERIT("Tema"),TRAVEL("Hareketli"),STATIC("Sabit"),OFF("Çizgi yok")}
    enum class Edge(val label:String){BOTTOM("Alt kenar"),TOP("Üst kenar")}
    data class Style(val position:Position=Position.ABOVE,val marker:Marker=Marker.INHERIT,val edge:Edge=Edge.BOTTOM,
        val duration:Int=0,val delay:Int=0,val thickness:Int=2){
        fun valid()=duration in setOf(0,120,200,320)&&delay in setOf(0,30,60)&&thickness in 1..4
    }
    data class Render(val measuredMarker:Boolean,val animated:Boolean,val fallbackChip:Boolean,val duration:Int,val delay:Int,val thickness:Int,val top:Boolean)
    fun render(style:Style,globalIndicator:Boolean,globalDuration:Int,motion:Boolean):Render{
        val s=style.takeIf{it.valid()}?:Style()
        val measured=when(s.marker){Marker.INHERIT->globalIndicator&&motion;Marker.TRAVEL,Marker.STATIC->true;Marker.OFF->false}
        val animated=measured&&motion&&s.marker!=Marker.STATIC
        val fallback=s.marker!=Marker.OFF&&!measured
        return Render(measured,animated,fallback,if(s.duration==0)globalDuration else s.duration,s.delay,s.thickness,s.edge==Edge.TOP)
    }
    fun encode(s:Style)=if(s.valid())listOf(s.position.name,s.marker.name,s.edge.name,s.duration,s.delay,s.thickness).joinToString("|")else null
    fun decode(raw:String):Style?=runCatching{
        val p=raw.split('|');require(p.size==6)
        Style(Position.valueOf(p[0]),Marker.valueOf(p[1]),Edge.valueOf(p[2]),p[3].toInt(),p[4].toInt(),p[5].toInt()).takeIf{it.valid()&&encode(it)==raw}
    }.getOrNull()
}
