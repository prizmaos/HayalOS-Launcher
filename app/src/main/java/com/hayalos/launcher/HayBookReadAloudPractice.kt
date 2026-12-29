package com.hayalos.launcher

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

/** One explicit on-device utterance; private numeric summary saving is an independent owner action. */
@Composable internal fun HayBookReadAloudPractice(page:String,allowed:Boolean,isCurrent:()->Boolean){
    val ctx=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val palette=LocalHayBookPalette.current
    val phrase=remember(page){HayBookReadAloudPolicy.prompt(page)}
    val latestCurrent by rememberUpdatedState(isCurrent)
    val latestAllowed by rememberUpdatedState(allowed)
    val supported=remember{Build.VERSION.SDK_INT>=31&&runCatching{SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)}.getOrDefault(false)}
    var foreground by remember{mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    var session by remember(phrase){mutableStateOf<Int?>(null)}
    var counter by remember(phrase){mutableIntStateOf(0)}
    var pendingPermission by remember(phrase){mutableStateOf(false)}
    var status by remember(phrase){mutableStateOf("Mikrofon kapalı")}
    var transcript by remember(phrase){mutableStateOf("")}
    var result by remember(phrase){mutableStateOf<HayBookReadAloudPolicy.Result?>(null)}
    val permit=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        val requested=pendingPermission;pendingPermission=false
        if(requested&&granted&&supported&&foreground&&latestAllowed&&latestCurrent()&&AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN&&HayalSections.enabled(ctx,"book")){
            transcript="";result=null;counter++;session=counter
        }else status=if(granted)"Alıştırma artık etkin değil." else "Mikrofon izni verilmedi."
    }
    DisposableEffect(lifecycle){
        val observer=LifecycleEventObserver{_,_->
            foreground=lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycle.addObserver(observer);onDispose{lifecycle.removeObserver(observer)}
    }
    fun ownerCurrent()=foreground&&latestAllowed&&latestCurrent()&&AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN&&HayalSections.enabled(ctx,"book")
    val canListen=supported&&phrase!=null&&ownerCurrent()
    LaunchedEffect(canListen){
        if(!canListen){session=null;pendingPermission=false;transcript="";result=null;status="Mikrofon kapalı"}
    }
    LaunchedEffect(session,canListen){
        val id=session?:return@LaunchedEffect
        if(!canListen)return@LaunchedEffect
        repeat(60){
            delay(250)
            if(session!=id)return@LaunchedEffect
            if(!ownerCurrent()||ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
                session=null;transcript="";result=null;status="Mikrofon kapalı";return@LaunchedEffect
            }
        }
        if(session==id){session=null;status="Süre doldu; yeniden başlatabilirsin."}
    }
    DisposableEffect(session,canListen,phrase){
        val ticket=session
        var alive=true
        var engine:SpeechRecognizer?=null
        fun valid()=alive&&ticket!=null&&session==ticket&&ownerCurrent()&&ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED
        if(canListen&&ticket!=null&&phrase!=null&&ownerCurrent()&&
            ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED&&Build.VERSION.SDK_INT>=31){
            try{
                val recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx);engine=recognizer
                recognizer.setRecognitionListener(object:RecognitionListener{
                    override fun onReadyForSpeech(params:Bundle?){if(valid())status="Dinliyorum • metni oku"}
                    override fun onBeginningOfSpeech(){}
                    override fun onRmsChanged(rmsdB:Float){}
                    override fun onBufferReceived(buffer:ByteArray?){}
                    override fun onEndOfSpeech(){if(valid())status="Tanınan kelimeler hesaplanıyor"}
                    override fun onError(error:Int){if(valid()){status="Ses tanınamadı veya yerel dil paketi eksik. Yeniden dene.";session=null}}
                    override fun onResults(results:Bundle?){
                        if(valid()){
                            transcript=results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().take(1000)
                            result=HayBookReadAloudPolicy.compare(phrase,transcript)
                            status=if(result!=null)"Alıştırma tamamlandı." else "Kelime tanınamadı."
                            session=null
                        }
                    }
                    override fun onPartialResults(partialResults:Bundle?){}
                    override fun onEvent(eventType:Int,params:Bundle?){}
                })
                status="Yerel mikrofon hazırlanıyor"
                recognizer.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE,"tr-TR")
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,false)
                })
            }catch(_:Exception){status="Cihaz içi ses tanıma başlatılamadı.";session=null}
        }else if(ticket!=null){session=null}
        onDispose{alive=false;runCatching{engine?.cancel()};runCatching{engine?.destroy()}}
    }
    if(!ownerCurrent())return
    Text("Sesli okuma denemesi",color=palette.accent,fontWeight=FontWeight.Bold,fontSize=15.sp)
    Text("Yalnız cihaz içi tanıma. HayBook ses dosyası veya konuşma metni saklamaz. Özet isteğe bağlıdır; kelime eşleşmesi telaffuz puanı değildir.",color=palette.muted,fontSize=11.sp)
    if(phrase==null)Text("Bu sayfada alıştırmaya uygun kısa metin bulunamadı.",color=palette.muted)
    else Text(phrase,color=palette.ink,fontSize=18.sp)
    if(!supported)Text("Bu özellik Android 12+ ve cihaz içi Türkçe konuşma tanıma gerektirir. Çevrimiçi motora geçilmez.",color=palette.muted)
    else if(phrase!=null)BookKey(if(session!=null)"Dinlemeyi durdur" else "Mikrofonu aç ve oku",Icons.Rounded.Mic,Modifier.fillMaxWidth()){
        if(session!=null){session=null;status="Mikrofon kapalı"}
        else if(canListen&&ownerCurrent()&&!pendingPermission){
            if(ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){
                transcript="";result=null;counter++;session=counter
            }else{pendingPermission=true;permit.launch(Manifest.permission.RECORD_AUDIO)}
        }
    }
    Text(status,color=palette.accent,fontSize=12.sp)
    if(ownerCurrent()&&transcript.isNotBlank())Text("Tanınan: "+transcript,color=palette.muted,fontSize=12.sp)
    if(ownerCurrent())result?.let{Text("Kelime eşleşmesi: %${it.agreement} • ${it.heardWords}/${it.targetWords} kelime",color=palette.ink,fontWeight=FontWeight.Bold)}
    HayBookReadAloudHistoryPanel(result.takeIf{session==null},counter,foreground&&allowed&&session==null,::ownerCurrent)
}
