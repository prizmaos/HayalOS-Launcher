@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package com.hayalos.launcher

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Scope tied to exact current native file and preparation tag. No other media or automatic seek. */
internal class HayTvLocalResumeController(context:Context,private val player:ExoPlayer,private val jobs:CoroutineScope){
    private val app=context.applicationContext
    private val store=HayCastLocalResumeStore(app)
    private data class Active(val id:String,val tag:Any,val identity:HayCastLocalResumeBridge.Identity,val stillAllowed:()->Boolean)
    @Volatile private var generation=0L
    @Volatile private var progressGeneration=0L
    private var active:Active?=null
    private var verifying:Job?=null
    private var refreshing:Job?=null
    private var lastBucket=-1L
    private var foreground=false
    var enabled by mutableStateOf(store.enabled());private set
    var status by mutableStateOf("Yerel medya devam eşitlemesi kapalı");private set
    var record by mutableStateOf<HayCastLocalResumeStore.Record?>(null);private set
    fun foreground(value:Boolean){foreground=value;if(!value||!store.allowed())end()else enabled=store.enabled()}
    fun configure(value:Boolean){
        if(store.changeEnabled(value)){
            enabled=value;end()
            status=if(value)"Açık • şu anki dosyayı doğrulamak için yeniden seçin" else "Kapalı • yerel devam verileri silindi"
        }
    }
    fun end(){
        generation++;progressGeneration++;verifying?.cancel();verifying=null;refreshing?.cancel();refreshing=null;active=null;record=null;lastBucket=-1L
        status=if(enabled)"Yerel dosya bekleniyor" else "Yerel medya devam eşitlemesi kapalı"
    }
    fun begin(item:IptvEntry?,mediaId:String,tag:Any?,eligible:Boolean,stillAllowed:()->Boolean){
        end()
        if(!enabled||!foreground||!eligible||!runCatching{stillAllowed()}.getOrDefault(false)||item==null||tag==null||mediaId.isBlank()||
            item.sourceId!="haycast-received"||item.kind !in setOf("movie","radio")||!item.id.startsWith("haycast_file:"))return
        val ticket=generation
        status="Yerel dosyanın gerçek SHA-256 özeti doğrulanıyor…"
        verifying=jobs.launch{
            val identity=withContext(Dispatchers.IO){
                val file=HayTvPhoneRemote.receivedMediaFiles().singleOrNull{it.name==item.id.removePrefix("haycast_file:")&&Uri.fromFile(it).toString()==item.streamUrl}
                    ?:return@withContext null
                val detail=HayTvPhoneRemote.transferDetails(file.name)?:return@withContext null
                HayCastLocalResumeBridge.verify(file,detail,null){generation==ticket&&store.enabled()}
            }
            if(generation!=ticket||!foreground||!store.enabled())return@launch
            if(identity==null){status="Dosya doğrulanamadı / işlem meşgul; yeniden seçin";return@launch}
            val candidate=Active(mediaId,tag,identity,stillAllowed)
            active=candidate
            if(!current(candidate)){end();return@launch}
            val saved=withContext(Dispatchers.IO){store.read(identity.key)}
            if(generation==ticket&&current(candidate)){record=saved;status="Doğrulanmış yerel dosya • devam noktası açık"}
        }
    }
    private fun current(scope:Active):Boolean{
        val item=player.currentMediaItem?:return false
        return foreground&&store.enabled()&&active===scope&&scope.identity.unchanged()&&runCatching{scope.stillAllowed()}.getOrDefault(false)&&
            scope.id !in app.getSharedPreferences("haytv_player",Context.MODE_PRIVATE).getStringSet("locked_channels",emptySet()).orEmpty()&&
            item.mediaId==scope.id&&item.localConfiguration?.tag===scope.tag&&
            item.localConfiguration?.uri==Uri.fromFile(scope.identity.file)
    }
    /** Called from native Player position updates; no guesses for live streams or unseekable media. */
    fun progress(position:Long,duration:Long,playing:Boolean,seekable:Boolean){
        val scope=active?:return
        if(!current(scope)){end();return}
        if(!playing||!seekable||!player.isCurrentMediaItemSeekable)return
        val value=HayCastLocalResumePolicy.position(position,duration)?:return
        val bucket=position/10_000L
        if(bucket==lastBucket)return
        lastBucket=bucket
        val sequence=++progressGeneration
        val ticket=generation
        jobs.launch{
            withContext(Dispatchers.IO){
                store.recordTv(scope.identity.key,value){generation==ticket&&progressGeneration==sequence&&store.enabled()&&scope.identity.unchanged()&&scope.id !in app.getSharedPreferences("haytv_player",Context.MODE_PRIVATE).getStringSet("locked_channels",emptySet()).orEmpty()}
            }
            if(generation==ticket&&current(scope))refresh()
        }
    }
    fun refresh(){
        val scope=active?:return
        if(!current(scope)){end();return}
        val ticket=generation
        if(refreshing?.isActive==true)return
        refreshing=jobs.launch{
            val result=withContext(Dispatchers.IO){store.read(scope.identity.key)}
            if(generation==ticket&&current(scope))record=result
        }
    }
    fun saveCurrent():Boolean{
        val scope=active?:return false
        if(!current(scope)||!player.isCurrentMediaItemSeekable)return false
        val value=HayCastLocalResumePolicy.position(player.currentPosition,player.duration)?:return false
        progressGeneration++
        val ok=store.recordTv(scope.identity.key,value){current(scope)}
        if(ok){status="TV konumu açıkça kaydedildi";refresh()}
        return ok
    }
    fun acceptPhone(id:String):Boolean{
        val scope=active?:return false
        if(!current(scope)||!player.isCurrentMediaItemSeekable)return false
        progressGeneration++
        val ok=store.accept(scope.identity.key,id,player.duration,{current(scope)}){target->
            if(!current(scope)||!player.isCurrentMediaItemSeekable)false else runCatching{player.seekTo(target);true}.getOrDefault(false)
        }
        if(ok){lastBucket=-1L;status="Telefonun önerdiği konuma geçme isteği uygulandı";refresh()}
        return ok
    }
    fun dismissPhone(id:String):Boolean{
        val scope=active?:return false
        if(!current(scope))return false
        return store.dismiss(scope.identity.key,id){current(scope)}.also{refresh()}
    }
}

