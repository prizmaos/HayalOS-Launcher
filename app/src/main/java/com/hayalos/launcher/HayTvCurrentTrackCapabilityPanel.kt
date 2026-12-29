@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay

/** Input formats and Android display claims are different from actual HDR output/decoding success. */
@Composable internal fun HayTvCurrentTrackCapabilityPanel(player:ExoPlayer,mediaId:String,allowed:Boolean,ownsTag:(Any?)->Boolean){
    val context=LocalContext.current
    val owner=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    val freshOwns by rememberUpdatedState(ownsTag)
    var row by remember(mediaId){mutableStateOf<Format?>(null)}
    var compatible by remember(mediaId){mutableStateOf<Pair<Int,Int>?>(null)}
    var display by remember(mediaId){mutableStateOf(emptyList<String>())}
    LaunchedEffect(player,mediaId,allowed,owner){
        row=null;compatible=null;display=emptyList()
        if(!allowed||!owner||mediaId.isBlank())return@LaunchedEffect
        while(AdvancedPrefs.get(context).profile==HayalProfile.MAIN){
            if(player.currentMediaItem?.mediaId!=mediaId||!freshOwns(player.currentMediaItem?.localConfiguration?.tag)){row=null;compatible=null;display=emptyList()}
            else{
                row=player.videoFormat
                val groups=player.currentTracks.groups.filter{it.type==C.TRACK_TYPE_VIDEO}
                compatible=groups.sumOf{g->(0 until g.length).count{g.isTrackSupported(it)}} to groups.sumOf{it.length}
                display=readDisplayCapabilities(context).hdrLabels
            }
            delay(1000)
        }
    }
    if(!allowed||!owner)return
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)){
        Text("Gerçek video giriş biçimi ve cihaz bildirimi",fontSize=13.sp)
        val actual=row
        if(actual==null)Text("Aktif video biçimi henüz mevcut değil.",fontSize=11.sp)
        else{
            val mime=actual.sampleMimeType?.take(80).orEmpty().ifBlank{"Bilinmiyor"}
            val transfer=when(actual.colorInfo?.colorTransfer){
                C.COLOR_TRANSFER_ST2084->"PQ / ST2084 bildiriliyor"
                C.COLOR_TRANSFER_HLG->"HLG bildiriliyor"
                C.COLOR_TRANSFER_SDR->"SDR bildiriliyor"
                else->"Bilinmiyor / belirtilmemiş"
            }
            Text("Kodek giriş MIME: $mime • ${if(actual.width>0&&actual.height>0)"${actual.width} × ${actual.height}" else "boyut bilinmiyor"}",fontSize=11.sp)
            Text("Aktarım eğrisi: $transfer • ${if(actual.bitrate>0)"${actual.bitrate/1000} kbps" else "bitrate bilinmiyor"}",fontSize=11.sp)
        }
        compatible?.let{(supported,total)->Text("Player'ın destekli bildirdiği video izleri: $supported/$total",fontSize=11.sp)}
        Text("Ekranın HDR bildirimi: ${display.joinToString(", ").ifBlank{"Yok / okunamadı"}}",fontSize=11.sp)
        Text("PQ, HLG veya Dolby Vision giriş biçimi, ekran HDR çıktısının etkin olduğunu ya da akıcı oynatımı kanıtlamaz. Yüksek kalite ve elle iz seçimi mevcut Player sınırlarına tabidir.",fontSize=10.sp)
    }
}
