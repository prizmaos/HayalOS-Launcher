package com.hayalos.launcher

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRouter2
import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Visualizer
import android.os.Build
import android.provider.Settings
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
import kotlinx.coroutines.delay

internal data class HaySessionSpectrum(val level:Float,val bands:List<Float>)
internal data class HaySpectrumState(val frame:HaySessionSpectrum?=null,val status:String="Kapalı")

@Composable private fun rememberAudioForeground():Boolean{
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var active by remember(lifecycle){mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    DisposableEffect(lifecycle){
        val observer=LifecycleEventObserver{_,_->active=lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)}
        lifecycle.addObserver(observer)
        onDispose{lifecycle.removeObserver(observer)}
    }
    return active
}

@Composable internal fun rememberHaySessionSpectrum(session:Int,optIn:Boolean,playing:Boolean,visible:Boolean):HaySpectrumState{
    val context=LocalContext.current
    val foreground=rememberAudioForeground()
    val owner=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    var state by remember(session,optIn){mutableStateOf(HaySpectrumState())}
    LaunchedEffect(session,optIn,playing,visible,foreground,owner){
        state=HaySpectrumState(status=when{
            !optIn->"Ölçer kapalı"
            !playing||!visible||!foreground->"Ölçer beklemede"
            session<=0->"Ses oturumu henüz hazır değil"
            else->"Ses ölçer hazırlanıyor"
        })
        val permitted={context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED}
        if(!HaySessionAudioPolicy.captureAllowed(optIn,owner,foreground,permitted(),session)||!playing||!visible){
            if(optIn&&!permitted())state=HaySpectrumState(status="Mikrofon izni gerekli")
            return@LaunchedEffect
        }
        val visualizer=runCatching{Visualizer(session)}.getOrElse{
            state=HaySpectrumState(status="Bu ses oturumunda görselleştirici desteklenmiyor");return@LaunchedEffect
        }
        var waveform=ByteArray(0);var fft=ByteArray(0)
        try{
            val range=Visualizer.getCaptureSizeRange()
            val size=range.firstOrNull()?.takeIf{it in 32..4096}?:error("capture size")
            waveform=ByteArray(size);fft=ByteArray(size)
            check(visualizer.setCaptureSize(size)==Visualizer.SUCCESS)
            check(visualizer.setScalingMode(Visualizer.SCALING_MODE_AS_PLAYED)==Visualizer.SUCCESS)
            check(visualizer.setEnabled(true)==Visualizer.SUCCESS)
            while(permitted()&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN){
                if(visualizer.getWaveForm(waveform)!=Visualizer.SUCCESS||visualizer.getFft(fft)!=Visualizer.SUCCESS){
                    state=HaySpectrumState(status="Bu yayın ses ölçümü sunmuyor");break
                }
                state=HaySpectrumState(HaySessionSpectrum(HaySessionAudioPolicy.level(waveform),HaySessionAudioPolicy.bands(fft)),"Gerçek ses spektrumu • 12 bant")
                // Retain only aggregate bars; no audio samples after each calculation.
                waveform.fill(0);fft.fill(0)
                delay(200)
            }
            if(!permitted())state=HaySpectrumState(status="Mikrofon izni kaldırıldı")
        }catch(c:kotlinx.coroutines.CancellationException){throw c}
        catch(_:Exception){state=HaySpectrumState(status="Ses ölçer bu cihazda kullanılamıyor")}
        finally{waveform.fill(0);fft.fill(0);runCatching{visualizer.setEnabled(false)};runCatching{visualizer.release()}}
    }
    return if(owner&&foreground&&visible&&playing&&optIn)state else state.copy(frame=null)
}

/** A non-global Android effect; never claim a codec's DRC or guaranteed acoustic output. */
@androidx.annotation.RequiresApi(28)
private fun createHayNightEffect(session:Int,channels:Int,preset:HayNightDynamicsPreset):DynamicsProcessing? {
    val threshold=preset.compressionThreshold
    val compression=threshold!=null
    var effect:DynamicsProcessing?=null
    var retained=false
    try {
        val config=DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_TIME_RESOLUTION,channels,false,0,
            compression,if(compression)1 else 0,false,0,true
        ).build()
        val created=DynamicsProcessing(0,session,config)
        effect=created
        check(created.hasControl()&&created.channelCount==channels)
        for(i in 0 until channels){
            if(threshold!=null){
                val band=DynamicsProcessing.MbcBand(true,20000f,15f,220f,preset.compressionRatio,
                    threshold,6f,-90f,preset.expanderRatio,preset.gain,preset.gain)
                val stage=DynamicsProcessing.Mbc(true,true,1)
                stage.setBand(0,band)
                created.setMbcByChannelIndex(i,stage)
                val actual=created.getMbcBandByChannelIndex(i,0)
                check(preset.matchesCompression(actual.threshold,actual.ratio,actual.preGain,actual.postGain,actual.expanderRatio))
            }
            created.setLimiterByChannelIndex(i,DynamicsProcessing.Limiter(true,true,0,5f,120f,4f,-18f,0f))
            val limiter=created.getLimiterByChannelIndex(i)
            check(kotlin.math.abs(limiter.threshold+18f)<.05f&&kotlin.math.abs(limiter.ratio-4f)<.05f&&kotlin.math.abs(limiter.postGain)<.05f)
        }
        check(created.setEnabled(true)==AudioEffect.SUCCESS&&created.enabled&&created.hasControl())
        retained=true
        return created
    }catch(_:Exception){return null}
    finally{if(!retained)effect?.let{releaseHayNightEffect(it)}}
}

