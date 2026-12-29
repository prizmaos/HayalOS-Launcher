package com.hayalos.launcher

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.roundToInt

internal object HayTvCinemaAmbientPolicy{
    /** Average only coarse colors from actual sample. No pixel array is retained after calculation. */
    fun swatch(pixels:IntArray):Int?{
        var r=0L;var g=0L;var b=0L;var count=0
        pixels.forEach{px->
            val red=px shr 16 and 255;val green=px shr 8 and 255;val blue=px and 255
            // No black letterbox or transparent pixels in the average.
            if((px ushr 24)>0&&maxOf(red,green,blue)>24){r+=red;g+=green;b+=blue;count++}
        }
        if(count==0)return null
        fun coarse(value:Long)=((value/count/16)*16).toInt().coerceIn(0,208)
        return (0xFF shl 24) or (coarse(r) shl 16) or (coarse(g) shl 8) or coarse(b)
    }
}
internal data class HayTvAmbientState(val color:Color?=null,val status:String="Sinema ortam rengi kapalı")
private suspend fun sampleCinemaSurface(surface:SurfaceView):Int?=suspendCancellableCoroutine{continuation->
    if(!surface.isAttachedToWindow||!surface.holder.surface.isValid||surface.width<16||surface.height<16){continuation.resume(null);return@suspendCancellableCoroutine}
    val bitmap=Bitmap.createBitmap(16,16,Bitmap.Config.ARGB_8888)
    try{
        PixelCopy.request(surface,bitmap,{result->
            val color=try{
                if(result==PixelCopy.SUCCESS&&continuation.isActive){
                    val pixels=IntArray(16*16);bitmap.getPixels(pixels,0,16,0,0,16,16)
                    try{HayTvCinemaAmbientPolicy.swatch(pixels)}finally{pixels.fill(0)}
                }else null
            }catch(_:Exception){null}finally{bitmap.recycle()}
            if(continuation.isActive)continuation.resume(color)
        },Handler(Looper.getMainLooper()))
    }catch(_:Exception){bitmap.recycle();if(continuation.isActive)continuation.resume(null)}
}
@Composable internal fun rememberHayTvCinemaAmbient(surface:SurfaceView?,scope:String,enabled:Boolean,eligible:()->Boolean):HayTvAmbientState{
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var foreground by remember(lifecycle){mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    DisposableEffect(lifecycle){
        val observer=LifecycleEventObserver{_,_->foreground=lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)}
        lifecycle.addObserver(observer);onDispose{lifecycle.removeObserver(observer)}
    }
    val currentScope=rememberUpdatedState(scope)
    val canSample=rememberUpdatedState(eligible)
    var state by remember(surface,scope,enabled,foreground){mutableStateOf(HayTvAmbientState())}
    LaunchedEffect(surface,scope,enabled,foreground){
        state=HayTvAmbientState(status=if(enabled)"Uygun yerel video karesi bekleniyor"else "Sinema ortam rengi kapalı")
        if(surface==null||!enabled||!foreground)return@LaunchedEffect
        fun fresh()=currentScope.value==scope&&canManageHayTvSources(context)&&canSample.value()&&lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        while(fresh()){
            val color=sampleCinemaSurface(surface)
            if(!fresh())break
            state=if(color!=null)HayTvAmbientState(Color(color),"Gerçek kareden ortam rengi")else HayTvAmbientState(status="Bu kare / yüzey renk örneği sunmuyor")
            delay(2000)
        }
        state=HayTvAmbientState(status="Örnekleme beklemede")
    }
    return if(enabled&&foreground&&canSample.value())state else state.copy(color=null)
}

internal object HayTvArchiveTimelinePolicy{
    fun valid(position:Long,duration:Long,seekable:Boolean)=seekable&&duration>0L&&position in 0L..duration
    fun target(fraction:Float,duration:Long):Long?=if(fraction.isFinite()&&duration>0L)(fraction.coerceIn(0f,1f)*duration.toDouble()).toLong().coerceIn(0L,duration)else null
    fun clock(ms:Long):String{val seconds=ms.coerceAtLeast(0)/1000;return "%02d:%02d:%02d".format(java.util.Locale.ROOT,seconds/3600,seconds/60%60,seconds%60)}
}
@Composable internal fun HayTvArchiveTimelinePanel(scope:Any,title:String,position:Long,duration:Long,seekable:Boolean,onSeek:(Long)->Boolean,onLive:()->Unit){
    var draft by remember(scope,duration){mutableStateOf<Long?>(null)}
    var status by remember(scope){mutableStateOf("")}
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
        Text("Arşiv • "+title.take(120),fontSize=12.sp,maxLines=2)
        if(seekable&&duration>0L){
            val selected=draft?:position.coerceIn(0L,duration)
            Text("Gerçek oynatıcı: "+HayTvArchiveTimelinePolicy.clock(position)+" / "+HayTvArchiveTimelinePolicy.clock(duration),fontSize=11.sp)
            HayTvSlider(value=(selected.toDouble()/duration).toFloat().coerceIn(0f,1f),
                onValueChange={draft=HayTvArchiveTimelinePolicy.target(it,duration)},valueRange=0f..1f)
            if(draft!=null){
                Text("Seçili konum: "+HayTvArchiveTimelinePolicy.clock(selected),fontSize=11.sp)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    HayTvTextButton(modifier=Modifier.weight(1f),onClick={
                        status=if(onSeek(selected))"Arşiv konumuna gidildi."else "Arşiv veya sarma yeteneği değişti."
                        draft=null
                    }){Text("Bu konuma git")}
                    HayTvTextButton(modifier=Modifier.weight(1f),onClick={draft=null}){Text("Vazgeç")}
                }
            }
        }else Text("Sağlayıcı zaman çizelgesi / sarma desteği sunmuyor.",fontSize=11.sp)
        HayTvTextButton(modifier=Modifier.fillMaxWidth(),onClick=onLive){Text("Canlı yayına dön")}
        if(status.isNotBlank())Text(status,fontSize=11.sp)
    }
}
internal object HayTvSubtitleInsetPolicy{
    fun padding(width:Int,height:Int,scale:Float):Pair<Int,Int>{
        val safe=if(scale.isFinite())scale.coerceIn(.75f,1f)else 1f
        val fraction=(1f-safe)/2
        return ((width.coerceAtLeast(0)*fraction).roundToInt()) to ((height.coerceAtLeast(0)*fraction).roundToInt())
    }
}
