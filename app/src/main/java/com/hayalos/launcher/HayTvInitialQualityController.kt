@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package com.hayalos.launcher

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.SystemClock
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
import androidx.media3.common.C
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData

/** Uses normal Player load events only. No extra HTTP requests, tuner, player or probe. */
internal class HayTvInitialQualityController(context:Context,private val player:ExoPlayer):AnalyticsListener{
    private val app=context.applicationContext
    private val store=HayTvInitialQualityStore(app)
    private val handler=Handler(player.applicationLooper)
    private data class Scope(val id:String,val tag:Any,val key:String,val network:Network,val transport:HayTvInitialQualityPolicy.Network,val source:IptvSource,val vaultStamp:String?,val stillAllowed:()->Boolean)
    private data class Start(val scope:Scope,val elapsed:Long)
    private data class Applied(val scope:Scope,val previous:Int,val limit:Int)
    private var scope:Scope?=null
    private var applied:Applied?=null
    private var clearCap:Runnable?=null
    private val loads=linkedMapOf<Long,Start>()
    private val failed=linkedSetOf<Long>()
    private var foreground=false
    var optIn by mutableStateOf(store.enabled());private set
    var status by mutableStateOf("Geçmiş tabanlı başlangıç kapalı");private set
    var count by mutableIntStateOf(0);private set
    var lastMeasuredBps by mutableStateOf<Long?>(null);private set

