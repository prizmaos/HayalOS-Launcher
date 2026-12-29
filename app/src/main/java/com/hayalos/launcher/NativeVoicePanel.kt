package com.hayalos.launcher

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

internal object NativeVoiceAliasStore {
    private fun prefs(context:Context)=context.getSharedPreferences("hayal_native_voice",Context.MODE_PRIVATE)
    fun read(context:Context):Map<String,String> {
        if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN)return emptyMap()
        return prefs(context).all.entries.mapNotNull{(key,value)->
            val target=value as? String ?:return@mapNotNull null
            if(NativeVoicePolicy.aliasKey(key)==key&&NativeVoicePolicy.choices(true).any{it.target==target})key to target else null
        }.sortedBy{it.first}.take(12).toMap()
    }
    @Synchronized fun set(context:Context,raw:String,target:String?):Boolean {
        if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN)return false
        val key=NativeVoicePolicy.aliasKey(raw)?:return false
        val existing=read(context)
        if(target==null)return prefs(context).edit().remove(key).commit()
        if(NativeVoicePolicy.choices(true).none{it.target==target}||
            (key !in existing&&existing.size>=12))return false
        return AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&prefs(context).edit().putString(key,target).commit()
    }
}

internal class NativeVoiceState {
    var active by mutableStateOf(false)
    var status by mutableStateOf("Mikrofon kapalı")
    var heard by mutableStateOf("")
    var confidence by mutableStateOf<Float?>(null)
    var engineId by mutableStateOf(NativeVoiceEnginePrefs.SYSTEM)
    internal var awaitingPermission=false
}

/** One explicit press per utterance, no auto retry, no background/audio retention. */
@Composable internal fun rememberNativeVoice(profile:HayalProfile):Pair<NativeVoiceState,()->Unit>{
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val state=remember(profile){NativeVoiceState().also{it.engineId=NativeVoiceEnginePrefs.selected(context,profile)}}
    var foreground by remember(lifecycle){mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    DisposableEffect(lifecycle,state){
        val observer=LifecycleEventObserver{_,_->
            foreground=lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if(!foreground){state.active=false;state.heard="";state.status="Mikrofon durduruldu"}
        }
        lifecycle.addObserver(observer)
        onDispose{state.active=false;lifecycle.removeObserver(observer)}
    }
    val currentProfile by rememberUpdatedState(profile)
    var permissionProfile by remember{mutableStateOf<HayalProfile?>(null)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        val requested=permissionProfile
        val awaiting=state.awaitingPermission
        permissionProfile=null
        state.awaitingPermission=false
        if(granted&&awaiting&&requested==currentProfile&&foreground&&AdvancedPrefs.get(context).profile==currentProfile){
            state.active=true;state.status="Mikrofon hazırlanıyor"
        }else state.status=if(granted)"Yeniden dinle düğmesine basın" else "Mikrofon izni verilmedi"
    }
    LaunchedEffect(state.active,foreground,state.engineId,profile){
        if(!state.active||!foreground)return@LaunchedEffect
        if(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            state.active=false;state.status="Mikrofon izni gerekli";return@LaunchedEffect
        }
        val selected=NativeVoiceEnginePrefs.choices(context,profile).firstOrNull{it.id==state.engineId}
        if(selected==null){state.active=false;state.status="Seçili motor artık mevcut değil; başka motor seçin";return@LaunchedEffect}
        val local=selected.local
        if((local&&(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)))||
            (!local&&selected.component==null&&!SpeechRecognizer.isRecognitionAvailable(context))){
            state.active=false;state.status=if(local)"Cihaz içi motor bulunamadı" else "Ses tanıma hizmeti bulunamadı";return@LaunchedEffect
        }
        val engine=runCatching{
            if(local&&Build.VERSION.SDK_INT>=31)SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            else if(selected.component!=null)SpeechRecognizer.createSpeechRecognizer(context,selected.component)
            else SpeechRecognizer.createSpeechRecognizer(context)
        }.getOrElse{state.active=false;state.status="Ses motoru başlatılamadı";return@LaunchedEffect}
        var finished=false
        fun end(message:String){
            if(finished)return
            finished=true;state.status=message;state.active=false
        }
        try{
        engine.setRecognitionListener(object:RecognitionListener{
            override fun onReadyForSpeech(params:Bundle?){if(!finished&&state.active)state.status="Dinliyorum • Türkçe"}
            override fun onBeginningOfSpeech(){if(!finished&&state.active)state.status="Konuşma alınıyor"}
            override fun onRmsChanged(rmsdB:Float){}
            override fun onBufferReceived(buffer:ByteArray?){}
            override fun onEndOfSpeech(){if(!finished&&state.active)state.status="Sonuç bekleniyor"}
            override fun onError(error:Int){if(!state.active)return;end(when(error){
                SpeechRecognizer.ERROR_NO_MATCH->"Anlaşılmadı; tekrar deneyin"
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT->"Konuşma zaman aşımı"
                SpeechRecognizer.ERROR_NETWORK,SpeechRecognizer.ERROR_NETWORK_TIMEOUT->"Ağ veya motor kullanılamıyor"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS->"Mikrofon izni gerekli"
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY->"Mikrofon meşgul"
                else->"Ses tanıma hatası ($error)"
            })}
            override fun onResults(results:Bundle?){
                if(finished||!state.active||!foreground||AdvancedPrefs.get(context).profile!=profile||
                    context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)return
                val best=results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim().take(100)
                state.confidence=results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)?.firstOrNull()
                state.heard=best
                end(if(best.isBlank())"Metin alınamadı" else if(!NativeVoicePolicy.acceptConfidence(state.confidence))"Düşük güven • metni kontrol edin" else "Metin hazır • işlem için onay gerekir")
            }
            override fun onPartialResults(partialResults:Bundle?){}
            override fun onEvent(eventType:Int,params:Bundle?){}
        })
            engine.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE,"tr-TR")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,false)
                if(local)putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
            })
            delay(15_000L)
            end("15 saniye zaman aşımı • tekrar deneyin")
        }catch(c:kotlinx.coroutines.CancellationException){throw c}
        catch(e:Exception){end("Ses tanıma başlatılamadı")}
        finally{finished=true;runCatching{engine.cancel()};runCatching{engine.destroy()}}
    }
    val toggle:()->Unit={
        if(state.active){state.active=false;state.heard="";state.status="Mikrofon kapalı"}
        else if(!state.awaitingPermission&&foreground&&AdvancedPrefs.get(context).profile==profile){
            state.heard="";state.confidence=null
            if(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){
                state.active=true;state.status="Mikrofon hazırlanıyor"
            }else{state.awaitingPermission=true;permissionProfile=profile;permission.launch(Manifest.permission.RECORD_AUDIO)}
        }
    }
    return state to toggle
}

