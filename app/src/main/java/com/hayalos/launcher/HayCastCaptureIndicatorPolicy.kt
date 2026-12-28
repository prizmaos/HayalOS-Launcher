package com.hayalos.launcher

internal object HayCastCaptureIndicatorPolicy {
    enum class Action(val title:String){RECORDING("Ekran kaydı"),SHARING("Ekran paylaşımı")}
    fun actions(recording:Boolean,sharing:Boolean)=buildList{
        if(recording)add(Action.RECORDING)
        if(sharing)add(Action.SHARING)
    }
}
