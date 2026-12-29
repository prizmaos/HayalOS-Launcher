package com.hayalos.launcher

/** Presentation only; measured hitboxes never move with cover decoration. */
internal object HayBookShelfMaterialPolicy{
    data class Material(val depth:Boolean,val corner:Int,val shadow:Int,val reflection:Boolean,val border:Boolean)
    fun material(style:HayBookShelfStyle,legacy:Boolean):Material=when(style){
        HayBookShelfStyle.THEME->Material(legacy,if(legacy)3 else 8,if(legacy)6 else 0,false,true)
        HayBookShelfStyle.WOOD->Material(true,4,5,false,true)
        HayBookShelfStyle.GLASS->Material(false,12,3,true,true)
        HayBookShelfStyle.MODERN->Material(false,6,2,false,true)
        HayBookShelfStyle.MINIMAL->Material(false,4,0,false,false)
    }
    fun angle(style:HayBookShelfStyle,legacy:Boolean,flat:Boolean,motion:Boolean,focused:Boolean,index:Int):Pair<Float,Float>{
        if(!material(style,legacy).depth||flat||!motion||focused)return 0f to 0f
        return (if(index%3==1)-12f else 8f) to (if(index%4==0)-2.5f else if(index%4==3)2f else 0f)
    }
}