@androidx.annotation.RequiresApi(28)
private fun releaseHayNightEffect(effect:DynamicsProcessing){
    runCatching{if(effect.hasControl())effect.setEnabled(false)}
    runCatching{effect.release()}
}

/** Explicit session-only effect; normal volume cap remains independent of effect support. */
@Composable internal fun rememberHaySessionLimiter(
    session:Int,channels:Int,optIn:Boolean,playing:Boolean,
    preset:HayNightDynamicsPreset=HayNightDynamicsPreset.PEAK_ONLY
):String{
    val context=LocalContext.current
    val foreground=rememberAudioForeground()
    val owner=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    var status by remember(session,optIn,preset){mutableStateOf("Gece ses işleme kapalı")}
    LaunchedEffect(session,channels,optIn,playing,foreground,owner,preset){
        status=when{
            !optIn->"Gece ses işleme kapalı"
            Build.VERSION.SDK_INT<28->"Gece ses efekti Android 9+ gerektirir"
            !playing||!foreground->"Gece ses işleme beklemede"
            session<=0||channels !in 1..8->"Gerçek ses oturumu / kanal bilgisi bekleniyor"
            else->"Gece ses işleme hazırlanıyor"
        }
        if(Build.VERSION.SDK_INT<28||!playing||!HaySessionAudioPolicy.limiterAllowed(optIn,owner,foreground,session,channels))return@LaunchedEffect
        if(context.checkSelfPermission(Manifest.permission.MODIFY_AUDIO_SETTINGS)!=PackageManager.PERMISSION_GRANTED){status="Android ses efekti izni yok";return@LaunchedEffect}
        if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN)return@LaunchedEffect
        val requested=createHayNightEffect(session,channels,preset)
        val fallback=requested==null&&preset!=HayNightDynamicsPreset.PEAK_ONLY
        val effect=requested?:if(fallback)createHayNightEffect(session,channels,HayNightDynamicsPreset.PEAK_ONLY)else null
        if(effect==null){
            status="Bu cihaz / ses yolu gece ses efektini desteklemiyor; normal ses sınırı korunuyor"
            return@LaunchedEffect
        }
        try{
            status=when {
                fallback->"Sıkıştırma desteklenmedi; yalnız tepe sınırlayıcı isteği etkin"
                preset.compressionThreshold!=null->"${preset.title}: Android oturum sıkıştırması + tepe sınırı isteği etkin"
                else->"Oturum tepe sınırlayıcısı isteği etkin • −18 dBFS / 4:1"
            }
            while(AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&effect.hasControl()&&effect.enabled)delay(500)
            status="Gece ses efekti denetimi kaybedildi"
        }catch(c:kotlinx.coroutines.CancellationException){throw c}
        catch(_:Exception){status="Gece ses efekti etkin tutulamadı; normal ses sınırı korunuyor"}
        finally{releaseHayNightEffect(effect)}
    }
    return when{
        !owner||!optIn->"Gece ses işleme kapalı"
        !foreground||!playing->"Gece ses işleme beklemede"
        else->status
    }
}

private fun hayAudioDeviceLabel(device:AudioDeviceInfo):String{
    val category=when(device.type){
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER->"Hoparlör"
        AudioDeviceInfo.TYPE_HDMI,AudioDeviceInfo.TYPE_HDMI_ARC->"HDMI"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,AudioDeviceInfo.TYPE_BLUETOOTH_SCO->"Bluetooth"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,AudioDeviceInfo.TYPE_WIRED_HEADSET->"Kablolu kulaklık"
        AudioDeviceInfo.TYPE_USB_DEVICE,AudioDeviceInfo.TYPE_USB_HEADSET->"USB ses"
        else->"Android ses aygıtı"
    }
    val label=device.productName.toString().take(80)
    return if(label.isBlank())category else "$category • $label"
}

