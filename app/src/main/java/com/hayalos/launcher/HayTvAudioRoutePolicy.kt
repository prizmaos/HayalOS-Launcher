package com.hayalos.launcher

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay

internal object HayTvAudioRoutePolicy {
    data class Device(val id:Int,val type:Int,val stable:String?,val label:String="")
    fun validKey(value:String)=value.matches(Regex("[0-9a-f]{64}"))
    fun remembered(stable:String,devices:List<Device>)=stable.takeIf(::validKey)?.let{key->devices.singleOrNull{it.stable==key}}
    fun exact(selected:Device,devices:List<Device>)=devices.singleOrNull{it==selected}
}

internal fun hayTvAudioRouteSourceKey(source:IptvSource)=HayTvEpisodePersonalizationPolicy.hash("audio_route_v1",source.toString())
private data class HayTvAudioRouteCandidate(val descriptor:HayTvAudioRoutePolicy.Device,val native:AudioDeviceInfo)

private fun hayTvOutputDevices(context:Context):List<HayTvAudioRouteCandidate> = runCatching{
    val manager=context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    manager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty().asSequence().filter{it.isSink}.mapNotNull{device->
        val category=when(device.type){
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER->"Dahili hoparlör"
            AudioDeviceInfo.TYPE_HDMI,AudioDeviceInfo.TYPE_HDMI_ARC,AudioDeviceInfo.TYPE_HDMI_EARC->"HDMI"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,AudioDeviceInfo.TYPE_BLE_HEADSET,AudioDeviceInfo.TYPE_BLE_SPEAKER->"Bluetooth medya"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,AudioDeviceInfo.TYPE_WIRED_HEADSET->"Kablolu kulaklık"
            AudioDeviceInfo.TYPE_USB_DEVICE,AudioDeviceInfo.TYPE_USB_HEADSET->"USB ses"
            AudioDeviceInfo.TYPE_LINE_DIGITAL,AudioDeviceInfo.TYPE_LINE_ANALOG->"Harici ses"
            else->return@mapNotNull null // Do not suggest call/telephony or virtual routing targets.
        }
        val product=device.productName.toString().filterNot(Char::isISOControl).take(60)
        val label=if(product.isBlank())category else "$category • $product"
        val address=if(Build.VERSION.SDK_INT>=28)device.address else ""
        val stable=if(address.isNotBlank()&&address.length<=512&&address.lowercase() !in setOf("00:00:00:00:00:00","02:00:00:00:00:00","unknown","0"))HayTvEpisodePersonalizationPolicy.hash("audio_device_v1",device.type.toString(),address)else null
        HayTvAudioRouteCandidate(HayTvAudioRoutePolicy.Device(device.id,device.type,stable,label),device)
    }.take(32).toList()
}.getOrDefault(emptyList())

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object HayTvAudioRouteLease {
    private val owners=java.util.WeakHashMap<ExoPlayer,Any>()
    fun claim(player:ExoPlayer,owner:Any){owners[player]=owner}
    fun release(player:ExoPlayer,owner:Any):Boolean{
        if(owners[player]!==owner)return true
        owners.remove(player)
        return runCatching{player.setPreferredAudioDevice(null)}.isSuccess
    }
    fun resetForMedia(player:ExoPlayer){owners.remove(player);runCatching{player.setPreferredAudioDevice(null)}}
}

