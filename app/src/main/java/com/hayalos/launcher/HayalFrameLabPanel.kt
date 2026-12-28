package com.hayalos.launcher

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.util.Locale

private fun perfActivity(context:Context):ComponentActivity?{
    var c:Context?=context
    repeat(12){
        if(c is ComponentActivity)return c as ComponentActivity
        val next=(c as? ContextWrapper)?.baseContext
        if(next==null||next===c)return null
        c=next
    }
    return null
}

/** User-started local frame sample, scoped to the actual HayalOS Activity window. */
@Composable internal fun HayalFrameLabPanel(context:Context){
    val activity=remember(context){perfActivity(context)}
    val owner=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    var request by remember{mutableIntStateOf(0)}
    var running by remember{mutableStateOf(false)}
    var result by remember{mutableStateOf<HayalFrameMetricPolicy.Result?>(null)}
    var error by remember{mutableStateOf("")}
    val supported=Build.VERSION.SDK_INT>=24&&activity!=null
    DisposableEffect(activity){
        val observer=LifecycleEventObserver{_,event->
            if(event==Lifecycle.Event.ON_STOP&&running){request=0;running=false;error="Ekran arka plana geçti; örnek iptal edildi."}
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose{activity?.lifecycle?.removeObserver(observer)}
    }
    LaunchedEffect(owner){if(!owner){request=0;result=null;running=false}}
    LaunchedEffect(request,owner){
        if(request==0||!owner||!supported||activity==null)return@LaunchedEffect
        if(!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)){error="Uygulama ön planda değil.";request=0;return@LaunchedEffect}
        val collector=HayalFrameMetricPolicy.Collector()
        val thread=runCatching{HandlerThread("hayal-frame-lab").apply{start()}}.getOrElse{error="Ölçüm işçisi başlatılamadı.";return@LaunchedEffect}
        val listener=Window.OnFrameMetricsAvailableListener{_,metrics,dropped->
            collector.add(metrics.getMetric(FrameMetrics.TOTAL_DURATION),metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME)==1L,dropped)
        }
        var registered=false
        var complete=false
        running=true;result=null;error=""
        try{
            activity.window.addOnFrameMetricsAvailableListener(listener,Handler(thread.looper))
            registered=true
            delay(10000L)
            complete=AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }catch(cancel:CancellationException){throw cancel}
        catch(_:Exception){error="Cihaz kare ölçümünü başlatamadı."}
        finally{
            if(registered)runCatching{activity.window.removeOnFrameMetricsAvailableListener(listener)}
            val sample=collector.finish()
            thread.quitSafely()
            if(complete&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN)result=sample
            running=false
        }
    }
    Panel(Modifier.fillMaxWidth(),"Gerçek kare süresi ölçümü"){
        Text("10 saniye • HayalOS penceresinin gerçek Android kare süreleri. Ölçüm sırasında kaydırabilir veya kumandayla hareket edebilirsin. İlk çizim kareleri hariç, en çok 600 örnek; sonuç yalnız bu oturumda kalır.",color=Ink.muted,fontSize=11.sp)
        if(!supported)Text("Cihazda Window FrameMetrics kullanılamıyor.",color=Ink.muted,fontSize=12.sp)
        else if(!owner)Text("Ölçümü yalnız ana kullanıcı başlatabilir.",color=Ink.muted,fontSize=12.sp)
        else if(running){
            Text("Ölçüm sürüyor…",color=Ink.text,fontSize=12.sp)
            GlassButton("İptal",Icons.Rounded.Close){request=0;running=false}
        }else GlassButton("10 sn ölç",Icons.Rounded.Speed){
            if(AdvancedPrefs.get(context).profile==HayalProfile.MAIN){request=if(request==Int.MAX_VALUE)1 else request+1}
        }
        result?.let{sample->
            Text("${sample.count} ölçülen kare • Kaçırılan ölçüm bildirimi: ${sample.missedCallbacks}",color=Ink.text,fontSize=12.sp)
            if(sample.p50Ms!=null&&sample.p95Ms!=null)Text("p50: "+String.format(Locale.ROOT,"%.1f ms",sample.p50Ms)+" • p95: "+String.format(Locale.ROOT,"%.1f ms",sample.p95Ms),color=Ink.text,fontSize=13.sp)
            else Text("Karşılaştırma için en az 5 gerçek kare gerekir.",color=Ink.muted,fontSize=11.sp)
            if(sample.capped)Text("600 örnek sınırına ulaşıldı.",color=Ink.muted,fontSize=11.sp)
            Text("Kaçırılan bildirim sayısı düşen ekran karesi sayısı değildir; bu sonuç sistem genelini veya açılışı ölçmez.",color=Ink.muted,fontSize=11.sp)
        }
        if(error.isNotBlank())Text(error,color=Ink.muted,fontSize=11.sp)
    }
}