@Composable internal fun HaySessionOutputPanel(music:Boolean=true){
    val context=LocalContext.current
    val foreground=rememberAudioForeground()
    val owner=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    var outputs by remember{mutableStateOf(emptyList<String>())}
    var expected by remember{mutableStateOf(emptyList<String>())}
    var status by remember{mutableStateOf("")}
    LaunchedEffect(foreground,owner,music){
        outputs=emptyList();expected=emptyList()
        if(!foreground||!owner)return@LaunchedEffect
        while(AdvancedPrefs.get(context).profile==HayalProfile.MAIN){
            val manager=context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            outputs=if(Build.VERSION.SDK_INT>=23)runCatching{manager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty().map(::hayAudioDeviceLabel).distinct().take(12)}.getOrDefault(emptyList())else emptyList()
            expected=if(Build.VERSION.SDK_INT>=33)runCatching{
                val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(if(music)AudioAttributes.CONTENT_TYPE_MUSIC else AudioAttributes.CONTENT_TYPE_MOVIE).build()
                manager?.getAudioDevicesForAttributes(attributes).orEmpty().map(::hayAudioDeviceLabel).distinct().take(12)
            }.getOrDefault(emptyList())else emptyList()
            delay(1500)
        }
    }
    if(!owner)return
    Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
        Text("Ses çıkışı",fontSize=13.sp)
        Text(if(expected.isEmpty())"Android bu oturum için yön tahmini sunmuyor." else "Android medya yön tahmini: ${expected.joinToString(" / ")}",fontSize=11.sp)
        Text(if(outputs.isEmpty())"Bağlı çıkış aygıtı bildirilmiyor." else "Bağlı aygıtlar (gerçek yön garantisi değildir): ${outputs.joinToString(" / ")}",fontSize=11.sp)
        HayTvTextButton(onClick={
            if(foreground&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN){
                val opened=Build.VERSION.SDK_INT>=34&&runCatching{MediaRouter2.getInstance(context).showSystemOutputSwitcher()}.getOrDefault(false)
                if(opened)status="Android çıkış seçici açıldı"
                else{
                    status=if(runCatching{context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS));true}.getOrDefault(false))
                        "Android ses ayarları açıldı; doğrudan seçici bu cihazda kullanılamıyor."
                    else "Bu cihazda Android ses çıkışı seçicisi / ayarları bulunamadı."
                }
            }
        }){Text("Android ses çıkışını aç")}
        if(status.isNotBlank())Text(status,fontSize=11.sp)
    }
}

/** Attach above the full Player settings dialog so the optional limiter survives closing it. */
internal class HayPlayerAudioStudioState {
    var limiterOptIn by mutableStateOf(false)
    var dynamicsPreset by mutableStateOf(HayNightDynamicsPreset.PEAK_ONLY)
    var session by mutableIntStateOf(0);internal set
    var channels by mutableIntStateOf(0);internal set
    var status by mutableStateOf("");internal set
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable internal fun rememberHayPlayerAudioStudio(player:androidx.media3.exoplayer.ExoPlayer,scope:String,allowed:Boolean,night:Boolean,playing:Boolean):HayPlayerAudioStudioState{
    val context=LocalContext.current
    val state=remember(player,scope){HayPlayerAudioStudioState()}
    DisposableEffect(player,state,allowed){
        fun trackCount(tracks:androidx.media3.common.Tracks)=tracks.groups.asSequence().filter{it.type==androidx.media3.common.C.TRACK_TYPE_AUDIO}
            .flatMap{group->(0 until group.length).asSequence().filter{group.isTrackSelected(it)}.map{group.getTrackFormat(it).channelCount}}.firstOrNull{it in 1..8}?:0
        val listener=object:androidx.media3.common.Player.Listener{
            override fun onAudioSessionIdChanged(audioSessionId:Int){state.session=audioSessionId}
            override fun onTracksChanged(tracks:androidx.media3.common.Tracks){state.channels=trackCount(tracks)}
        }
        if(allowed){state.session=player.audioSessionId;state.channels=trackCount(player.currentTracks);player.addListener(listener)}
        else {state.session=0;state.channels=0;state.limiterOptIn=false;state.dynamicsPreset=HayNightDynamicsPreset.PEAK_ONLY}
        onDispose{if(allowed)player.removeListener(listener)}
    }
    val result=rememberHaySessionLimiter(state.session,state.channels,state.limiterOptIn&&allowed&&night,
        playing&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN,state.dynamicsPreset)
    SideEffect{state.status=result}
    return state
}
@Composable internal fun HayPlayerAudioStudioPanel(state:HayPlayerAudioStudioState,night:Boolean,music:Boolean){
    val context=LocalContext.current
    if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN)return
    Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text(state.status,fontSize=11.sp)
        HayTvTextButton(enabled=night,onClick={
            if(AdvancedPrefs.get(context).profile==HayalProfile.MAIN)state.limiterOptIn=!state.limiterOptIn
        }){Text(if(state.limiterOptIn)"Gece ses işlemeyi kapat" else "Bu oturumda gece ses işlemeyi aç")}
        if(night&&state.limiterOptIn){
            Text("Gece ses profili",fontSize=12.sp)
            HayNightDynamicsPreset.entries.forEach{preset->
                HayTvTextButton(onClick={
                    if(AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&state.limiterOptIn)state.dynamicsPreset=preset
                }){Text((if(state.dynamicsPreset==preset)"✓ "else "")+preset.title)}
            }
            Text("Dengeli ve sessiz profiller yüksek sesleri sıkıştırır; sessiz sesi yükseltmez.",fontSize=10.sp)
        }
        Text("Cihaz desteklerse yalnız bu ses oturumu; gerçek ses yolu, codec DRC ve donanım etkisi garanti değildir.",fontSize=10.sp)
        HaySessionOutputPanel(music=music)
    }
}
