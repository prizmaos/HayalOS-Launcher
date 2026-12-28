package com.hayalos.launcher

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Process
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale

internal object NetworkRatePolicy {
    data class Sample(val elapsedMs: Long, val rx: Long, val tx: Long, val network: Long?)
    data class Rate(val rxBytesSec: Double,val txBytesSec: Double)
    fun delta(previous:Sample?, current:Sample): Rate? {
        if (previous==null || previous.network==null || previous.network!=current.network) return null
        if (previous.elapsedMs<0 || current.elapsedMs<=previous.elapsedMs) return null
        val dt=current.elapsedMs-previous.elapsedMs
        if (dt !in 500L..10_000L || previous.rx<0 || previous.tx<0 || current.rx<previous.rx || current.tx<previous.tx) return null
        return Rate((current.rx-previous.rx)*1000.0/dt, (current.tx-previous.tx)*1000.0/dt)
    }
    fun append(history:List<Rate>,rate:Rate):List<Rate> = (history+rate).takeLast(30)
}

private data class NetworkLabSnapshot(
    val sample: NetworkRatePolicy.Sample,
    val available: Boolean,
    val validated: Boolean,
    val captivePortal: Boolean,
    val metered: Boolean,
    val downstreamEstimate: Int?,
    val upstreamEstimate: Int?
)

private fun readNetworkLab(context:Context):NetworkLabSnapshot {
    val manager=context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val network=runCatching{manager?.activeNetwork}.getOrNull()
    val capabilities=runCatching{network?.let{manager?.getNetworkCapabilities(it)}}.getOrNull()
    val identity=runCatching{network?.networkHandle}.getOrNull()
    val rx=TrafficStats.getUidRxBytes(Process.myUid())
    val tx=TrafficStats.getUidTxBytes(Process.myUid())
    return NetworkLabSnapshot(
        NetworkRatePolicy.Sample(SystemClock.elapsedRealtime(),rx,tx,identity),
        capabilities!=null,
        capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)==true,
        capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)==true,
        runCatching{manager?.isActiveNetworkMetered==true}.getOrDefault(false),
        capabilities?.linkDownstreamBandwidthKbps?.takeIf{it>0},
        capabilities?.linkUpstreamBandwidthKbps?.takeIf{it>0}
    )
}

private fun rateText(bytesSec:Double?):String=when {
    bytesSec==null -> "ölçülmedi"
    bytesSec<1024 -> "%.0f B/sn".format(Locale("tr","TR"),bytesSec)
    bytesSec<1_048_576 -> "%.1f KiB/sn".format(Locale("tr","TR"),bytesSec/1024)
    else -> "%.2f MiB/sn".format(Locale("tr","TR"),bytesSec/1_048_576)
}

@Composable
internal fun HayalNetworkLabPanel() {
    val context=LocalContext.current
    val theme=LocalTheme.current
    var running by remember { mutableStateOf(false) }
    var reset by remember { mutableIntStateOf(0) }
    var current by remember { mutableStateOf<NetworkLabSnapshot?>(null) }
    var rate by remember { mutableStateOf<NetworkRatePolicy.Rate?>(null) }
    var history by remember { mutableStateOf<List<NetworkRatePolicy.Rate>>(emptyList()) }
    LaunchedEffect(running,reset) {
        var last:NetworkRatePolicy.Sample?=null
        if(!running) {
            current=withContext(Dispatchers.IO){readNetworkLab(context)}
            rate=null
            return@LaunchedEffect
        }
        while(true) {
            val next=withContext(Dispatchers.IO){readNetworkLab(context)}
            val previous=last
            if(previous!=null && previous.network!=next.sample.network)history=emptyList()
            val measurement=NetworkRatePolicy.delta(previous,next.sample)
            rate=measurement
            if(measurement!=null)history=NetworkRatePolicy.append(history,measurement)
            current=next
            last=next.sample
            delay(2_000)
        }
    }
    Panel(Modifier.fillMaxWidth(),"Canlı ağ laboratuvarı") {
        val snapshot=current
        Text(when {
            snapshot==null -> "Android ağ durumu okunuyor…"
            !snapshot.available -> "Aktif ağ yok veya okunamadı"
            snapshot.captivePortal -> "Ağ giriş sayfası algılandı"
            snapshot.validated -> "Android internet erişimini doğruladı"
            else -> "Ağ bağlı; internet erişimi doğrulanmadı"
        },color=homeInk(theme),fontSize=12.sp)
        if(snapshot!=null && snapshot.available) {
            Text("Ölçülü ağ: ${if(snapshot.metered)"Evet" else "Hayır"} • Android bağlantı tahmini: ↓ ${snapshot.downstreamEstimate?.let{"$it kbit/sn"} ?: "bilinmiyor"} / ↑ ${snapshot.upstreamEstimate?.let{"$it kbit/sn"} ?: "bilinmiyor"}",color=homeMuted(theme),fontSize=11.sp)
        }
        Text("HayalOS trafiği: ↓ ${rateText(rate?.rxBytesSec)}    ↑ ${rateText(rate?.txBytesSec)}",color=homeInk(theme),fontSize=14.sp)
        Text("Yalnız bu uygulamanın Android trafik sayaçları; internet hız testi değildir. Ölçüm ek ağ isteği göndermez.",color=homeMuted(theme),fontSize=10.sp)
        if(history.isNotEmpty()) {
            val down=theme.hues.a
            val up=Color(0xFFE7A35A)
            Canvas(Modifier.fillMaxWidth().height(64.dp)){
                val maxRate=history.maxOf{maxOf(it.rxBytesSec,it.txBytesSec)}.coerceAtLeast(1.0)
                val step=size.width/30f
                history.forEachIndexed { i,s ->
                    val x=i*step
                    val downHeight=(s.rxBytesSec/maxRate*size.height).toFloat()
                    val upHeight=(s.txBytesSec/maxRate*size.height).toFloat()
                    drawRect(down,Offset(x,size.height-downHeight),Size(step*.42f,downHeight))
                    drawRect(up,Offset(x+step*.45f,size.height-upHeight),Size(step*.42f,upHeight))
                }
            }
            Text("${history.size}/30 örnek • Alınan / gönderilen • yalnız oturum",color=homeMuted(theme),fontSize=10.sp)
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            GlassButton(if(running)"Ölçümü durdur" else "Ölçümü başlat",Icons.Rounded.Tune,selected=running){if(!running)history=emptyList();running=!running}
            GlassButton("Temizle / yenile",Icons.Rounded.Refresh){history=emptyList();rate=null;reset++}
        }
    }
}