    private fun owner()=AdvancedPrefs.get(app).profile==HayalProfile.MAIN&&HayalSections.enabled(app,"player")
    // Compare the encrypted source-vault revision, not decrypted credentials, on every load.
    // IptvVault uses this exact private preference key; only begin() decrypts once.
    private fun vaultStamp():String?=runCatching{app.getSharedPreferences("hayalos_iptv_secure",Context.MODE_PRIVATE).getString("sources_enc",null)}.getOrNull()
    private fun builtinSource(source:IptvSource)=(HAYALOS_BUILTIN_IPTV_SOURCES+HAYALOS_OPEN_FILMS).singleOrNull{it.id==source.id}
    private fun approvedSource(source:IptvSource):Boolean=runCatching{
        if(!owner())return@runCatching false
        val builtin=builtinSource(source)
        if(builtin!=null)builtin==source&&HayTvSourceConsent.builtInAllowed(app,builtin)
        else IptvVault.load(app).singleOrNull{it.id==source.id}==source&&HayTvSourceConsent.accepted(app,source.address,source.type)
    }.getOrDefault(false)
    private fun sourceStillApproved(expected:Scope):Boolean=runCatching{
        val builtin=builtinSource(expected.source)
        if(builtin!=null)builtin==expected.source&&HayTvSourceConsent.builtInAllowed(app,builtin)
        else expected.vaultStamp!=null&&expected.vaultStamp==vaultStamp()&&HayTvSourceConsent.accepted(app,expected.source.address,expected.source.type)
    }.getOrDefault(false)
    private fun currentNetwork():Pair<Network,HayTvInitialQualityPolicy.Network>?=runCatching{
        val cm=app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager?:return@runCatching null
        val active=cm.activeNetwork?:return@runCatching null
        val caps=cm.getNetworkCapabilities(active)?:return@runCatching null
        if(caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)||!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))return@runCatching null
        val types=listOf(NetworkCapabilities.TRANSPORT_ETHERNET to HayTvInitialQualityPolicy.Network.ETHERNET,
            NetworkCapabilities.TRANSPORT_WIFI to HayTvInitialQualityPolicy.Network.WIFI,
            NetworkCapabilities.TRANSPORT_CELLULAR to HayTvInitialQualityPolicy.Network.CELLULAR).filter{caps.hasTransport(it.first)}
        types.singleOrNull()?.let{active to it.second}
    }.getOrNull()
    fun foreground(value:Boolean){
        foreground=value
        if(!value||!owner())end()
        else optIn=store.enabled()
    }
    fun changeOptIn(value:Boolean){
        if(!owner())return
        if(store.enable(value)){
            optIn=value
            end()
            status=if(value)"Açık • sonraki normal yayın açılışında ölçülür" else "Kapalı • yerel ölçümler silindi"
        }else status="Ayar kaydedilemedi"
    }
    fun clearHistory(){
        if(owner()&&store.clear()){end();count=0;lastMeasuredBps=null;status="Yerel ölçümler silindi"}
    }
    /** Call after old track overrides are reset and new tagged MediaItem is set, before prepare(). */
    fun begin(mediaId:String,tag:Any,source:IptvSource?,eligible:Boolean,stillAllowed:()->Boolean){
        end()
        count=0;lastMeasuredBps=null
        if(!optIn||!store.enabled()||!foreground||!owner()||!eligible||!runCatching{stillAllowed()}.getOrDefault(false)||source==null||mediaId.isBlank()){
            status=if(optIn)"Bu oynatımda geçmiş kullanılmıyor" else "Geçmiş tabanlı başlangıç kapalı";return
        }
        val (network,transport)=currentNetwork()?:run{status="Ağ türü doğrulanamadı; otomatik kalite korunuyor";return}
        val key=HayTvInitialQualityPolicy.key(source.id,source.type,source.address,transport)
        val stamp=vaultStamp()
        if(!approvedSource(source)||(builtinSource(source)==null&&(stamp==null||stamp!=vaultStamp()))){status="Kaynak veya kişisel kullanım onayı değişti";return}
        val next=Scope(mediaId,tag,key,network,transport,source,stamp,stillAllowed)
        scope=next
        if(!current(next)){scope=null;status="Oynatım kimliği doğrulanamadı";return}
        val now=System.currentTimeMillis()
        val history=store.read(key,now);count=history.size
        val hint=HayTvInitialQualityPolicy.hint(history,now)
        val p=player.trackSelectionParameters
        val limit=hint?.let{HayTvInitialQualityPolicy.applyHint(it.maxVideoBitrate,p.maxVideoBitrate,
            p.forceHighestSupportedBitrate||p.forceLowestBitrate,p.overrides.values.any{it.type==C.TRACK_TYPE_VIDEO})}
        if(limit==null){
            status=if(hint==null)"Yeterli güncel medya ölçümü yok; normal otomatik kalite" else "Elle/öncelikli kalite veya mevcut sınır korunuyor"
            return
        }
        player.trackSelectionParameters=p.buildUpon().setMaxVideoBitrate(limit).build()
        if(player.trackSelectionParameters.maxVideoBitrate!=limit){status="Geçici başlangıç sınırı uygulanamadı";return}
        applied=Applied(next,p.maxVideoBitrate,limit)
        status="İlk 12 sn için ihtiyatlı kalite tercihi • ${limit/1000} kbps"
        clearCap=Runnable{if(scope===next)releaseCap("Normal otomatik kaliteye dönüldü")}.also{handler.postDelayed(it,HayTvInitialQualityPolicy.WINDOW_MS)}
    }
    private fun current(expected:Scope):Boolean{
        if(!foreground||!owner()||!store.enabled()||scope!==expected||!runCatching{expected.stillAllowed()}.getOrDefault(false)||!sourceStillApproved(expected))return false
        val active=player.currentMediaItem?:return false
        val net=currentNetwork()
        return active.mediaId==expected.id&&active.localConfiguration?.tag===expected.tag&&
            net!=null&&net.first==expected.network&&net.second==expected.transport
    }
    private fun eventMatches(event:AnalyticsListener.EventTime,expected:Scope):Boolean=runCatching{
        if(event.windowIndex !in 0 until event.timeline.windowCount)return@runCatching false
        val item=event.timeline.getWindow(event.windowIndex,Timeline.Window()).mediaItem
        item.mediaId==expected.id&&item.localConfiguration?.tag===expected.tag
    }.getOrDefault(false)
    private fun mediaLoad(data:MediaLoadData)=data.dataType==C.DATA_TYPE_MEDIA&&
        data.trackType in setOf(C.TRACK_TYPE_VIDEO,C.TRACK_TYPE_UNKNOWN)
    private fun http(uri:android.net.Uri)=uri.scheme?.lowercase() in setOf("http","https")
    override fun onLoadStarted(eventTime:AnalyticsListener.EventTime,loadEventInfo:LoadEventInfo,mediaLoadData:MediaLoadData){
        val active=scope?:return
        if(!current(active)){end();return}
        if(!eventMatches(eventTime,active)||!mediaLoad(mediaLoadData)||!http(loadEventInfo.dataSpec.uri)||loadEventInfo.loadTaskId in failed)return
        if(loads.size>=16)loads.keys.firstOrNull()?.let{loads.remove(it)}
        loads[loadEventInfo.loadTaskId]=Start(active,loadEventInfo.elapsedRealtimeMs)
    }
    override fun onLoadCompleted(eventTime:AnalyticsListener.EventTime,loadEventInfo:LoadEventInfo,mediaLoadData:MediaLoadData){
        val started=loads.remove(loadEventInfo.loadTaskId)?:return
        val active=started.scope
        if(!current(active)){if(scope===active)end();return}
        if(!eventMatches(eventTime,active)||!mediaLoad(mediaLoadData)||!http(loadEventInfo.uri)||
            loadEventInfo.loadTaskId in failed||loadEventInfo.elapsedRealtimeMs<started.elapsed)return
        val now=System.currentTimeMillis()
        val sample=HayTvInitialQualityPolicy.sample(now,loadEventInfo.bytesLoaded,loadEventInfo.loadDurationMs)?:return
        if(store.record(active.key,sample,now)){
            lastMeasuredBps=sample.bitsPerSecond;count=store.read(active.key,now).size
        }
        if(applied?.scope===active)releaseCap("İlk gerçek medya ölçümü geldi; normal otomatik kalite")
        else status=if(player.trackSelectionParameters.forceHighestSupportedBitrate||player.trackSelectionParameters.overrides.values.any{it.type==C.TRACK_TYPE_VIDEO})"Elle/öncelikli kalite • mevcut medya yükü ölçüldü" else "Normal otomatik kalite • mevcut medya yükü ölçüldü"
    }
    override fun onLoadCanceled(eventTime:AnalyticsListener.EventTime,loadEventInfo:LoadEventInfo,mediaLoadData:MediaLoadData){
        loads.remove(loadEventInfo.loadTaskId)
    }
    override fun onLoadError(eventTime:AnalyticsListener.EventTime,loadEventInfo:LoadEventInfo,mediaLoadData:MediaLoadData,error:java.io.IOException,wasCanceled:Boolean){
        loads.remove(loadEventInfo.loadTaskId)
        failed.add(loadEventInfo.loadTaskId);while(failed.size>32)failed.firstOrNull()?.let{failed.remove(it)}
    }
    override fun onTrackSelectionParametersChanged(eventTime:AnalyticsListener.EventTime,parameters:TrackSelectionParameters){
        val own=applied?:return
        val latest=player.trackSelectionParameters
        if(latest.maxVideoBitrate!=own.limit){applied=null;clearCap?.let(handler::removeCallbacks);clearCap=null;status="Kullanıcı kalite tercihi korunuyor"}
        else if(latest.forceHighestSupportedBitrate||latest.forceLowestBitrate||latest.overrides.values.any{it.type==C.TRACK_TYPE_VIDEO})
            releaseCap("Elle seçilen kalite korunuyor")
    }
    private fun releaseCap(message:String){
        val own=applied;applied=null;clearCap?.let(handler::removeCallbacks);clearCap=null
        if(own!=null){
            // Remove only the bound we installed. Preserve any later user selection or other fields.
            val p=player.trackSelectionParameters
            if(p.maxVideoBitrate==own.limit)runCatching{player.trackSelectionParameters=p.buildUpon().setMaxVideoBitrate(own.previous).build()}
        }
        status=message
    }
    fun end(){
        releaseCap(if(optIn)"Normal otomatik kalite" else "Geçmiş tabanlı başlangıç kapalı")
        scope=null;loads.clear();failed.clear()
    }
}

