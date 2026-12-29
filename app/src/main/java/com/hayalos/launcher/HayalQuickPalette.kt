package com.hayalos.launcher

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal object QuickPalettePolicy {
    enum class Kind { PAGE, BROWSE, APP }
    data class Entry(val id:String,val label:String,val detail:String,val kind:Kind,val target:String,val ownerOnly:Boolean=false,val original:String=label)
    fun rank(entries:List<Entry>,query:String,owner:Boolean):List<Entry> {
        val allowed=entries.filter{owner||!it.ownerOnly}.distinctBy{it.id}
        return AppSearchPolicy.rankVisible(allowed,query.take(100)){
            AppSearchPolicy.matchScore(it.label,it.target,it.detail,query,it.original)
        }.take(100)
    }
    fun safePage(target:String):Boolean=target in setOf("home","apps","haytv","haybook","haycast","notif","control","recent","settings","perf","permissions","update","wallpaper","icons","studio","safe_area","keytest","storage_overview","modules","guide","about")
    fun safeBrowse(target:String):Boolean=target in setOf("live","movie","series","radio")
    data class Query(val value:String,val expires:Long)
    fun query(raw:String,now:Long,owner:Boolean):Query? {
        val text=raw.trim().take(100)
        return if(!owner||text.isBlank()||now<0||now>Long.MAX_VALUE-15000)null else Query(text,now+15000)
    }
    fun consume(q:Query?,now:Long,owner:Boolean):String? =
        q?.value?.takeIf{owner&&now>=0&&now<q.expires}
}

/** One-time, in-memory search navigation; never stores the user's query or executes settings. */
internal object QuickPaletteSettingsQuery {
    var request by mutableStateOf<QuickPalettePolicy.Query?>(null);private set
    fun post(context:Context,text:String):Boolean{
        request=QuickPalettePolicy.query(text,SystemClock.elapsedRealtime(),AdvancedPrefs.get(context).profile==HayalProfile.MAIN)
        return request!=null
    }
    fun consume(context:Context,expected:QuickPalettePolicy.Query?):String?{
        val current=request
        if(current==null||current!==expected)return null
        request=null
        return QuickPalettePolicy.consume(current,SystemClock.elapsedRealtime(),AdvancedPrefs.get(context).profile==HayalProfile.MAIN)
    }
}

/** Same-page local Player navigation has a separate scoped, expiring one-use route. */
internal object QuickPaletteBrowseRequest {
    data class Request(val mode:String,val profile:HayalProfile,val deadline:Long)
    var request by mutableStateOf<Request?>(null);private set
    fun post(context:Context,mode:String):Boolean{
        if(!QuickPalettePolicy.safeBrowse(mode)||!HayalSections.enabled(context,"player"))return false
        request=Request(mode,AdvancedPrefs.get(context).profile,SystemClock.elapsedRealtime()+15_000)
        return true
    }
    fun consume(context:Context,expected:Request?):String?{
        val current=request?:return null
        if(current!==expected)return null
        request=null
        return current.mode.takeIf{current.profile==AdvancedPrefs.get(context).profile&&
            SystemClock.elapsedRealtime()<current.deadline&&HayalSections.enabled(context,"player")}
    }
}

private fun paletteModules():List<QuickPalettePolicy.Entry>{
    fun page(route:String,title:String,desc:String,owner:Boolean=false)=QuickPalettePolicy.Entry("page:$route",title,desc,QuickPalettePolicy.Kind.PAGE,route,owner)
    fun browse(mode:String,title:String,desc:String)=QuickPalettePolicy.Entry("browse:$mode",title,desc,QuickPalettePolicy.Kind.BROWSE,mode)
    return listOf(
        page("home","Ana ekran","Raflar, ana menü, dock"),page("apps","Uygulamalar","Tüm izinli uygulamalar"),
        page("haytv","HayPlayer","Oynatıcı ve içerik merkezi"),browse("live","Canlı TV","HayPlayer, kanallar, EPG"),browse("movie","Filmler","HayPlayer film kataloğu"),
        browse("series","Diziler","HayPlayer sezon ve bölümler"),browse("radio","Radyo","HayPlayer radyo dizini"),
        page("haybook","HayBook","Kütüphane, kitaplar, sesli okuma, sınav"),
        page("haycast","HayCast","Telefon kumandası, ekran ve dosya paylaşımı",true),
        page("notif","Bildirim merkezi","Uygulama ve okundu filtreleri",true),
        page("recent","Son uygulamalar","Açık uygulamalar",true),
        page("control","Kontrol merkezi","Hızlı sistem araçları",true),
        page("settings","HayalOS ayarları","Tüm ayar kategorileri",true),
        page("perf","Sistem sağlığı","Ağ laboratuvarı, RAM, FPS, performans",true),page("permissions","İzinler","Android sistem erişimleri",true),
        page("update","Güncelleme merkezi","Sürüm, APK, kontrol ve notlar",true),page("wallpaper","Duvar kâğıdı","Arka plan, galeri",true),
        page("icons","Simge stüdyosu","İkon ve logo görünümü",true),page("studio","Kişiselleştirme stüdyosu","Görünüm, renk, kart",true),
        page("safe_area","Ekran kenarı kalibrasyonu","TV güvenli alanı",true),page("keytest","Kumanda testi","Tuş, gamepad, gecikme",true),
        page("storage_overview","Depolama merkezi","Uygulama dosyaları ve önbellek",true),page("modules","Modül merkezi","HayPlayer, HayBook ve HayCast",true),
        page("guide","Kullanım rehberi","Yardım ve talimatlar",true),page("about","Hakkında","HayalOS bilgileri",true)
    )
}

