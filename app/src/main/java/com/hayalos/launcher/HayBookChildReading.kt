package com.hayalos.launcher

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal object HayBookChildMode {
    data class Config(val enabled:Boolean=false,val maxAge:String="7–9",val minutes:Int=10,val approved:Set<String> = emptySet())
    private fun settings(c:Context)=c.getSharedPreferences("haybook_child_reading",Context.MODE_PRIVATE)
    fun isOwner(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    fun isChild(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.CHILD
    fun read(c:Context):Config{
        val p=settings(c)
        return Config(p.getBoolean("enabled",false),p.getString("max_age","7–9")?.takeIf{it in HayBookChildPolicy.ages}?: "7–9",
            p.getInt("minutes",10).takeIf{it in HayBookChildPolicy.minutes}?:10,
            p.getStringSet("approved",emptySet()).orEmpty().filter{it.matches(Regex("[a-f0-9]{64}"))}.take(100).toSet())
    }
    fun restricted(c:Context)=isChild(c)&&read(c).enabled
    fun story(s:ChildStory)=HayBookChildPolicy.Story(s.id,s.title,s.author,s.age,s.text)
    fun update(c:Context,expected:Config,next:Config):Boolean{
        if(!isOwner(c)||read(c)!=expected||next.maxAge !in HayBookChildPolicy.ages||next.minutes !in HayBookChildPolicy.minutes||next.approved.size>100)return false
        return settings(c).edit().putBoolean("enabled",next.enabled).putString("max_age",next.maxAge)
            .putInt("minutes",next.minutes).putStringSet("approved",next.approved).commit()
    }
    fun prefs(c:Context):SharedPreferences=settings(c)
}

@Composable internal fun HayBookChildSettingsDialog(onDismiss:()->Unit){
    val ctx=LocalContext.current
    val owner=HayBookChildMode.isOwner(ctx)
    var config by remember{mutableStateOf(HayBookChildMode.read(ctx))}
    var rows by remember{mutableStateOf<List<ChildStory>>(emptyList())}
    var preview by remember{mutableStateOf<ChildStory?>(null)}
    var status by remember{mutableStateOf("")}
    var filter by remember{mutableStateOf("Tümü")}
    var clubPlan by remember(owner){mutableStateOf(HayBookFamilyClubStore.read(ctx))}
    var clubNotice by remember(owner){mutableStateOf("")}
    val customScope=rememberCoroutineScope()
    var customRevision by remember{mutableIntStateOf(0)}
    var customText by remember(owner){mutableStateOf<String?>(null)}
    var customTitle by remember(owner){mutableStateOf("Özel hikâye")}
    var customAuthor by remember(owner){mutableStateOf("")}
    var customAge by remember(owner){mutableStateOf("7–9")}
    var customBusy by remember{mutableStateOf(false)}
    var localBooks by remember(owner){mutableStateOf<List<HayBookRecord>>(emptyList())}
    var localPage by remember(owner){mutableIntStateOf(0)}
    var localExpanded by remember(owner){mutableStateOf(false)}
    val customPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null&&HayBookChildMode.isOwner(ctx)&&!customBusy){
            customBusy=true
            customScope.launch{
                try{
                    val text=withContext(Dispatchers.IO){HayBookChildCustomStore.selectedText(ctx,uri)}
                    if(HayBookChildMode.isOwner(ctx)){
                        customText=text;customTitle="Özel hikâye";customAuthor="";customAge="7–9";status=""
                        if(text==null)status="Geçersiz veya büyük UTF-8 metin dosyası."
                    }
                }finally{customBusy=false}
            }
        }
    }
    LaunchedEffect(owner,customRevision){
        if(owner)rows=withContext(Dispatchers.IO){runCatching{storyCatalog(ctx)+HayBookChildCustomStore.read(ctx).orEmpty()}.getOrDefault(emptyList())}
        else{preview=null;onDismiss()}
        if(owner)localBooks=withContext(Dispatchers.IO){HayBookChildCustomStore.localBooks(ctx)}
    }
    fun change(next:HayBookChildMode.Config){
        if(HayBookChildMode.update(ctx,config,next)){config=next;status="Ayar kaydedildi."}
        else{config=HayBookChildMode.read(ctx);status="Profil veya ayar değişti; yeniden seç."}
    }
    if(!owner)return
    HayalDialogFocusGuard("haybook_child_settings")
    AlertDialog(onDismissRequest=onDismiss,title={Text("HayBook • Çocuk okuma alanı")},
        text={Column(Modifier.heightIn(max=475.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
            Text("İsteğe bağlı çocuk alanı, çocuk profili HayBook'u açtığında yalnız burada onayladığın içerikleri gösterir. Diğer cihaz uygulamalarını kilitlemez.",fontSize=12.sp)
            GlassButton(if(config.enabled)"Çocuk alanı etkin"else"Çocuk alanı kapalı",Icons.Rounded.Security,Modifier.fillMaxWidth(),selected=config.enabled){change(config.copy(enabled=!config.enabled))}
            Text("En yüksek önerilen yaş grubu: "+config.maxAge,fontWeight=FontWeight.Bold)
            HayBookChildPolicy.ages.chunked(3).forEach{group->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                group.forEach{age->GlassButton(age,Icons.Rounded.Person,Modifier.weight(1f),selected=age==config.maxAge){change(config.copy(maxAge=age))}}
            }}
            Text("Tek okuma oturumu: ${config.minutes} dakika",fontWeight=FontWeight.Bold)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){HayBookChildPolicy.minutes.forEach{m->GlassButton("$m dk",Icons.Rounded.Timer,Modifier.weight(1f),selected=m==config.minutes){change(config.copy(minutes=m))}}}
            Text("Yaş etiketleri öneridir. Her metni okuyup ayrı onayla; yaş etiketi tek başına izin vermez. Seçili oturum süresi günlük cihaz kilidi değildir.",fontSize=11.sp)
            GlassButton(if(customBusy)"Metin okunuyor…" else "Kendi UTF-8 hikâyeni ekle",Icons.Rounded.FolderOpen,Modifier.fillMaxWidth(),enabled=!customBusy){
                if(HayBookChildMode.isOwner(ctx))customPicker.launch(arrayOf("text/plain","application/octet-stream"))
            }
            Text("Yalnız düz metin, en fazla 100.000 karakter. Kaynak dosya/link paylaşılmaz; yeni hikâye ayrıca onaylanmadıkça çocuk göremez.",fontSize=11.sp)
            GlassButton("Kitaplığımdan yerel kitap seç • "+localBooks.size,Icons.Rounded.LibraryBooks,Modifier.fillMaxWidth(),selected=localExpanded){localExpanded=!localExpanded}
            if(localExpanded){
                Text("Sadece HayBook içindeki kendi UTF-8 TXT dosyaların; değişmez metin kopyası oluşturulur. Orijinal kitap düzenlenmez.",fontSize=11.sp)
                val slice=HayBookBookmarkTimeline.slice(localBooks,localPage)
                slice.items.forEach{book->
                    GlassButton(book.title,Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),enabled=!customBusy){
                        if(HayBookChildMode.isOwner(ctx)&&!customBusy){
                            customBusy=true
                            customScope.launch{
                                try{
                                    val text=withContext(Dispatchers.IO){HayBookChildCustomStore.localText(ctx,book)}
                                    if(HayBookChildMode.isOwner(ctx)){
                                        customText=text;customTitle=book.title.trim().take(100).ifBlank{"Yerel kitap"};customAuthor=book.author.trim().take(100);customAge="7–9"
                                        status=if(text==null)"Kitap okunamadı veya değişti."else""
                                    }
                                }finally{customBusy=false}
                            }
                        }
                    }
                }
                if(slice.items.isEmpty())Text("Uygun yerel TXT kitabı yok.",fontSize=11.sp)
                if(slice.pages>1)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    if(slice.index>0)GlassButton("Önceki",Icons.Rounded.ChevronLeft,Modifier.weight(1f)){localPage=slice.index-1}
                    if(slice.index+1<slice.pages)GlassButton("Sonraki",Icons.Rounded.ChevronRight,Modifier.weight(1f)){localPage=slice.index+1}
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                GlassButton("Tüm uygun",Icons.Rounded.MenuBook,Modifier.weight(1f),selected=filter=="Tümü"){filter="Tümü"}
                GlassButton("Onaylı",Icons.Rounded.CheckCircle,Modifier.weight(1f),selected=filter=="Onaylı"){filter="Onaylı"}
            }
            val allowed=rows.filter{HayBookChildPolicy.eligible(HayBookChildMode.story(it),config.maxAge)}
            val visible=allowed.filter{filter=="Tümü"||HayBookChildPolicy.approved(HayBookChildMode.story(it),config.maxAge,config.approved)}
            Text("${allowed.count{HayBookChildPolicy.approved(HayBookChildMode.story(it),config.maxAge,config.approved)}} onaylı yerel metin • ${allowed.size} yaş aralığına uygun",fontSize=12.sp)
            Text("Aile kitap kulübü",fontWeight=FontWeight.Bold)
            Text("Bu cihazda yalnız ayrı onay verdiğin hikâyeler planlanabilir. Çocuk son sayfada bitirdiğini işaretler; okuduğu otomatik varsayılmaz.",fontSize=11.sp)
            val approvedStories=allowed.filter{HayBookChildPolicy.approved(HayBookChildMode.story(it),config.maxAge,config.approved)}
            val approvedKeys=approvedStories.map{HayBookChildPolicy.fingerprint(HayBookChildMode.story(it))}.toSet()
            clubPlan?.let{plan->
                Text("${HayBookFamilyClubPolicy.progress(plan,approvedKeys)}/${plan.goal} hedef • ${plan.stories.size}/${HayBookFamilyClubPolicy.MAX_STORIES} plan",fontSize=12.sp)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    HayBookFamilyClubPolicy.goals.sorted().forEach{goal->
                        GlassButton("$goal",Icons.Rounded.MenuBook,Modifier.weight(1f),selected=goal==plan.goal){
                            clubNotice=if(HayBookFamilyClubStore.goal(ctx,plan,goal))"Hedef güncellendi."else"Plan değişti."
                            clubPlan=HayBookFamilyClubStore.read(ctx)
                        }
                    }
                }
                approvedStories.forEach{story->
                    val key=HayBookChildPolicy.fingerprint(HayBookChildMode.story(story))
                    GlassButton(story.title+if(key in plan.stories)" • Planda"else" • Ekle",Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),selected=key in plan.stories){
                        clubNotice=if(HayBookFamilyClubStore.toggle(ctx,plan,story))"Plan güncellendi."else"Plan veya onay değişti."
                        clubPlan=HayBookFamilyClubStore.read(ctx)
                    }
                }
                (plan.stories-approvedKeys).sorted().forEachIndexed{index,key->
                    GlassButton("Artık onaylı olmayan plan kaydını kaldır ${index+1}",Icons.Rounded.Delete,Modifier.fillMaxWidth()){
                        clubNotice=if(HayBookFamilyClubStore.remove(ctx,plan,key))"Plan kaydı kaldırıldı; kitap ve onay değişmedi."else"Plan değişti."
                        clubPlan=HayBookFamilyClubStore.read(ctx)
                    }
                }
            }?:Text("Plan okunamadı; mevcut kayıt değiştirilmez.",fontSize=11.sp)
            if(clubNotice.isNotBlank())Text(clubNotice,fontSize=11.sp)
            visible.forEach{s->
                val approved=HayBookChildPolicy.approved(HayBookChildMode.story(s),config.maxAge,config.approved)
                GlassButton(s.title+" • "+s.age+if(approved)" • Onaylı"else" • Önizle",Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),selected=approved){preview=s}
            }
            if(visible.isEmpty())Text("Bu filtrede okunabilir metin yok.",fontSize=12.sp)
            if(status.isNotBlank())Text(status,fontSize=12.sp)
        }},confirmButton={TextButton(onClick=onDismiss){Text("Kapat")}})
    customText?.let{text->
        AlertDialog(onDismissRequest={customText=null},title={Text("Yerel hikâyeyi incele")},
            text={Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
                HayalGatedTextField(customTitle,{customTitle=it.take(100)},singleLine=true,label={Text("Başlık")},modifier=Modifier.fillMaxWidth())
                HayalGatedTextField(customAuthor,{customAuthor=it.take(100)},singleLine=true,label={Text("Yazar (isteğe bağlı)")},modifier=Modifier.fillMaxWidth())
                HayBookChildPolicy.ages.chunked(3).forEach{group->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    group.forEach{age->GlassButton(age,Icons.Rounded.Person,Modifier.weight(1f),selected=age==customAge){customAge=age}}
                }}
                Text(text,fontSize=14.sp)
                Text("Kaydetmek çocuk onayı değildir. Yaşa uygunluğu değerlendirip sonraki listeden ayrı onayla.",fontSize=11.sp)
                if(status.isNotBlank())Text(status,fontSize=11.sp)
            }},confirmButton={TextButton(onClick={
                if(HayBookChildCustomStore.save(ctx,customTitle.trim(),customAuthor.trim(),customAge,text)){
                    customRevision++;customText=null;status="Hikâye eklendi. Çocuğa açmak için ayrı onay ver."
                }else status="Hikâye kaydedilemedi: ad, sınır veya erişimi kontrol et."
            }){Text("Yerel hikâyeyi kaydet")}},dismissButton={TextButton(onClick={customText=null}){Text("Vazgeç")}})
    }
    preview?.let{s->
        val key=HayBookChildPolicy.fingerprint(HayBookChildMode.story(s))
        val approved=key in config.approved
        AlertDialog(onDismissRequest={preview=null},title={Text(s.title)},
            text={Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
                Text(s.author+" • "+s.age+" yaş önerisi",fontSize=12.sp)
                Text(s.text,fontSize=15.sp)
                Text("Bu metnin tam içeriğini inceleyip çocuğun için uygun olduğuna karar ver.",fontSize=12.sp)
                if(s.id.startsWith("local-child-")&&!approved)TextButton(onClick={
                    if(HayBookChildCustomStore.remove(ctx,s)){customRevision++;preview=null;status="Onaysız yerel hikâye kaldırıldı."}else status="Kaldırılamadı."
                }){Text("Onaysız yerel hikâyeyi kaldır")}
            }},confirmButton={TextButton(onClick={
                if(HayBookChildMode.isOwner(ctx)&&HayBookChildPolicy.eligible(HayBookChildMode.story(s),config.maxAge)){
                    change(config.copy(approved=if(approved)config.approved-key else config.approved+key))
                }
                preview=null
            }){Text(if(approved)"Onayı kaldır"else"Bu metni onayla")}},dismissButton={TextButton(onClick={preview=null}){Text("Vazgeç")}})
    }
}

