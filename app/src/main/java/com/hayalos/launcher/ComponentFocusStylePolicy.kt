package com.hayalos.launcher

internal object ComponentFocusStylePolicy{
    enum class Group(val label:String){HEADER("Üst menü"),DOCK("Dock"),SHELF("Medya rafları"),CONTINUE("Devam et"),HERO("Büyük afiş")}
    enum class Curve(val label:String){ORIGINAL("Tema varsayılanı"),TWEEN("Yumuşak geçiş"),SPRING("Yay hareketi")}
    enum class Mark(val label:String){INHERIT("Tema"),OUTLINE("Çerçeve"),LINE("Alt çizgi"),TINT("Hafif renk")}
    enum class State(val label:String){FOCUS("Odak"),SELECTED("Seçili"),PRESSED("Basılı"),HOVER("Üzerinde")}
    data class Settings(
        val curve:Curve=Curve.ORIGINAL,val millis:Int=180,val delay:Int=0,val damping:Int=90,
        val focus:Mark=Mark.INHERIT,val selected:Mark=Mark.INHERIT,val pressed:Mark=Mark.INHERIT,val hover:Mark=Mark.INHERIT
    ){
        fun valid()=millis in setOf(90,180,300)&&delay in setOf(0,30,60)&&damping in setOf(75,90,100)
        fun mark(state:State)=when(state){State.FOCUS->focus;State.SELECTED->selected;State.PRESSED->pressed;State.HOVER->hover}
        fun withMark(state:State,mark:Mark)=when(state){State.FOCUS->copy(focus=mark);State.SELECTED->copy(selected=mark);State.PRESSED->copy(pressed=mark);State.HOVER->copy(hover=mark)}
    }
    fun group(section:String,region:String,explicit:Group?):Group?{
        if(section.contains("dialog",true)||section.contains("popup",true))return null
        if(explicit!=null)return explicit
        return when{
            region=="header"||region=="headerToggle"||section in setOf("top_nav","nova_navigation","premium_navigation","scenic_navigation","scenic_nav","premium_nav")->Group.HEADER
            section=="dock"||section.startsWith("dock_")->Group.DOCK
            section=="continue_shelf"||section.startsWith("continue_")->Group.CONTINUE
            section.startsWith("shelf_")||section.startsWith("web_shelf_")->Group.SHELF
            else->null
        }
    }
    fun state(enabled:Boolean,focused:Boolean,selected:Boolean,pressed:Boolean,hovered:Boolean):State?=when{
        !enabled->null
        pressed->State.PRESSED
        focused->State.FOCUS
        selected->State.SELECTED
        hovered->State.HOVER
        else->null
    }
    fun encode(s:Settings)=if(s.valid())listOf(s.curve.name,s.millis,s.delay,s.damping,s.focus.name,s.selected.name,s.pressed.name,s.hover.name).joinToString("|")else null
    fun decode(raw:String):Settings?=runCatching{
        val p=raw.split("|");require(p.size==8)
        Settings(Curve.valueOf(p[0]),p[1].toInt(),p[2].toInt(),p[3].toInt(),Mark.valueOf(p[4]),Mark.valueOf(p[5]),Mark.valueOf(p[6]),Mark.valueOf(p[7]))
            .takeIf{it.valid()&&encode(it)==raw}
    }.getOrNull()
}
