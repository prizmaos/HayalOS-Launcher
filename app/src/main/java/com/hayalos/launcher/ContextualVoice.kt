package com.hayalos.launcher

import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.speech.SpeechRecognizer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Local section commands are review-only, with no playback, pairing, transfer or setting mutation. */
internal object ContextualVoicePolicy {
    enum class Area { PLAYER, CAST, SETTINGS }
    data class Command(val target:String,val label:String,val query:String="")
    private val cast = mapOf(
        "eslestirme" to Command("pair","Eşleştirme koduna git"),
        "eslestir" to Command("pair","Eşleştirme koduna git"),
        "qr kod" to Command("pair","Eşleştirme koduna git"),
        "cihazlar" to Command("devices","Cihazlar bölümüne git"),
        "bagli cihazlar" to Command("devices","Cihazlar bölümüne git"),
        "yansitma" to Command("cast","Yansıtma bölümüne git"),
        "pwa" to Command("relay","PWA bağlantı bölümüne git"),
        "kayitlar" to Command("record","Kayıt bölümüne git"),
        "aktarimlar" to Command("transfer","Aktarım listesine git"),
        "dosya aktarimi" to Command("transfer","Aktarım listesine git")
    )
    fun resolve(area:Area,raw:String,owner:Boolean):Command? {
        if(raw.length !in 1..100 || (area!=Area.PLAYER&&!owner))return null
        val normalized=normalizeHayVoice(raw)
        if(normalized.isBlank())return null
        if(area==Area.CAST)return cast[normalized.removeSuffix(" goster").removeSuffix(" ac")]
        val prefix=if(area==Area.SETTINGS)listOf("ayarlarda ","ayar ara ","ara ") else listOf("kanal ara ","film ara ","dizi ara ","radyo ara ","bolum ara ","ara ")
        val query=prefix.firstOrNull{normalized.startsWith(it)}?.let{matched->
            normalized.removePrefix(matched).let{if(matched=="ayarlarda ")it.removeSuffix(" ara")else it}
        }?:normalized.removeSuffix(" ara")
        if(query.isBlank()||query in setOf("ara","sil","ac","kapat","baslat","ayar","kanal","film","dizi","radyo"))return null
        return Command("search",if(area==Area.SETTINGS)"Ayarlarda ara" else "İçerik listesinde ara",query.take(64))
    }
}

/** Only exported Android recognition services holding the required service binding permission. */
internal object NativeVoiceEnginePrefs {
    data class Engine(val id:String,val label:String,val component:ComponentName?=null,val local:Boolean=false)
    const val SYSTEM="system"
    const val LOCAL="local"
    private fun prefs(context:Context)=context.getSharedPreferences("hayal_native_voice_engine",Context.MODE_PRIVATE)
    fun choices(context:Context,profile:HayalProfile):List<Engine>{
        val result=mutableListOf(Engine(SYSTEM,"Android varsayılan motoru"))
        if(Build.VERSION.SDK_INT>=31&&SpeechRecognizer.isOnDeviceRecognitionAvailable(context))
            result.add(Engine(LOCAL,"Android cihaz içi motoru",local=true))
        // Restricted profiles may use the OS default/local engine; no arbitrary service selection.
        if(profile==HayalProfile.MAIN){
            val services=context.packageManager.queryIntentServices(Intent("android.speech.RecognitionService"),0)
            services.mapNotNull{item->
                val info=item.serviceInfo?:return@mapNotNull null
                if(!info.exported||!info.enabled||!info.applicationInfo.enabled||
                    info.permission!="android.permission.BIND_SPEECH_RECOGNIZER")return@mapNotNull null
                val component=ComponentName(info.packageName,info.name)
                Engine(component.flattenToString(),item.loadLabel(context.packageManager).toString().take(60),component)
            }.distinctBy{it.id}.sortedBy{it.label}.take(20).let{result.addAll(it)}
        }
        return result
    }
    fun selected(context:Context,profile:HayalProfile):String=
        prefs(context).getString("engine_${profile.name}",SYSTEM)?:SYSTEM
    fun select(context:Context,profile:HayalProfile,id:String):Boolean{
        if(AdvancedPrefs.get(context).profile!=profile||choices(context,profile).none{it.id==id})return false
        return prefs(context).edit().putString("engine_${profile.name}",id).commit()
    }
    fun microphoneSummary(context:Context):String{
        val audio=context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager?:return "Giriş aygıtları okunamadı"
        return runCatching{audio.getDevices(AudioManager.GET_DEVICES_INPUTS).filter{it.isSource}.map{it.productName.toString().take(35)}.distinct().take(5).joinToString(", ").ifBlank{"Giriş aygıtı bildirilmedi"}}.getOrDefault("Giriş aygıtları okunamadı")
    }
}