@Composable internal fun HayBookChildReadingPage(onBack:()->Unit){
    val ctx=LocalContext.current
    var config by remember{mutableStateOf(HayBookChildMode.read(ctx))}
    var source by remember{mutableStateOf<List<ChildStory>>(emptyList())}
    var chosen by remember{mutableStateOf<String?>(null)}
    var storyPage by remember{mutableIntStateOf(0)}
    var clubPlan by remember{mutableStateOf(HayBookFamilyClubStore.read(ctx))}
    var clubStatus by remember{mutableStateOf("")}
    var left by remember{mutableLongStateOf(config.minutes*60L)}
    val deadline=remember{HayBookChildPolicy.deadline(config.minutes,SystemClock.elapsedRealtime())?:SystemClock.elapsedRealtime()}
    val p=remember{HayBookChildMode.prefs(ctx)}
    DisposableEffect(p){
        val listener=SharedPreferences.OnSharedPreferenceChangeListener{_,_->config=HayBookChildMode.read(ctx)}
        p.registerOnSharedPreferenceChangeListener(listener)
        onDispose{p.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    val clubPrefs=remember{HayBookFamilyClubStore.prefs(ctx)}
    DisposableEffect(clubPrefs){
        val listener=SharedPreferences.OnSharedPreferenceChangeListener{_,_->clubPlan=HayBookFamilyClubStore.read(ctx)}
        clubPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose{clubPrefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    val customPrefs=remember{HayBookChildCustomStore.prefs(ctx)}
    var childCustomRevision by remember{mutableIntStateOf(0)}
    DisposableEffect(customPrefs){
        val listener=SharedPreferences.OnSharedPreferenceChangeListener{_,_->childCustomRevision++}
        customPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose{customPrefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    LaunchedEffect(config,childCustomRevision){
        source=withContext(Dispatchers.IO){runCatching{storyCatalog(ctx)+HayBookChildCustomStore.read(ctx).orEmpty()}.getOrDefault(emptyList())}
    }
    LaunchedEffect(deadline){
        while(true){
            left=HayBookChildPolicy.secondsLeft(deadline,SystemClock.elapsedRealtime())
            if(left<=0){chosen=null;break}
            delay(1000)
        }
    }
    val allowed=HayBookChildMode.restricted(ctx)&&config.enabled&&left>0
    val books=if(allowed)source.filter{HayBookChildPolicy.approved(HayBookChildMode.story(it),config.maxAge,config.approved)}else emptyList()
    val selected=books.firstOrNull{it.id==chosen}
    BackHandler{if(selected!=null){chosen=null;storyPage=0}else onBack()}
    fun open(s:ChildStory){
        val fresh=HayBookChildMode.read(ctx)
        if(HayBookChildMode.restricted(ctx)&&HayBookChildPolicy.secondsLeft(deadline,SystemClock.elapsedRealtime())>0&&HayBookChildPolicy.approved(HayBookChildMode.story(s),fresh.maxAge,fresh.approved)){
            chosen=s.id;storyPage=0;clubStatus=""
        }
    }
    Column(Modifier.fillMaxSize().padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
        PageHeader("HayBook • Çocuk kitaplığı","Ebeveyn onaylı yerel okuma",onBack)
        Text("Kalan süre • %02d:%02d".format(left/60,left%60),fontSize=20.sp,fontWeight=FontWeight.Bold,color=homeInk(LocalTheme.current))
        if(!allowed)Text("Okuma süresi doldu veya çocuk alanı kapalı. Ana ekrana dönebilirsin.",color=homeMuted(LocalTheme.current),fontSize=16.sp)
        else if(selected==null){
            Text("Bir hikâye seç",color=homeInk(LocalTheme.current),fontSize=18.sp,fontWeight=FontWeight.Bold)
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                val eligibleKeys=books.map{HayBookChildPolicy.fingerprint(HayBookChildMode.story(it))}.toSet()
                val plan=clubPlan
                val clubBooks=if(plan!=null)books.filter{HayBookChildPolicy.fingerprint(HayBookChildMode.story(it)) in plan.stories}else emptyList()
                if(plan!=null&&clubBooks.isNotEmpty()){
                    Text("Aile kitap kulübü • ${HayBookFamilyClubPolicy.progress(plan,eligibleKeys)}/${plan.goal} hedef",color=homeInk(LocalTheme.current),fontSize=17.sp,fontWeight=FontWeight.Bold)
                    clubBooks.forEach{s->
                        val key=HayBookChildPolicy.fingerprint(HayBookChildMode.story(s))
                        GlassButton(s.title+if(key in plan.marked)" • Okudum işaretli"else" • Kulüp",Icons.Rounded.MenuBook,Modifier.fillMaxWidth().heightIn(min=58.dp)){open(s)}
                    }
                    if(books.size>clubBooks.size)Text("Diğer onaylı hikâyeler",color=homeMuted(LocalTheme.current),fontSize=14.sp)
                }
                books.filterNot{it in clubBooks}.forEach{s->GlassButton(s.title+" • "+s.age,Icons.Rounded.MenuBook,Modifier.fillMaxWidth().heightIn(min=58.dp)){open(s)}}
                if(books.isEmpty())Text("Henüz ebeveynin bu yaş grubu için bir metin onaylamadı.",color=homeMuted(LocalTheme.current),fontSize=16.sp)
            }
        }else{
            val paragraphs=remember(selected.id,selected.text){selected.text.split(Regex("\\s*\\n+\\s*")).filter{it.isNotBlank()}.flatMap{it.chunked(600)}.ifEmpty{listOf(selected.text)}}
            val index=storyPage.coerceIn(0,paragraphs.lastIndex)
            Text(selected.title,color=homeInk(LocalTheme.current),fontSize=20.sp,fontWeight=FontWeight.Bold)
            Text(selected.author+" • "+(index+1)+"/"+paragraphs.size,color=homeMuted(LocalTheme.current),fontSize=13.sp)
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(paragraphs[index],color=homeInk(LocalTheme.current),fontSize=23.sp,lineHeight=32.sp)
            }
            val plan=clubPlan
            val storyKey=HayBookChildPolicy.fingerprint(HayBookChildMode.story(selected))
            if(plan!=null&&storyKey in plan.stories&&index==paragraphs.lastIndex){
                GlassButton(if(storyKey in plan.marked)"Okudum işaretli" else "Hikâyeyi bitirdiğimi işaretle",Icons.Rounded.CheckCircle,Modifier.fillMaxWidth(),enabled=storyKey !in plan.marked){
                    if(HayBookFamilyClubStore.mark(ctx,plan,selected,deadline,index==paragraphs.lastIndex))clubStatus="Okudum işareti eklendi."else clubStatus="Plan veya izin değişti."
                    clubPlan=HayBookFamilyClubStore.read(ctx)
                }
                if(clubStatus.isNotBlank())Text(clubStatus,color=homeMuted(LocalTheme.current),fontSize=12.sp)
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)){
                GlassButton("Önceki",Icons.Rounded.KeyboardArrowLeft,Modifier.weight(1f),enabled=index>0){if(index>0)storyPage=index-1}
                GlassButton("Kitaplık",Icons.Rounded.MenuBook,Modifier.weight(1f)){chosen=null;storyPage=0}
                GlassButton("Sonraki",Icons.Rounded.KeyboardArrowRight,Modifier.weight(1f),enabled=index<paragraphs.lastIndex){if(index<paragraphs.lastIndex)storyPage=index+1}
            }
        }
    }
}
