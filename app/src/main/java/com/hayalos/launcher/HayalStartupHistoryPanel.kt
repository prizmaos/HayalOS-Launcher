package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable internal fun HayalStartupHistoryPanel(context:Context){
    val allowed=HayalStartupHistory.allowed(context)
    var revision by remember{mutableIntStateOf(0)}
    val enabled=remember(allowed,revision){HayalStartupHistory.enabled(context)}
    val rows=remember(allowed,revision){HayalStartupHistory.read(context)}
    var confirm by remember{mutableStateOf(false)}
    Panel(Modifier.fillMaxWidth(),"Yerel açılış geçmişi"){
        Text("Activity başlangıcından ilk içerik çizim çağrısına kadar. Gerçek görüntünün ekrana ulaştığını veya ana ekranın kullanılabilir olduğunu ölçmez. Son 30 gün, en çok 30 ölçüm; veri cihazda.",color=Ink.muted,fontSize=11.sp)
        if(!allowed)Text("Yalnız ana kullanıcı.",color=Ink.muted,fontSize=11.sp)
        else{
            GlassButton(if(enabled)"Yeni ölçümler açık" else "Yeni ölçümler kapalı",Icons.Rounded.Speed,selected=enabled){
                if(HayalStartupHistory.changeEnabled(context,!enabled))revision++
            }
            if(enabled)Text("Bir sonraki Activity açılışında ölçüm alınır; geçmiş açılışlar sonradan hesaplanmaz.",color=Ink.muted,fontSize=11.sp)
            if(rows==null)Text("Geçmiş okunamadı; mevcut veri korunur.",color=Ink.muted,fontSize=11.sp)
            else{
                HayalStartupHistoryPolicy.Kind.entries.forEach{kind->
                    val matching=rows.filter{it.kind==kind};val summary=HayalStartupHistoryPolicy.summary(matching)
                    Text("${kind.label} • ${matching.size} örnek",color=Ink.text,fontSize=12.sp)
                    if(summary!=null)Text("p50: ${summary.p50Ms} ms • p95: ${summary.p95Ms} ms",color=Ink.text,fontSize=12.sp)
                    else Text("En az 5 ölçüm gerekli.",color=Ink.muted,fontSize=11.sp)
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    GlassButton("Yenile",Icons.Rounded.Refresh,Modifier.weight(1f)){revision++}
                    if(rows.isNotEmpty())GlassButton("Geçmişi sil",Icons.Rounded.Delete,Modifier.weight(1f)){confirm=true}
                }
            }
        }
    }
    if(confirm&&allowed){
        HayalDialogFocusGuard("perf_startup_clear")
        AlertDialog(onDismissRequest={confirm=false},title={Text("Açılış geçmişini sil")},text={Text("Yalnız yerel ölçüm geçmişi silinir. Uygulama ve ayarlar korunur.")},
            confirmButton={TextButton(onClick={if(HayalStartupHistory.clear(context))revision++;confirm=false}){Text("Sil")}},
            dismissButton={TextButton(onClick={confirm=false}){Text("Vazgeç")}})
    }
}