@Composable internal fun rememberHayTvLocalResume(player:ExoPlayer):HayTvLocalResumeController{
    val context=LocalContext.current
    val jobs=rememberCoroutineScope()
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val controller=remember(context,player){HayTvLocalResumeController(context,player,jobs)}
    val owner=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    DisposableEffect(lifecycle,controller,owner){
        val observer=LifecycleEventObserver{_,_->controller.foreground(owner&&lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
        lifecycle.addObserver(observer)
        controller.foreground(owner&&lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        onDispose{lifecycle.removeObserver(observer);controller.foreground(false)}
    }
    return controller
}

@Composable internal fun HayTvLocalResumePanel(controller:HayTvLocalResumeController){
    val context=LocalContext.current
    if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN)return
    LaunchedEffect(controller,controller.enabled){while(controller.enabled){controller.refresh();delay(1500)}}
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
        Text("Telefon–TV • yerel medya devam noktası",fontSize=13.sp)
        Text(controller.status,fontSize=11.sp)
        Text("Sadece tamamlanmış HayCast film/ses dosyasının aynı SHA-256 içeriği. Telefon ayrı yetki ile önerir; TV açıkça onaylamadan oynatma/konum değişmez.",fontSize=10.sp)
        HayTvTextButton(onClick={controller.configure(!controller.enabled)}){
            Text(if(controller.enabled)"Kapat ve yerel verileri sil" else "İsteğe bağlı eşitlemeyi aç")
        }
        if(controller.enabled)HayTvTextButton(onClick={controller.saveCurrent()}){Text("Şimdiki TV konumunu kaydet")}
        controller.record?.tv?.let{pos->Text("TV konumu: ${pos.positionMs/1000} / ${pos.durationMs/1000} sn",fontSize=11.sp)}
        controller.record?.proposal?.let{proposal->
            Text("Telefondan öneri: ${proposal.position.positionMs/1000} / ${proposal.position.durationMs/1000} sn",fontSize=12.sp)
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                HayTvTextButton(onClick={controller.acceptPhone(proposal.id)}){Text("Bu konuma git")}
                HayTvTextButton(onClick={controller.dismissPhone(proposal.id)}){Text("Öneriyi reddet")}
            }
        }
    }
}