@Composable internal fun rememberHayTvInitialQuality(player:ExoPlayer):HayTvInitialQualityController{
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val controller=remember(context,player){HayTvInitialQualityController(context,player)}
    val owner=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    DisposableEffect(controller,lifecycle,owner){
        val observer=LifecycleEventObserver{_,_->controller.foreground(owner&&lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))}
        controller.foreground(owner&&lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        lifecycle.addObserver(observer);player.addAnalyticsListener(controller)
        onDispose{lifecycle.removeObserver(observer);player.removeAnalyticsListener(controller);controller.foreground(false)}
    }
    return controller
}

@Composable internal fun HayTvInitialQualityPanel(controller:HayTvInitialQualityController){
    val context=LocalContext.current
    if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN)return
    Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text("Geçmişe dayalı akıllı başlangıç",fontSize=13.sp)
        Text(controller.status,fontSize=11.sp)
        Text("Aynı kaynak ve ağ türünde son 24 saatten en az 4 gerçek medya yükü gerekir; TCP gecikmesi hız değildir. İlk ölçüm veya 12 sn sonrası otomatik seçime döner. Tek oynatıcı; ek ağ isteği yok.",fontSize=10.sp)
        if(controller.count>0)Text("Güncel örnek: ${controller.count} • son yük: ${controller.lastMeasuredBps?.let{"${it/1000} kbps"}?:"henüz yok"}",fontSize=11.sp)
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            HayTvTextButton(onClick={controller.changeOptIn(!controller.optIn)},modifier=Modifier.weight(1f)){Text(if(controller.optIn)"Kapat ve ölçümleri sil" else "İsteğe bağlı aç")}
            HayTvTextButton(onClick=controller::clearHistory,modifier=Modifier.weight(1f)){Text("Geçmişi temizle")}
        }
    }
}
