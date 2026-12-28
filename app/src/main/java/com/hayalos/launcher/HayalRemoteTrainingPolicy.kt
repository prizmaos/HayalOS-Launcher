package com.hayalos.launcher

internal object HayalRemoteTrainingPolicy{
    data class Tile(val id:String,val label:String)
    val tiles=listOf(
        Tile("home","Ana sayfa"),Tile("apps","Uygulamalar"),Tile("settings","Ayarlar"),
        Tile("book","HayBook"),Tile("player","HayPlayer"),Tile("cast","HayCast"),
        Tile("search","Ara"),Tile("notice","Bildirimler"),Tile("help","Yardım")
    )
    private val targets=listOf("settings","player","cast")
    data class State(val step:Int=0,val mistakes:Int=0){val complete get()=step>=targets.size}
    fun target(state:State):Tile?=targets.getOrNull(state.step)?.let{id->tiles.single{it.id==id}}
    fun press(state:State,tile:String):State{
        if(state.complete||tiles.none{it.id==tile})return state
        return if(tile==target(state)?.id)state.copy(step=state.step+1)
        else state.copy(mistakes=(state.mistakes+1).coerceAtMost(99))
    }
    val total get()=targets.size
}