@Composable internal fun NativeVoiceAliasEditor(context:Context,onChanged:()->Unit){
    if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN)return
    val theme=LocalTheme.current
    var raw by remember{mutableStateOf("")}
    var index by remember{mutableIntStateOf(0)}
    var message by remember{mutableStateOf("")}
    var revision by remember{mutableIntStateOf(0)}
    val list=remember(revision){NativeVoiceAliasStore.read(context)}
    val choices=NativeVoicePolicy.choices(true)
    val current=choices[index.coerceIn(0,choices.lastIndex)]
    Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text("Takma adlar • ${list.size}/12 • yalnız ana profil",color=homeInk(theme),fontSize=12.sp)
        HayalGatedTextField(raw,{raw=it.take(64)},Modifier.fillMaxWidth(),label={Text("Hayal salon")},singleLine=true)
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            GlassButton(current.label,Icons.Rounded.ArrowForward,Modifier.weight(1f)){index=(index+1)%choices.size}
            GlassButton("Kaydet",Icons.Rounded.Check,Modifier.weight(1f)){
                message=if(NativeVoiceAliasStore.set(context,raw,current.target)){revision++;onChanged();raw="";"Kaydedildi"} else "Hayal ile başlayan benzersiz bir ifade girin; en çok 12."
            }
        }
        var selected by remember(revision){mutableIntStateOf(0)}
        val entry=list.entries.toList().getOrNull(selected)
        if(entry!=null)Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            GlassButton("${entry.key} → ${choices.firstOrNull{it.target==entry.value}?.label.orEmpty()}",Icons.Rounded.ArrowForward,Modifier.weight(1f)){selected=(selected+1)%list.size}
            GlassButton("Sil",Icons.Rounded.Delete,Modifier.weight(.45f)){
                if(NativeVoiceAliasStore.set(context,entry.key,null)){revision++;onChanged();message="Silindi"}
            }
        }
        if(message.isNotBlank())Text(message,color=homeMuted(theme),fontSize=10.sp)
    }
}
