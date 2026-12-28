package com.hayalos.launcher

import android.content.Context
import android.media.MediaCodecList
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private data class DeviceCodecReport(
    val claims:Map<String,HayTvDeviceCodecPolicy.Aggregate>,
    val display:DisplayCapabilitiesSnapshot,
    val partial:Boolean
)

private fun scanDeviceCodecs(context:Context):DeviceCodecReport?{
    val codecs=runCatching{MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos}.getOrNull()?:return null
    val types=HayTvDeviceCodecPolicy.video.keys+HayTvDeviceCodecPolicy.audio.keys
    val claims=mutableMapOf<String,MutableList<HayTvDeviceCodecPolicy.Claim>>()
    var partial=false
    val seen=mutableSetOf<Pair<String,String>>()
    // No decoder allocation, media playback or network request.
    codecs.forEach{info->
        val encoder=runCatching{info.isEncoder}.getOrElse{partial=true;return@forEach}
        if(encoder)return@forEach
        if(Build.VERSION.SDK_INT>=29&&runCatching{info.isAlias}.getOrDefault(false))return@forEach
        val hardware=if(Build.VERSION.SDK_INT>=29)runCatching{info.isHardwareAccelerated}.getOrNull()else null
        val declared=runCatching{info.supportedTypes.toList()}.getOrElse{partial=true;emptyList()}
        declared.forEach typeLoop@{raw->
            val mime=raw.lowercase(Locale.ROOT)
            if(mime !in types||!seen.add(info.name to mime))return@typeLoop
            val caps=runCatching{info.getCapabilitiesForType(raw)}.getOrElse{partial=true;null}
            val video=runCatching{caps?.videoCapabilities}.getOrNull()
            val sizes=if(mime in HayTvDeviceCodecPolicy.video)HayTvDeviceCodecPolicy.modes.map{mode->
                if(video==null)null else runCatching{
                    if(!video.isSizeSupported(mode.width,mode.height))false
                    else video.areSizeAndRateSupported(mode.width,mode.height,mode.fps)
                }.getOrNull()
            }else emptyList()
            val channels=if(mime in HayTvDeviceCodecPolicy.audio)runCatching{caps?.audioCapabilities?.maxInputChannelCount}.getOrNull()else null
            claims.getOrPut(mime){mutableListOf()}.add(HayTvDeviceCodecPolicy.Claim(hardware,sizes,channels))
        }
    }
    return DeviceCodecReport(types.associateWith{HayTvDeviceCodecPolicy.combine(claims[it].orEmpty())},readDisplayCapabilities(context),partial)
}

@Composable
internal fun HayTvDeviceCodecPanel(context:Context){
    var scan by remember{mutableIntStateOf(0)}
    var report by remember{mutableStateOf<DeviceCodecReport?>(null)}
    var busy by remember{mutableStateOf(false)}
    var attempted by remember{mutableStateOf(false)}
    LaunchedEffect(scan){
        if(scan==0)return@LaunchedEffect
        busy=true;attempted=true;report=null
        try{report=withContext(Dispatchers.IO){scanDeviceCodecs(context)}}finally{busy=false}
    }
    Text("Cihaz kodek uyumluluğu",fontWeight=FontWeight.Bold)
    Text("Android'in bildirdiği yerel kod çözücü ve ekran yetenekleri; gerçek yayın açılışı, DRM, HDR zinciri veya akıcı oynatma garantisi değildir.",fontSize=11.sp)
    HayTvTextButton(enabled=!busy,onClick={scan++},modifier=Modifier.fillMaxWidth().testTag("hayplayer_device_codecs")){
        Text(if(busy)"Cihaz bilgileri okunuyor…" else if(attempted)"Yeniden incele" else "Cihaz kodeklerini incele")
    }
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(attempted&&!busy&&report==null)Text("Kod çözücü bilgisi okunamadı; destek durumu bilinmiyor.",fontSize=11.sp)
    report?.let{r->
        Text("Ekran: ${r.display.widthPx} × ${r.display.heightPx} • ${"%.1f".format(Locale.ROOT,r.display.refreshRateHz)} Hz",fontSize=12.sp)
        Text("Ekranın bildirdiği HDR: "+r.display.hdrLabels.joinToString(", ").ifBlank{"Bildirilmedi / okunamadı"},fontSize=11.sp)
        if(r.partial)Text("Tarama kısmen sonuçlandı. Okunamayan yetenekler bilinmiyor olarak kalır.",fontSize=11.sp)
        Text("Video kod çözücüleri",fontWeight=FontWeight.SemiBold)
        HayTvDeviceCodecPolicy.video.forEach{(mime,label)->
            val row=r.claims.getValue(mime)
            Text("$label • ${row.count} çözücü • Donanım: ${row.hardware.label}",fontSize=12.sp)
            Text(HayTvDeviceCodecPolicy.modes.mapIndexed{i,m->"${m.label}: ${row.video[i].label}"}.joinToString("  •  "),fontSize=10.sp)
        }
        Text("Ses kod çözücüleri",fontWeight=FontWeight.SemiBold)
        HayTvDeviceCodecPolicy.audio.forEach{(mime,label)->
            val row=r.claims.getValue(mime)
            Text("$label • ${row.count} çözücü • Kanal: ${row.maxChannels?.toString()?:"Bilinmiyor"}",fontSize=11.sp)
        }
        Text("Ses kanal sayısı çözücünün bildirdiği giriş kapasitesidir; hoparlör/HDMI çıkışı ve passthrough ayrı doğrulanmalıdır.",fontSize=10.sp)
    }
}
