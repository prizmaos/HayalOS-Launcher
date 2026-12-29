package com.hayalos.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage

/** Android media-session and TV-provider detail: no invented film metadata or external scrape. */
@Composable
internal fun HomeSessionDetailDialog(entry:MosaicMediaEntry,onDismiss:()->Unit,onResume:()->Unit){
    val context=androidx.compose.ui.platform.LocalContext.current
    if(AdvancedPrefs.get(context).profile==HayalProfile.CHILD){
        androidx.compose.material3.AlertDialog(onDismissRequest=onDismiss,title={Text("Aile güvenli önizleme")},
            text={Text("Harici uygulama oturumunun yaşı doğrulanamadığı için bu önizleme çocuk profilinde açılmaz.")},
            confirmButton={androidx.compose.material3.TextButton(onClick=onDismiss){Text("Kapat")}})
        return
    }
    val theme=LocalTheme.current
    val focus=remember{FocusRequester()}
    val available=entry.packageName.isNotBlank()||entry.intentUri.isNotBlank()||
        (entry.sourceId.isNotBlank()&&entry.sourceItemId.isNotBlank())
    val art:Any?=entry.artworkBitmap?:entry.artwork.takeIf{it.isNotBlank()}
    val duration=entry.durationMs.takeIf{it>0L}
    val progress=duration?.let{(entry.positionMs.coerceIn(0L,it)*100.0/it).toInt()}
    fun time(ms:Long):String {
        val seconds=ms.coerceAtLeast(0L)/1000
        return "%d:%02d".format(seconds/60,seconds%60)
    }
    Dialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)){
        HayalDialogFocusGuard("home_session_detail_${entry.id}")
        BoxWithConstraints(Modifier.fillMaxWidth(.90f).widthIn(max=700.dp)){
            val wide=maxWidth>=440.dp
            val layout=MediaDetailPresentation.layout(theme.id,maxWidth.value,maxHeight.value)
            val shape=RoundedCornerShape(layout.radius.dp)
            Column(Modifier.fillMaxWidth().heightIn(max=430.dp).clip(shape).background(hayalSurfaceBrush(theme))
                .border(1.dp,hayalOutline(theme),shape).verticalScroll(rememberScrollState()).padding(layout.horizontalPadding.dp),
                verticalArrangement=Arrangement.spacedBy(layout.spacing.dp)){
                Text(if(entry.kind=="media")"MEDYA OTURUMU"else"TV UYGULAMASI İÇERİĞİ",color=homeFocus(theme),fontSize=11.sp,fontWeight=FontWeight.Bold)
                val illustration:@Composable (Modifier)->Unit={modifier->
                    Box(modifier.clip(RoundedCornerShape(10.dp)).background(homePanel(theme)),contentAlignment=Alignment.Center){
                        if(art!=null)AsyncImage(model=art,contentDescription=entry.title,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                        else androidx.compose.material3.Icon(Icons.Rounded.Info,null,tint=homeFocus(theme),modifier=Modifier.size(38.dp))
                    }
                }
                val facts:@Composable ()->Unit={
                    Text(entry.title,color=homeInk(theme),fontSize=19.sp,fontWeight=FontWeight.Bold)
                    if(entry.subtitle.isNotBlank())Text(entry.subtitle,color=homeMuted(theme),fontSize=13.sp)
                    if(entry.packageName.isNotBlank())Text("Uygulama: ${entry.packageName}",color=homeMuted(theme),fontSize=11.sp)
                    if(duration!=null&&progress!=null){
                        Text("${time(entry.positionMs.coerceIn(0L,duration))} / ${time(duration)} • %$progress",color=homeInk(theme),fontSize=12.sp)
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(3.dp)).background(homePanel(theme))){
                            Box(Modifier.fillMaxWidth(progress/100f).fillMaxHeight().background(homeFocus(theme)))
                        }
                    }else Text("İzleme süresi uygulama tarafından paylaşılmadı.",color=homeMuted(theme),fontSize=11.sp)
                }
                if(wide){
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                        if(!layout.posterOnRight)illustration(Modifier.width(142.dp).height(118.dp))
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){facts()}
                        if(layout.posterOnRight)illustration(Modifier.width(142.dp).height(118.dp))
                    }
                }else{
                    illustration(Modifier.fillMaxWidth().height(110.dp));facts()
                }
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    FocusBox(Modifier.weight(1f).height(42.dp).then(if(available)Modifier.focusRequester(focus)else Modifier),RoundedCornerShape(9.dp),
                        onClick={if(available)onResume()else onDismiss()}){
                        Text(if(available)"Uygulamada devam et"else"Kaynak erişilemiyor",color=homeInk(theme),fontSize=12.sp)
                    }
                    FocusBox(Modifier.weight(1f).height(42.dp).then(if(!available)Modifier.focusRequester(focus)else Modifier),RoundedCornerShape(9.dp),onClick=onDismiss){
                        Text("Kapat",color=homeInk(theme),fontSize=12.sp)
                    }
                }
                LaunchedEffect(Unit){withFrameNanos{};runCatching{focus.requestFocus()}}
            }
        }
    }
}
