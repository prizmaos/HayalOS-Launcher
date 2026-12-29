package com.hayalos.launcher

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs

/** Window-only reversible brightness request, not system brightness or a guaranteed TV panel output. */
internal object HayTvNightBrightnessPolicy {
    fun normalize(value:Float)=if(value.isFinite())value.coerceIn(.15f,.75f) else .35f
    fun owns(actual:Float,requested:Float)=actual.isFinite()&&abs(actual-requested)<.001f
}
private fun hayTvBrightnessActivity(context:Context):Activity?{
    var current=context
    repeat(8){
        if(current is Activity)return current as Activity
        val next=(current as? ContextWrapper)?.baseContext?:return null
        if(next===current)return null
        current=next
    }
    return null
}
@Composable internal fun rememberHayTvNightBrightness(context:Context,enabled:Boolean,level:Float):String{
    val activity=remember(context){hayTvBrightnessActivity(context)}
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var status by remember{mutableStateOf("Ekran parlaklığı değiştirilmedi")}
    val requested=HayTvNightBrightnessPolicy.normalize(level)
    DisposableEffect(activity,lifecycle,enabled,requested){
        val window=activity?.window
        var previous:Float?=null
        fun restore(){
            val saved=previous?:return
            previous=null
            if(window!=null)runCatching{
                val attrs=window.attributes
                if(HayTvNightBrightnessPolicy.owns(attrs.screenBrightness,requested)){
                    attrs.screenBrightness=saved;window.attributes=attrs
                }
            }
            status="Pencere parlaklığı isteği bırakıldı"
        }
        fun apply(){
            if(!enabled||!canManageHayTvSources(context)||!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)||window==null){
                restore();return
            }
            if(previous!=null)return
            val success=runCatching{
                val attrs=window.attributes
                previous=attrs.screenBrightness
                attrs.screenBrightness=requested;window.attributes=attrs
                HayTvNightBrightnessPolicy.owns(window.attributes.screenBrightness,requested)
            }.getOrDefault(false)
            if(success)status="Android pencere isteği uygulandı; TV paneli görmezden gelebilir"
            else{restore();status="Cihaz pencere isteğini uygulamadı"}
        }
        val observer=LifecycleEventObserver{_,event->
            if(event==Lifecycle.Event.ON_RESUME)apply()
            else if(event==Lifecycle.Event.ON_PAUSE||event==Lifecycle.Event.ON_STOP)restore()
        }
        lifecycle.addObserver(observer)
        if(enabled)apply()else status="Ekran parlaklığı değiştirilmedi"
        onDispose{lifecycle.removeObserver(observer);restore()}
    }
    return status
}