@Composable
internal fun HayalQuickActionPalette(ui:UiCtx,onClose:()->Unit,onBack:()->Unit){
    val context=LocalContext.current
    val advanced=AdvancedPrefs.get(context)
    val owner=advanced.profile==HayalProfile.MAIN
    val theme=LocalTheme.current
    var query by remember{mutableStateOf("")}
    var message by remember{mutableStateOf("")}
    var voiceBrowseMode by remember{mutableStateOf<String?>(null)}
    val focus=remember{FocusRequester()}
    val modules=paletteModules().filter{
        HayalSections.pageEnabled(context,if(it.kind==QuickPalettePolicy.Kind.BROWSE)"haytv" else it.target)
    }
    val apps=ui.apps.filter{it.pkg !in ui.store.hidden && advanced.canLaunch(it.pkg)}
        .map{QuickPalettePolicy.Entry("app:${it.pkg}",it.label,it.kind.label,QuickPalettePolicy.Kind.APP,it.pkg,original=it.originalLabel)}
    val results=QuickPalettePolicy.rank(modules+apps,query,owner)
    fun open(entry:QuickPalettePolicy.Entry){
        val currentOwner=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
        if(entry.ownerOnly&&!currentOwner){message="Bu işlem ana kullanıcı içindir.";return}
        when(entry.kind){
            QuickPalettePolicy.Kind.APP -> {
                val app=ui.apps.firstOrNull{it.pkg==entry.target&&it.pkg !in ui.store.hidden&&advanced.canLaunch(it.pkg)}
                if(app==null){message="Uygulama artık görünür veya izinli değil.";return}
                onClose();ui.open(app)
            }
            QuickPalettePolicy.Kind.PAGE -> {
                if(!QuickPalettePolicy.safePage(entry.target)||!HayalSections.pageEnabled(context,entry.target)){message="Bölüm kapalı veya kullanılamıyor.";return}
                onClose();ui.go(entry.target)
            }
            QuickPalettePolicy.Kind.BROWSE -> {
                if(!QuickPalettePolicy.safeBrowse(entry.target)||!HayalSections.pageEnabled(context,"haytv")){message="HayPlayer kapalı.";return}
                if(ui.currentPage in setOf("haytv","iptv","iptv_settings")){
                    if(QuickPaletteBrowseRequest.post(context,entry.target))onClose() else message="HayPlayer bölümü kullanılamıyor."
                }else{
                    IptvHomeContentRepository.requestOpen(context,"__browse_mode__",entry.target)
                    onClose();ui.go("haytv")
                }
            }
        }
    }
    fun openBrowse(mode:String){
        if(!QuickPalettePolicy.safeBrowse(mode)||!HayalSections.pageEnabled(context,"haytv")){message="HayPlayer kapalı.";return}
        if(ui.currentPage in setOf("haytv","iptv","iptv_settings")){
            if(QuickPaletteBrowseRequest.post(context,mode))onClose() else message="HayPlayer bölümü kullanılamıyor."
        }else{
            IptvHomeContentRepository.requestOpen(context,"__browse_mode__",mode)
            onClose();ui.go("haytv")
        }
    }
    val profile=advanced.profile
    val (voice,toggleVoice)=rememberNativeVoice(profile)
    var aliasesRevision by remember{mutableIntStateOf(0)}
    var showVoiceOptions by remember{mutableStateOf(false)}
    var noteDraft by remember(profile){mutableStateOf<String?>(null)}
    val aliases=remember(aliasesRevision,profile){NativeVoiceAliasStore.read(context)}
    val voiceReview=voice.heard.takeIf { NativeVoicePolicy.acceptConfidence(voice.confidence) }?.let{
        NativeVoicePolicy.resolve(it,owner,aliases)
    }
    LaunchedEffect(profile){voice.heard="";voice.active=false}
    fun confirmVoice(){
        val fresh=AdvancedPrefs.get(context).profile
        if(fresh!=profile||voice.active||voiceReview==null){voice.heard="";return}
        val verified=NativeVoicePolicy.resolve(voice.heard,fresh==HayalProfile.MAIN,NativeVoiceAliasStore.read(context))
        if(verified==null||verified!=voiceReview||!NativeVoicePolicy.acceptConfidence(voice.confidence)){voice.heard="";message="Komut değişti; tekrar dinle.";return}
        voice.heard=""
        if(verified.browse)openBrowse(verified.target)
        else{
            val entry=modules.firstOrNull{it.kind==QuickPalettePolicy.Kind.PAGE&&it.target==verified.target}
            if(entry!=null)open(entry) else message="Bölüm kapalı veya kullanılamıyor."
        }
    }
    HayalDialogFocusGuard("hayal_quick_palette",firstFocusRequester=focus)
    Dialog(onDismissRequest=onBack,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Column(Modifier.fillMaxWidth(.94f).widthIn(max=690.dp).fillMaxHeight(.9f).clip(RoundedCornerShape(22.dp))
            .background(homePanel(theme)).border(1.dp,theme.hues.a.copy(alpha=.7f),RoundedCornerShape(22.dp)).padding(14.dp).focusGroup(),
            verticalArrangement=Arrangement.spacedBy(7.dp)){
            Text("Hızlı işlem paleti",color=homeInk(theme),fontSize=21.sp,fontWeight=FontWeight.Bold)
            Text("Uygulama, içerik türü veya ayar ara • yalnız bu cihaz",color=homeMuted(theme),fontSize=11.sp)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                HayalGatedTextField(query,{query=it.take(100);message="";voiceBrowseMode=null},Modifier.weight(1f).focusRequester(focus).testTag("quick_palette_query"),
                    label={Text("Örneğin: radyo, ağ, kumanda, YouTube")},singleLine=true)
                GlassButton(
                    if(voice.active)"Durdur" else "Sesli asistan",
                    if(voice.active)Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    Modifier.heightIn(min=48.dp).testTag("quick_palette_voice_button"),
                    selected=voice.active,
                    onClick=toggleVoice
                )
            }
            Text("${voice.status} • Tek konuşma / 15 sn • Ses saklanmaz",color=homeMuted(theme),fontSize=10.sp)
            if(voice.heard.isNotBlank()){
                Text("Duyulan: “${voice.heard}”",color=homeInk(theme),fontSize=12.sp)
                Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    if(voiceReview!=null&&!voice.active)GlassButton("Onayla: ${voiceReview.label}",Icons.Rounded.Check,Modifier.weight(1f).testTag("native_voice_confirm"),onClick={confirmVoice()})
                    GlassButton("Arama metni",Icons.Rounded.Search,Modifier.weight(1f)){
                        if(AdvancedPrefs.get(context).profile==profile&&!voice.active){
                            val text=voice.heard
                            val route=HayalVoiceCommandPolicy.parseSingle(text,AdvancedPrefs.get(context).profile==HayalProfile.MAIN)
                            voiceBrowseMode=(route as? HayalVoiceCommandPolicy.Route.Browse)?.mode
                            query=when(route){
                                is HayalVoiceCommandPolicy.Route.Browse->route.filterQuery.ifBlank{text}
                                is HayalVoiceCommandPolicy.Route.SettingsSearch->route.query
                                else->text
                            }
                            voice.heard="";message="Metni düzenleyebilir ve sonuç seçebilirsiniz."
                        }
                    }
                    if(owner)GlassButton("Not",Icons.Rounded.Edit,Modifier.weight(.65f)){
                        if(!voice.active&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN){noteDraft=voice.heard;voice.heard="";showVoiceOptions=false}
                    }
                    GlassButton("İptal",Icons.Rounded.Close,Modifier.weight(.65f)){voice.heard="";voice.active=false}
                }
            }
            GlassButton(if(showVoiceOptions)"Ses seçeneklerini gizle" else "Ses seçenekleri ve komut rehberi",Icons.Rounded.Settings,Modifier.fillMaxWidth().testTag("native_voice_options")){showVoiceOptions=!showVoiceOptions}
            if(showVoiceOptions){
                Column(Modifier.heightIn(max=185.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                val localAvailable=android.os.Build.VERSION.SDK_INT>=31&&android.speech.SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    GlassButton(if(voice.localOnly)"Cihaz içi motor" else "Sistem motoru",Icons.Rounded.Mic,Modifier.weight(1f)){
                        if(!voice.active&&localAvailable){voice.localOnly=!voice.localOnly;voice.heard=""}
                    }
                    Text(if(localAvailable)"Cihaz içi motor mevcut; Türkçe dil desteği motor yanıtına bağlı." else "Cihaz içi motor mevcut değil. Sistem motoru ağ kullanabilir.",color=homeMuted(theme),fontSize=10.sp,modifier=Modifier.weight(1f))
                }
                Text("Örnek: Canlı TV aç • Radyo aç • HayBook aç${if(owner)" • Ayarlar aç • HayCast aç" else ""}. Tanınmayan ifadeler yalnız arama metni olur.",color=homeMuted(theme),fontSize=10.sp)
                Text("Ek komutlar: Kitaplık aç • Oynatıcı aç • Film aç • Dizi aç. Kumanda ve ayarlar ana kullanıcıyla sınırlı; uygulama kurma/silme, izin verme veya kayıt silme sesle yapılamaz.",color=homeMuted(theme),fontSize=10.sp)
                if(owner){
                    NativeVoiceAliasEditor(context){aliasesRevision++}
                    GlassButton("Sesli notlar",Icons.Rounded.Edit,Modifier.fillMaxWidth()){noteDraft="";showVoiceOptions=false;voice.active=false;voice.heard=""}
                }
                }
            }
            noteDraft?.let{draft->if(owner)NativeVoiceNoteEditor(draft){noteDraft=null}}
            if(owner&&query.isNotBlank())GlassButton("Ayarlar içinde “${query.take(34)}” ara",Icons.Rounded.Search,Modifier.fillMaxWidth().testTag("quick_palette_settings_search")){
                if(QuickPaletteSettingsQuery.post(context,query)){onClose();ui.go("settings")}else message="Ayar aramasına geçilemedi."
            }
            voiceBrowseMode?.takeIf{HayalSections.pageEnabled(context,"haytv")}?.let{mode->
                val modeLabel=when(mode){"live"->"Canlı TV";"movie"->"Filmler";"series"->"Diziler";"radio"->"Radyo";else->"HayPlayer"}
                GlassButton("HayPlayer • $modeLabel aç",Icons.Rounded.PlayArrow,Modifier.fillMaxWidth().testTag("quick_palette_voice_browse")){
                    openBrowse(mode)
                }
            }
            if(message.isNotBlank())Text(message,color=theme.hues.a,fontSize=11.sp)
            Text("${results.size} sonuç • en fazla 100",color=homeMuted(theme),fontSize=10.sp)
            LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(5.dp)){
                items(results,key={it.id}){result->
                    val icon:ImageVector=when(result.kind){
                        QuickPalettePolicy.Kind.APP->Icons.Rounded.Apps
                        QuickPalettePolicy.Kind.BROWSE->Icons.Rounded.PlayArrow
                        QuickPalettePolicy.Kind.PAGE->Icons.Rounded.Settings
                    }
                    FocusBox(Modifier.fillMaxWidth().heightIn(min=48.dp),RoundedCornerShape(12.dp),focusKey="quick_palette_result",contentId=result.id,onClick={open(result)}){focused->
                        Row(Modifier.fillMaxWidth().padding(8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            androidx.compose.material3.Icon(icon,null,tint=if(focused)theme.hues.a else homeMuted(theme),modifier=Modifier.size(23.dp))
                            Column(Modifier.weight(1f)){
                                Text(result.label,color=homeInk(theme),fontWeight=FontWeight.SemiBold,fontSize=13.sp,maxLines=1)
                                Text(result.detail,color=homeMuted(theme),fontSize=10.sp,maxLines=1)
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                GlassButton("Hızlı ayarlara dön",Icons.Rounded.ArrowBack,Modifier.weight(1f),onClick=onBack)
                GlassButton("Kapat",Icons.Rounded.Close,Modifier.weight(1f),onClick=onClose)
            }
        }
    }
}
