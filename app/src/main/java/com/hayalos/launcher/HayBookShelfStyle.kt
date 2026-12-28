package com.hayalos.launcher

internal enum class HayBookShelfStyle(val label:String,val edgeDp:Int){
    THEME("Tema varsayılanı",0),WOOD("Derin ahşap",9),GLASS("Buzlu cam",6),MODERN("Modern raf",4),MINIMAL("Minimal",2);
    companion object{
        fun parse(value:String?):HayBookShelfStyle=entries.firstOrNull{it.name==value}?:THEME
    }
}