/** Scope owns only this ExoPlayer preference; never changes the Android global routing policy. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class HayTvAudioRouteState(private val context:Context,private val player:ExoPlayer,private val sourceKey:String,
    private val freshTag:()->Any?){
    private val prefs=context.getSharedPreferences("haytv_audio_output_v1",Context.MODE_PRIVATE)
    private val key="route_$sourceKey"
    private val lease=Any()
    private var activeTag:Any?=null
    var devices by mutableStateOf<List<HayTvAudioRoutePolicy.Device>>(emptyList());private set
    var requested by mutableStateOf<HayTvAudioRoutePolicy.Device?>(null);private set
    var saved by mutableStateOf<String?>(null);private set
    var status by mutableStateOf("Android varsayılanı");private set
    var available by mutableStateOf(false);private set
    private fun connected()=hayTvOutputDevices(context)
    private fun readSaved()=if(HayTvAudioRoutePolicy.validKey(sourceKey))runCatching{
        prefs.getString(key,null)?.takeIf(HayTvAudioRoutePolicy::validKey)
    }.getOrNull() else null
    private fun releaseOwned():Boolean{
        val cleared=HayTvAudioRouteLease.release(player,lease)
        requested=null
        return cleared
    }
    fun release(){
        releaseOwned();activeTag=null;available=false;devices=emptyList();saved=null;status="Android varsayılanı"
    }
    private fun request(choice:HayTvAudioRoutePolicy.Device,tag:Any):Boolean{
        val current=connected()
        val exact=HayTvAudioRoutePolicy.exact(choice,current.map{it.descriptor})?:return false
        val native=current.singleOrNull{it.descriptor==exact}?.native?:return false
        if(freshTag()!==tag||activeTag!==tag)return false
        if(!runCatching{player.setPreferredAudioDevice(native)}.isSuccess)return false
        HayTvAudioRouteLease.claim(player,lease)
        requested=exact
        status="Çıkış tercihi gönderildi; gerçek yönü Android belirler."
        return true
    }
    fun refresh(){
        val tag=freshTag()
        if(tag==null){release();return}
        val current=connected().map{it.descriptor}
        devices=current;available=true
        if(activeTag!==tag){
            releaseOwned();activeTag=tag;saved=readSaved()
            val remembered=saved?.let{HayTvAudioRoutePolicy.remembered(it,current)}
            status=when{
                remembered!=null&&request(remembered,tag)->"Bu kaynak için saklanan çıkış tercihi gönderildi; Android belirler."
                saved!=null->"Saklanan çıkış bağlı değil, eşleşme belirsiz veya istek desteklenmiyor. Android varsayılanı."
                else->"Android varsayılanı"
            }
        }else if(requested?.let{HayTvAudioRoutePolicy.exact(it,current)==null}==true){
            releaseOwned();status="Seçilen çıkış ayrıldı. Android varsayılanına dönme isteği gönderildi."
        }
    }
    fun choose(device:HayTvAudioRoutePolicy.Device){
        refresh()
        val tag=freshTag()?:return
        if(!request(device,tag))status="Çıkış değişti veya bu cihaz tercihi kabul etmedi."
    }
    fun rememberChoice(){
        val tag=freshTag()?:return
        val selected=requested?:return
        val stable=selected.stable?:return
        if(!HayTvAudioRoutePolicy.validKey(sourceKey)||activeTag!==tag||
            HayTvAudioRoutePolicy.remembered(stable,connected().map{it.descriptor})!=selected)return
        if(!prefs.contains(key)&&prefs.all.keys.count{it.startsWith("route_")}>=64){
            status="Kaynak çıkış tercihi sınırı doldu; önce eski tercihleri sıfırlayın.";return
        }
        if(freshTag()!==tag)return
        if(runCatching{prefs.edit().putString(key,stable).commit()}.getOrDefault(false)){
            saved=stable;status="Bu kaynak için çıkış tercihi kaydedildi. Gerçek yönü Android belirler."
        }else status="Kaynak tercihi kaydedilemedi."
    }
    fun reset(){
        if(freshTag()==null||!available)return
        val reset=releaseOwned()
        val cleared=runCatching{prefs.edit().remove(key).commit()}.getOrDefault(false)
        if(cleared)saved=null
        status=when{!cleared->"Kaynak tercihi silinemedi.";!reset->"Kaynak tercihi kaldırıldı ancak çıkış isteği sıfırlanamadı.";else->"Android varsayılanı isteği gönderildi; kaynak tercihi kaldırıldı."}
    }
}

@Composable internal fun rememberHayTvAudioRoute(player:ExoPlayer,sourceKey:String,allowed:Boolean,freshTag:()->Any?):HayTvAudioRouteState{
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var foreground by remember(lifecycle){mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    DisposableEffect(lifecycle){
        val observer=LifecycleEventObserver{_,_->foreground=lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)}
        lifecycle.addObserver(observer);onDispose{lifecycle.removeObserver(observer)}
    }
    val latest=rememberUpdatedState(freshTag)
    val state=remember(player,sourceKey){HayTvAudioRouteState(context,player,sourceKey){latest.value()}}
    LaunchedEffect(state,allowed,foreground){
        if(!allowed||!foreground){state.release();return@LaunchedEffect}
        try{while(true){state.refresh();delay(1000)}}finally{state.release()}
    }
    return state
}

@Composable internal fun HayTvAudioRoutePanel(state:HayTvAudioRouteState){
    if(!state.available)return
    Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
        Text("Player ses çıkışı tercihi",fontSize=13.sp)
        Text("Yalnız bu oynatıcıya bağlı çıkış isteği. Android ve donanım son yönü belirler; genel sistem ayarı değiştirilmez.",fontSize=11.sp)
        val focus=HayalAudioFocusCoordinator.currentOwner()?.name.orEmpty()
        Text("Ses odağı: "+when(focus){"PLAYER"->"HayPlayer";"MULTIVIEW"->"Çoklu ekran";"RADIO"->"Radyo";"PREVIEW"->"Önizleme";else->"HayPlayer odağı yok / başka oturum"},fontSize=11.sp)
        if(state.devices.isEmpty())Text("Uygun bağlı çıkış bildirilmiyor.",fontSize=11.sp)
        state.devices.forEach{device->HayTvTextButton(onClick={state.choose(device)}){
            Text((if(state.requested==device)"✓ Tercih: "else "")+device.label, fontSize=11.sp)
        }}
        val selected=state.requested
        if(selected?.stable!=null&&HayTvAudioRoutePolicy.remembered(selected.stable,state.devices)==selected)
            HayTvTextButton(onClick={state.rememberChoice()}){Text(if(state.saved==selected.stable)"Bu kaynakta saklandı"else"Bu kaynak için hatırla")}
        else if(selected!=null)Text("Bu aygıtın kalıcı kimliği doğrulanamadı. Tercih yalnız bu oturumda kalır.",fontSize=10.sp)
        HayTvTextButton(onClick={state.reset()}){Text("Sistem varsayılanı / kaynak tercihini sil")}
        Text(state.status,fontSize=11.sp)
    }
}
