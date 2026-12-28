package com.hayalos.launcher

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.io.File

@Composable internal fun HayCastPhotoRoomDialog(files:List<File>,onDismiss:()->Unit){
    val ctx=LocalContext.current
    val allowed=AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN&&HayalSections.enabled(ctx,"cast")
    fun allowedNow()=AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN&&HayalSections.enabled(ctx,"cast")
    val photos=files.filter{HayCastStorageCategory.of(it.name)==HayCastStorageCategory.IMAGE}
    val ids=photos.map{it.name}.toSet()
    var selected by remember{mutableStateOf<List<String>>(emptyList())}
    var activeQueue by remember{mutableStateOf<List<String>>(emptyList())}
    var showing by remember{mutableStateOf(false)}
    var playing by remember{mutableStateOf(false)}
    var index by remember{mutableIntStateOf(0)}
    var duration by remember{mutableIntStateOf(5)}
    var loop by remember{mutableStateOf(false)}
    var fade by remember{mutableStateOf(true)}
    var status by remember{mutableStateOf("")}
    val token=activeQueue.getOrNull(index)
    val validFile=remember(token,photos,allowed){
        if(token==null||!allowed||token !in ids)null else HayTvPhoneRemote.transferDetails(token)?.takeIf{
            HayCastStorageCategory.of(it.name)==HayCastStorageCategory.IMAGE
        }?.file
    }
    fun step(delta:Int){
        if(!allowedNow())return
        val next=HayCastPhotoPolicy.nextIndex(activeQueue.size,index,delta,loop)
        if(next==null){playing=false;if(delta>0)status="Son fotoğraf."}
        else{index=next;status=""}
    }
    fun close(){
        if(showing){showing=false;playing=false;activeQueue=emptyList();index=0;status=""}
        else onDismiss()
    }
    LaunchedEffect(photos){
        selected=HayCastPhotoPolicy.prune(selected,ids)
        if(showing&&activeQueue.any{it !in ids}){
            playing=false;showing=false;activeQueue=emptyList();index=0;status="Bir fotoğraf artık depoda değil; seçimi yeniden gözden geçir."
        }
    }
    LaunchedEffect(allowed){if(!allowed){playing=false;showing=false;onDismiss()}}
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle){
        val observer=androidx.lifecycle.LifecycleEventObserver{_,event->
            if(event==androidx.lifecycle.Lifecycle.Event.ON_STOP)playing=false
        }
        lifecycle.addObserver(observer);onDispose{lifecycle.removeObserver(observer)}
    }
    LaunchedEffect(showing,playing,index,duration,validFile,allowed){
        if(showing&&playing&&validFile!=null&&allowed){
            delay(duration*1000L)
            if(allowedNow()&&showing&&playing)step(1)
        }
    }
    if(!allowed)return
    HayalDialogFocusGuard("haycast_photo_room")
    Dialog(onDismissRequest=::close,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Column(Modifier.fillMaxWidth(.95f).fillMaxHeight(.94f).background(homePanel(LocalTheme.current)).padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            PageHeader(if(showing)"HayCast fotoğraf sunumu" else "HayCast fotoğraf odası",
                if(showing)"${index+1} / ${activeQueue.size}" else "Telefonlardan aktarılan yerel fotoğrafları sırala",::close)
            if(showing){
                Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black),contentAlignment=Alignment.Center){
                    if(validFile!=null){
                        if(fade&&LocalDecorativeMotionEnabled.current)Crossfade(targetState=validFile,animationSpec=tween(240),label="haycastPhotoFade"){image->
                            AsyncImage(model=image,contentDescription=null,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Fit,onError={status="Fotoğraf görüntülenemedi."})
                        }else AsyncImage(model=validFile,contentDescription=null,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Fit,onError={status="Fotoğraf görüntülenemedi."})
                    }else Text("Fotoğraf bulunamadı.",color=Color.White)
                }
                Text(validFile?.name?.substringAfter('-').orEmpty()+" • "+(if(playing)"Sunum sürüyor"else"Duraklatıldı"),fontSize=13.sp,color=homeInk(LocalTheme.current))
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    GlassButton("Önceki",Icons.Rounded.SkipPrevious,Modifier.weight(1f),enabled=HayCastPhotoPolicy.nextIndex(activeQueue.size,index,-1,loop)!=null){step(-1)}
                    GlassButton(if(playing)"Duraklat"else"Başlat",if(playing)Icons.Rounded.Pause else Icons.Rounded.PlayArrow,Modifier.weight(1f),enabled=validFile!=null){playing=!playing;status=""}
                    GlassButton("Sonraki",Icons.Rounded.SkipNext,Modifier.weight(1f),enabled=HayCastPhotoPolicy.nextIndex(activeQueue.size,index,1,loop)!=null){step(1)}
                    GlassButton("Bitir",Icons.Rounded.Close,Modifier.weight(1f)){close()}
                }
            }else{
                Text("En fazla ${HayCastPhotoPolicy.MAX_PHOTOS} fotoğraf • ${selected.size} seçildi",fontWeight=FontWeight.Bold,color=homeInk(LocalTheme.current))
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){HayCastPhotoPolicy.durations.forEach{seconds->
                    GlassButton("$seconds sn",Icons.Rounded.Timer,Modifier.weight(1f),selected=duration==seconds){duration=seconds}
                }}
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    GlassButton(if(loop)"Döngü açık"else"Döngü kapalı",Icons.Rounded.Repeat,Modifier.weight(1f),selected=loop){loop=!loop}
                    GlassButton(if(fade)"Yumuşak geçiş"else"Anında geçiş",Icons.Rounded.AutoAwesome,Modifier.weight(1f),selected=fade){fade=!fade}
                }
                Row(Modifier.fillMaxWidth().weight(1f),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text("Aktarım deposu",color=homeInk(LocalTheme.current),fontWeight=FontWeight.Bold)
                        if(photos.isEmpty())Text("Önce HayCast ile telefondan fotoğraf gönder.",color=homeMuted(LocalTheme.current),fontSize=12.sp)
                        photos.forEach{file->GlassButton(file.name.substringAfter('-'),Icons.Rounded.Image,Modifier.fillMaxWidth(),selected=file.name in selected){
                            selected=HayCastPhotoPolicy.toggle(selected,ids,file.name)
                        }}
                    }
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text("Sunum sırası",color=homeInk(LocalTheme.current),fontWeight=FontWeight.Bold)
                        selected.forEachIndexed{i,id->
                            Text("${i+1}. "+id.substringAfter('-'),color=homeInk(LocalTheme.current),fontSize=13.sp)
                            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                GlassButton("Yukarı",Icons.Rounded.KeyboardArrowUp,Modifier.weight(1f),enabled=i>0){selected=HayCastPhotoPolicy.move(selected,id,-1)}
                                GlassButton("Aşağı",Icons.Rounded.KeyboardArrowDown,Modifier.weight(1f),enabled=i<selected.lastIndex){selected=HayCastPhotoPolicy.move(selected,id,1)}
                                GlassButton("Çıkar",Icons.Rounded.Close,Modifier.weight(1f)){selected=selected-id}
                            }
                        }
                    }
                }
                GlassButton("Sunumu başlat",Icons.Rounded.PlayArrow,Modifier.fillMaxWidth(),enabled=selected.isNotEmpty()){
                    if(allowedNow()){
                        val ready=HayCastPhotoPolicy.prune(selected,ids).filter{HayTvPhoneRemote.transferDetails(it)!=null}
                        if(ready.isNotEmpty()){activeQueue=ready;index=0;showing=true;playing=ready.size>1;status=""}
                        else status="Seçilen fotoğraflar artık depoda değil."
                    }
                }
            }
            if(status.isNotBlank())Text(status,color=homeMuted(LocalTheme.current),fontSize=12.sp)
        }
    }
}
