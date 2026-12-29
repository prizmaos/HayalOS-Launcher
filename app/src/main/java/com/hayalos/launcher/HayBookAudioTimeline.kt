package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Uses actual local player position, seekability and acknowledged playback speed. */
@Composable internal fun HayBookAudioTimeline(position:Long,duration:Long,seekable:Boolean,speed:Float,
    active:Boolean,onSeek:(Long)->Unit,onSpeed:(Float)->Unit){
    val palette=LocalHayBookPalette.current
    val canSeek=active&&seekable&&HayBookAudioTimelinePolicy.duration(duration)
    var timeDraft by remember{mutableStateOf("")}
    var status by remember{mutableStateOf("")}
    Text("Sesli kitap • Zaman çizelgesi",color=palette.accent,fontWeight=FontWeight.Bold)
    Text(HayBookAudioTimelinePolicy.clock(position)+" / "+(if(HayBookAudioTimelinePolicy.duration(duration))HayBookAudioTimelinePolicy.clock(duration)else"—"),color=palette.ink,fontSize=12.sp)
    if(!canSeek)Text("İleri/geri gitme, dosya süresi ve oynatıcının destek durumu doğrulandığında açılır.",color=palette.muted,fontSize=11.sp)
    else{
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            listOf(-60000L,60000L).forEach{step->
                BookKey(if(step<0)"−1 dk" else "+1 dk",if(step<0)Icons.Rounded.SkipPrevious else Icons.Rounded.SkipNext,Modifier.weight(1f),contentId="haybook_audio_step_$step"){
                    if(canSeek)HayBookAudioTimelinePolicy.relative(position.coerceIn(0,duration),step,duration)?.let(onSeek)
                }
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            HayBookAudioTimelinePolicy.percent.forEach{pct->
                BookKey("%$pct",Icons.Rounded.Timer,Modifier.weight(1f),contentId="haybook_audio_pct_$pct"){
                    if(canSeek)HayBookAudioTimelinePolicy.percent(duration,pct)?.let(onSeek)
                }
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            HayalGatedTextField(timeDraft,{timeDraft=it.filter{c->c in '0'..'9'||c==':'}.take(11)},singleLine=true,label={Text("dk:sn veya sa:dk:sn")},modifier=Modifier.weight(1.6f))
            BookKey("Süreye git",Icons.Rounded.ArrowForward,Modifier.weight(1f),contentId="haybook_audio_goto"){
                if(canSeek){
                    val target=HayBookAudioTimelinePolicy.parse(timeDraft,duration)
                    if(target!=null){onSeek(target);status=""}else status="Dosya süresi içinde geçerli bir zaman girin."
                }
            }
        }
    }
    BookKey("Oynatma hızı • "+java.lang.String.format(java.util.Locale.ROOT,"%.2f",speed)+"×",Icons.Rounded.Speed,Modifier.fillMaxWidth(),contentId="haybook_audio_speed"){
        if(active){
            val choices=HayBookAudioTimelinePolicy.speeds
            onSpeed(choices[(choices.indexOf(speed)+1)%choices.size])
        }
    }
    if(status.isNotBlank())Text(status,color=palette.muted,fontSize=11.sp)
    Text("Zaman ve hız gerçek sesli dosyaya uygulanır; bilinmeyen bölüm adları oluşturulmaz.",color=palette.muted,fontSize=11.sp)
}