@Composable internal fun NativeVoiceEnginePanel(profile:HayalProfile,voice:NativeVoiceState){
    val context=LocalContext.current
    val choices=NativeVoiceEnginePrefs.choices(context,profile)
    val current=choices.firstOrNull{it.id==voice.engineId}
    val theme=LocalTheme.current
    GlassButton(current?.label ?: "Önceki motor artık mevcut değil",Icons.Rounded.Mic,Modifier.fillMaxWidth().testTag("native_voice_engine")){
        if(!voice.active&&!voice.awaitingPermission&&AdvancedPrefs.get(context).profile==profile){
            val next=choices[(choices.indexOfFirst{it.id==voice.engineId}+1)%choices.size]
            if(NativeVoiceEnginePrefs.select(context,profile,next.id)){voice.engineId=next.id;voice.heard="";voice.confidence=null}
        }
    }
    Text(if(current?.local==true)"Cihaz içi tanıma seçili; Türkçe dil desteği motorun yanıtına bağlı. Ağ motoruna otomatik geçilmez."
        else "Sistem veya seçilen hizmet kendi ağ ve mikrofon kurallarını uygulayabilir.",color=homeMuted(theme),fontSize=11.sp)
    Text("Android girişleri: "+NativeVoiceEnginePrefs.microphoneSummary(context),color=homeMuted(theme),fontSize=10.sp)
    Text("Ses tanıma hizmeti mikrofon yönlendirmesini Android üzerinden yönetir; bu ekranda donanım girişi zorlanamaz.",color=homeMuted(theme),fontSize=10.sp)
}

@Composable internal fun ContextualVoiceDialog(area:ContextualVoicePolicy.Area,onClose:()->Unit,onConfirm:(ContextualVoicePolicy.Command)->Unit){
    val context=LocalContext.current
    val profile=AdvancedPrefs.get(context).profile
    val owner=profile==HayalProfile.MAIN
    val(voice,toggle)=rememberNativeVoice(profile)
    val command=voice.heard.takeIf{NativeVoicePolicy.acceptConfidence(voice.confidence)}
        ?.let{ContextualVoicePolicy.resolve(area,it,owner)}
    AlertDialog(onDismissRequest=onClose,title={Text("Bölüme özel sesli arama")},text={
        Column(Modifier.fillMaxWidth().heightIn(max=300.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
            Text(when(area){
                ContextualVoicePolicy.Area.PLAYER->"Kanal / film / dizi adı söyle; yalnızca mevcut içerik listesinde ara."
                ContextualVoicePolicy.Area.SETTINGS->"Örnek: Ayarlarda bildirim ara. Ayar değerleri değişmez."
                ContextualVoicePolicy.Area.CAST->"Örnek: QR kod, cihazlar, yansıtma, PWA, kayıtlar, aktarımlar. Yalnızca bölüme gider."
            })
            NativeVoiceEnginePanel(profile,voice)
            GlassButton(if(voice.active)"Durdur" else "Dinle",if(voice.active)Icons.Rounded.MicOff else Icons.Rounded.Mic,Modifier.fillMaxWidth(),selected=voice.active,onClick=toggle)
            Text(voice.status,fontSize=12.sp)
            if(voice.heard.isNotBlank())Text("Duyulan: ${voice.heard}",fontSize=12.sp)
            if(command!=null)Text(command.label+if(command.query.isNotBlank())": ${command.query}" else "",fontSize=14.sp)
        }
    },confirmButton={
        TextButton(enabled=command!=null&&!voice.active,onClick={
            val fresh=AdvancedPrefs.get(context).profile
            val verified=ContextualVoicePolicy.resolve(area,voice.heard,fresh==HayalProfile.MAIN)
            if(fresh==profile&&verified!=null&&verified==command&&!voice.active&&NativeVoicePolicy.acceptConfidence(voice.confidence)){
                voice.heard="";onConfirm(verified);onClose()
            }
        }){Text("Onayla")}
    },dismissButton={TextButton(onClick=onClose){Text("Vazgeç")}})
}
