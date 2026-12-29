package com.hayalos.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun LocalVideoWallpaperEditDialog(theme:String,guest:Boolean,onClose:()->Unit,onResult:(Boolean)->Unit){
    val context=LocalContext.current
    HayalDialogFocusGuard("local_video_wallpaper_edit")
    val owner=!guest&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&ThemeAppearanceScope.currentId()==theme
    var loading by remember(theme){mutableStateOf(true)}
    var original by remember(theme){mutableStateOf<LocalVideoWallpaperStore.EditorState?>(null)}
    var draft by remember(theme){mutableStateOf<VideoWallpaperPolicy.Clip?>(null)}
    var status by remember{mutableStateOf("")}
    LaunchedEffect(theme,owner){
        loading=true
        val state=if(owner)LocalVideoWallpaperStore.editor(context,theme)else null
        original=state;draft=state?.clip;loading=false
    }
    fun stamp(ms:Long)=String.format(java.util.Locale.ROOT,"%d.%03d sn",ms/1000,ms%1000)
    val state=original
    val clip=draft
    AlertDialog(onDismissRequest=onClose,title={Text("Yerel video düzeni")},
        text={
            Column(Modifier.heightIn(max=350.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Orijinal yerel dosya korunur. Seçilen aralık, dönüş ve sığdırma yalnız oynatma sırasında uygulanır; video dönüştürülmez veya yüklenmez. Arka plan her zaman sessizdir.")
                if(loading)Text("Yerel video süresi doğrulanıyor…")
                else if(state==null||clip==null)Text("Video düzeni okunamadı. Gerekirse dosyayı yeniden seç.")
                else{
                    Text("Dosya: ${stamp(state.duration)} • seçilen aralık ${stamp(clip.endMs-clip.startMs)}")
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        GlassButton("−1 sn",Icons.Rounded.CheckCircle,enabled=owner){draft=VideoWallpaperPolicy.stepStart(clip,state.duration,-1000L)}
                        Text("Başlangıç ${stamp(clip.startMs)}")
                        GlassButton("+1 sn",Icons.Rounded.CheckCircle,enabled=owner){draft=VideoWallpaperPolicy.stepStart(clip,state.duration,1000L)}
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        GlassButton("−1 sn",Icons.Rounded.CheckCircle,enabled=owner){draft=VideoWallpaperPolicy.stepEnd(clip,state.duration,-1000L)}
                        Text("Bitiş ${stamp(clip.endMs)}")
                        GlassButton("+1 sn",Icons.Rounded.CheckCircle,enabled=owner){draft=VideoWallpaperPolicy.stepEnd(clip,state.duration,1000L)}
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        listOf(0,90,180,270).forEach{rotation->GlassButton("$rotation°",Icons.Rounded.CheckCircle,selected=clip.rotation==rotation,enabled=owner){draft=clip.copy(rotation=rotation)}}
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        VideoWallpaperPolicy.Fit.entries.forEach{fit->GlassButton(fit.label,Icons.Rounded.CheckCircle,selected=clip.fit==fit,enabled=owner){draft=clip.copy(fit=fit)}}
                    }
                    GlassButton(if(clip.loop)"Tekrar açık"else"Bir kez oynat",Icons.Rounded.CheckCircle,selected=clip.loop,enabled=owner){draft=clip.copy(loop=!clip.loop)}
                    if(!clip.loop)Text("Seçilen aralık tamamlandığında sabit duvar kâğıdına dönülür.")
                    GlassButton("Orijinal oynatma düzenine dön",Icons.Rounded.Refresh,enabled=owner){draft=VideoWallpaperPolicy.full(state.duration)}
                }
                if(status.isNotBlank())Text(status)
            }
        },confirmButton={TextButton(enabled=owner&&state!=null&&clip?.valid(state.duration)==true,onClick={
            val next=draft;val baseline=original
            val ok=!guest&&baseline!=null&&next!=null&&LocalVideoWallpaperStore.saveClip(context,theme,baseline,next)
            if(ok){onResult(true);onClose()}else{status="Video veya kayıt değişti. Önceki ayar korundu.";onResult(false)}
        }){Text("Uygula")}},dismissButton={TextButton(onClick=onClose){Text("Vazgeç")}})
}
