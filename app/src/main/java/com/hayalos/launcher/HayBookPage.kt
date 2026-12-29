package com.hayalos.launcher

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.KeyEvent as NativeKey
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.*
import java.io.File
import java.util.Locale

private class BookPaperSound {
    private var track:android.media.AudioTrack?=null
    fun play(){
        close()
        runCatching{
            val rate=22050;val count=rate*280/1000
            val random=kotlin.random.Random.Default
            var low=0f
            val pcm=ShortArray(count){i->
                val t=i.toFloat()/count
                val noise=random.nextFloat()*2f-1f
                low=.78f*low+.22f*noise
                val envelope=kotlin.math.sin((t*Math.PI).toFloat())*(.75f+.25f*kotlin.math.sin(t*41f))
                ((noise-low)*envelope*3800f).toInt().toShort()
            }
            val player=android.media.AudioTrack.Builder().setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).setAudioFormat(android.media.AudioFormat.Builder().setSampleRate(rate).setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT).setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO).build()).setBufferSizeInBytes(pcm.size*2).setTransferMode(android.media.AudioTrack.MODE_STATIC).build()
            track=player;player.write(pcm,0,pcm.size);player.play()
        }.onFailure{close()}
    }
    fun close(){track?.let{runCatching{it.release()}};track=null}
}

@Composable private fun BookShelfHeader(title:String,count:Int){
    Row(Modifier.fillMaxWidth().padding(top=12.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically){
        Text(title,color=BookGold,fontFamily=FontFamily.Serif,fontWeight=FontWeight.Bold,fontSize=19.sp,modifier=Modifier.weight(1f))
        if(count>0)Text(count.toString()+" eser",color=BookMuted,fontSize=10.sp)
    }
}
@Composable private fun BookShelfRow(rowKey: String = "default", section:String="", content:@Composable RowScope.()->Unit){
    val layout=LocalHayBookLayout.current
    val palette=LocalHayBookPalette.current
    val style=LocalHayBookShelfStyle.current
    val defaultWood=layout==HayBookLayout.LEGACY||layout==HayBookLayout.NOVA
    val geometry=LocalHayBookShelfLayoutPrefs.current.effective(section)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp)).background(if(style==HayBookShelfStyle.THEME)Brush.verticalGradient(if(defaultWood)listOf(Color(0xFF151111),Color(0xFF38271C),Color(0xFF1B120E)) else listOf(palette.panel,palette.surface)) else style.surface(palette))){
        CompositionLocalProvider(LocalHayBookShelfLayoutPrefs provides geometry){
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberHayalScrollState("haybook_row_$rowKey")).focusGroup().padding(horizontal=12.dp,vertical=9.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.Bottom,content=content)
        }
        Box(Modifier.fillMaxWidth().height(if(style==HayBookShelfStyle.THEME){if(defaultWood)9.dp else 3.dp}else style.edgeDp.dp).background(if(style==HayBookShelfStyle.THEME)Brush.verticalGradient(if(defaultWood)listOf(Color(0xFFC09058),Color(0xFF80512D),Color(0xFF2F1A10)) else listOf(palette.edge,palette.surface)) else style.ledge(palette)))
    }
}
@Composable private fun BookShelfTile(title:String,author:String,cover:Any?,label:String,wide:Boolean,selected:Boolean=false,contentId:String=title,modifier:Modifier=Modifier,onClick:()->Unit){
    val style=LocalHayBookShelfStyle.current
    val material=HayBookShelfMaterialPolicy.material(style,false)
    val shape=if(style==HayBookShelfStyle.THEME)premiumControlShape(LocalTheme.current,5.dp)else RoundedCornerShape(material.corner.dp)
    val palette=LocalHayBookPalette.current
    val modern=LocalHayBookLayout.current!=HayBookLayout.LEGACY
    val geometry=LocalHayBookShelfLayoutPrefs.current
    FocusBox(modifier.width((if(wide)125.dp else 105.dp)*geometry.widthFactor()).height((if(wide)200.dp else 179.dp)*geometry.heightFactor()),shape,selected=selected,bareSurface=true,focusKey="book",contentId=contentId,scaleOnFocus=!geometry.flatBooks&&LocalDecorativeMotionEnabled.current&&(style==HayBookShelfStyle.THEME||material.depth),onClick=onClick){focused->
        Column(Modifier.fillMaxSize().clip(shape).background(if(style!=HayBookShelfStyle.THEME)style.surface(palette)else if(modern)Brush.verticalGradient(listOf(if(focused)lerp(palette.panel,palette.accent,.12f) else palette.panel,palette.surface)) else hayalSurfaceBrush(LocalTheme.current,focused||selected)).border(if(focused)2.dp else if(selected||material.border)1.dp else 0.dp,if(modern)(if(focused||selected)palette.accent else palette.edge) else if(focused)homeFocus(LocalTheme.current) else if(selected)BookGold else Color(0xFF59402B),shape).padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally){
            Box(Modifier.weight(1f).fillMaxWidth()){
                BookCover(HayBookRecord("preview",title,author,"txt",""),Modifier.fillMaxSize())
                if(cover!=null)AsyncImage(cover,title,Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)),contentScale=ContentScale.Fit)
                if(style==HayBookShelfStyle.WOOD&&!geometry.flatBooks)Box(Modifier.fillMaxHeight().width(6.dp).background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha=.45f),Color.Transparent))))
                if(material.reflection)Box(Modifier.fillMaxWidth().height(10.dp).background(Brush.verticalGradient(listOf(Color.White.copy(alpha=.20f),Color.Transparent))))
            }
            Text(title,color=BookInk,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(label,color=BookGold,fontSize=9.sp,maxLines=1)
        }
    }
}

private fun bookAxisDirection(x:Float,y:Float):Int? {
    val ax=kotlin.math.abs(x);val ay=kotlin.math.abs(y)
    if(maxOf(ax,ay)<.55f)return null
    return if(ax>ay)if(x>0)NativeKey.KEYCODE_DPAD_RIGHT else NativeKey.KEYCODE_DPAD_LEFT
    else if(y>0)NativeKey.KEYCODE_DPAD_DOWN else NativeKey.KEYCODE_DPAD_UP
}

private data class BookNarration(val label:String,val rate:Float,val tone:Float,val sample:String)
private val bookNarrations=listOf(
    BookNarration("Doğal roman",1f,1f,"Sabah güneşi pencereden içeri süzüldü. Yeni bir gün başlıyordu."),
    BookNarration("Çocuk masalı",.88f,1.12f,"Bir varmış, bir yokmuş. Küçük tavşan ormanda yeni bir arkadaş arıyormuş!"),
    BookNarration("Uyku masalı",.74f,.92f,"Ay ışığı usulca parladı. Minik kuş gözlerini kapatıp tatlı bir uykuya daldı."),
    BookNarration("Macera",1.04f,1.04f,"Haydi, acele et! Gizli kapının ardında bizi ne bekliyor?"),
    BookNarration("Fantastik",.88f,.94f,"Sislerin arasından büyülü bir ışık yükseldi."),
    BookNarration("Romantik",.87f,1.02f,"Yıllar sonra karşılaştıklarında bir gülümseme her şeyi anlattı."),
    BookNarration("Gizem ve korku",.83f,.83f,"Koridorda bir ses duyuldu. Kimse orada olmamalıydı."),
    BookNarration("Tarih ve belgesel",.94f,.92f,"Bu dönemde şehirlerin gelişiminde ticaretin önemli bir rolü vardı."),
    BookNarration("Eğitim ve sınav",.86f,1f,"Soruyu dikkatle okuyalım. Her seçeneği ayrı ayrı değerlendirelim."),
    BookNarration("Şiir",.8f,1f,"Bir yaprak düşer sessizce, rüzgâr söyler eski bir şarkıyı."),
    BookNarration("Mizah",1.03f,1.1f,"Kedi aynadaki kendisini görünce şaşkınlıkla geri sıçradı!"),
    BookNarration("Özel ayarlar",1f,1f,"HayBook seslendirme denemesi.")
)
private fun automaticBookNarration(hint:String):Int {
    val h=hint.lowercase(Locale("tr","TR"))
    return when {
        listOf("uyku","ninni").any{it in h}->2
        listOf("çocuk","masal","okul öncesi").any{it in h}->1
        listOf("ehliyet","sınav","eğitim","ders","bilim").any{it in h}->8
        listOf("şiir","poetry").any{it in h}->9
        listOf("tarih","belgesel","biyografi").any{it in h}->7
        listOf("korku","gerilim","polisiye","gizem").any{it in h}->6
        listOf("romantik","aşk").any{it in h}->5
        listOf("fantastik","fantasy").any{it in h}->4
        listOf("macera","aksiyon").any{it in h}->3
        listOf("mizah","komedi").any{it in h}->10
        else->0
    }
}
private fun narrationSegmentEnd(text:String,start:Int,expressive:Boolean):Int {
    val limit=(start+minOf(2800,TextToSpeech.getMaxSpeechInputLength())).coerceAtMost(text.length)
    if(start>=limit)return limit
    if(expressive){
        val sentence=(start until limit).firstOrNull{i->text[i] in ".!?\n" && (i+1==text.length||text[i+1].isWhitespace())}
        if(sentence!=null)return sentence+1
    }
    if(limit==text.length)return limit
    val gap=text.lastIndexOf(' ',limit-1)
    return if(gap>start)gap+1 else limit
}

private val BookGold:Color
    @Composable get()=LocalHayBookPalette.current.accent
private val BookInk:Color
    @Composable get()=LocalHayBookPalette.current.ink
private val BookMuted:Color
    @Composable get()=LocalHayBookPalette.current.muted
private val BookShape=RoundedCornerShape(11.dp)
private val bookTabs=listOf("Kütüphanem","Okumaya Devam Et","Sesli Kitaplar","Keşfet","Favoriler","İndirilenler","Sınav Merkezi","Çocuk Kitaplığı","Kitap Mağazaları","Şiir ve Şairler","Yazar Stüdyosu","Dinî ve Antik Eserler")
private val bookIcons=listOf(Icons.Rounded.MenuBook,Icons.Rounded.PlayCircle,Icons.Rounded.Headphones,Icons.Rounded.Explore,Icons.Rounded.FavoriteBorder,Icons.Rounded.Download,Icons.Rounded.Quiz,Icons.Rounded.AutoStories,Icons.Rounded.Store,Icons.Rounded.EditNote,Icons.Rounded.Edit,Icons.Rounded.AccountBalance)

@Composable internal fun BookPanel(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){
    val theme=LocalTheme.current
    val palette=LocalHayBookPalette.current
    val panelBrush=if(LocalHayBookLayout.current==HayBookLayout.LEGACY)Brush.verticalGradient(listOf(lerp(Color(0xFF17191D),theme.panelFill,.55f),lerp(Color(0xFF0C1119),theme.panelFill,.35f))) else Brush.verticalGradient(listOf(palette.panel,palette.surface))
    Column(modifier.clip(BookShape).background(panelBrush).border(1.dp,if(LocalHayBookLayout.current==HayBookLayout.LEGACY)homeFocus(theme).copy(alpha=.38f) else palette.edge,BookShape)
        .then(modulePanelLayer(ModuleLayerPolicy.Scope.BOOK_PANEL,palette.accent,BookShape)).padding(7.dp),verticalArrangement=Arrangement.spacedBy(5.dp),content=content)
}
@Composable internal fun BookKey(label:String,icon:ImageVector,modifier:Modifier=Modifier,selected:Boolean=false,contentId:String=label.ifBlank{icon.name},action:()->Unit){
    val theme=LocalTheme.current
    val shape = premiumControlShape(theme,8.dp)
    val palette=LocalHayBookPalette.current
    val modern=LocalHayBookLayout.current!=HayBookLayout.LEGACY
    FocusBox(modifier.minimumInteractiveComponentSize().heightIn(min=36.dp),shape,bareSurface=true,showFocusBorder=false,focusKey="book_key",contentId=contentId,onClick=action){focused->
        Row(Modifier.fillMaxWidth().clip(shape).background(if(modern) Brush.verticalGradient(listOf(if(focused||selected)lerp(palette.panel,palette.accent,.16f) else palette.panel,palette.surface)) else hayalSurfaceBrush(theme,focused||selected))
            .border(if(focused)2.dp else 1.dp,if(modern) (if(focused||selected)palette.accent else palette.edge) else if(focused)homeFocus(theme) else if(selected)homeFocus(theme).copy(alpha=.6f) else hayalOutline(theme),shape).then(modulePanelLayer(ModuleLayerPolicy.Scope.BOOK_CONTROL,palette.accent,shape,focused))
            .padding(horizontal=6.dp,vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(5.dp,Alignment.CenterHorizontally),verticalAlignment=Alignment.CenterVertically){
            Icon(icon,null,tint=if(modern)palette.accent else homeFocus(theme),modifier=Modifier.size(17.dp));if(label.isNotBlank())Text(label,color=if(modern)palette.ink else homeInk(theme),fontSize=12.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
    }
}
private data class ReaderAction(val label:String,val icon:ImageVector,val selected:Boolean=false,val id:String=label,val focus:FocusRequester?=null,val run:()->Unit)
@Composable private fun ReaderActionGroup(title:String,actions:List<ReaderAction>,maxColumns:Int=5){
    Text(title,color=BookGold,fontSize=12.sp,fontWeight=FontWeight.Bold)
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val count=(maxWidth.value/108f).toInt().coerceIn(1,maxColumns)
        Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
            actions.chunked(count).forEach{row->
                Row(Modifier.fillMaxWidth().focusGroup(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    row.forEach{item->
                        BookKey(item.label,item.icon,Modifier.weight(1f).then(if(item.focus!=null)Modifier.focusRequester(item.focus)else Modifier),
                            item.selected,contentId=item.id,action=item.run)
                    }
                    repeat(count-row.size){Spacer(Modifier.weight(1f))}
                }
            }
        }
    }
}
@Composable internal fun BookCover(book:HayBookRecord,modifier:Modifier=Modifier){
    val palette=listOf(Color(0xFF5B3023),Color(0xFF183E57),Color(0xFF554027),Color(0xFF4D2835),Color(0xFF23473D))
    val tint=palette[Math.floorMod(book.title.hashCode(),palette.size)]
    Box(modifier.shadow(5.dp,RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp)).background(Brush.linearGradient(listOf(tint,Color(0xFF1B1715),tint))).border(1.dp,Color(0xFFE9C17B).copy(.55f),RoundedCornerShape(4.dp))){
        if(book.cover.isNotBlank())AsyncImage(File(book.cover),book.title,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        else {
            Canvas(Modifier.fillMaxSize()){val x=size.width*.09f;drawLine(Color(0xFFE9C17B).copy(.6f),Offset(x,0f),Offset(x,size.height),2f);drawRect(Color(0xFFE9C17B).copy(.45f),Offset(x+3f,5f),Size((size.width-x-8f).coerceAtLeast(1f),(size.height-10f).coerceAtLeast(1f)),style=Stroke(1f));drawCircle(Color(0xFFE9C17B).copy(.13f),size.minDimension*.28f,Offset(size.width*.60f,size.height*.68f))}
            Column(Modifier.fillMaxSize().padding(start=10.dp,end=5.dp,top=9.dp,bottom=6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.SpaceBetween){
                Text(book.title,color=Color(0xFFFFE8B9),fontFamily=FontFamily.Serif,fontWeight=FontWeight.Bold,fontSize=13.sp,textAlign=TextAlign.Center,maxLines=5,overflow=TextOverflow.Ellipsis)
                Icon(Icons.Rounded.AutoStories,null,tint=Color(0xFFE9C17B).copy(.7f),modifier=Modifier.size(25.dp))
                Text(book.author.ifBlank{book.format.uppercase()},color=Color(0xFFF5E6D0),fontSize=8.sp,textAlign=TextAlign.Center,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
        }
    }
}
internal class BookSpeech(private val ctx:Context,enginePackage:String,private val event:(Int,Int,Boolean,String)->Unit){
    var ready by mutableStateOf(false);private set
    var status by mutableStateOf("Ses motoru hazırlanıyor");private set
    private val handler=android.os.Handler(android.os.Looper.getMainLooper())
    private var generation=0
    private var closed=false
    private var base=0
    private var engine:TextToSpeech?=null
    init{
        engine=TextToSpeech(ctx.applicationContext,{result->handler.post{
            if(!closed){ready=result==TextToSpeech.SUCCESS;status=if(ready)"Sesli okuma hazır" else "Android ses motoru kullanılamıyor"}
        }},enginePackage.ifBlank{null})
        engine?.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
            override fun onStart(id:String?){}
            override fun onDone(id:String?){handler.post{if(!closed&&id==generation.toString()){HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.HAYBOOK_TTS);event(0,0,true,"")}}}
            override fun onError(id:String?){handler.post{if(!closed&&id==generation.toString()){HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.HAYBOOK_TTS);event(0,0,false,"Sesli okuma başarısız")}}}
            override fun onRangeStart(id:String?,start:Int,end:Int,frame:Int){handler.post{if(!closed&&id==generation.toString())event(base+start,base+end,false,"")}}
        })
    }
    fun speak(text:String,start:Int,speed:Float,language:String,voice:String,pitch:Float=1f,allowNetwork:Boolean=false,endExclusive:Int=text.length):Boolean{
        val t=engine?:return false
        if(!ready)return false
        val available=t.setLanguage(Locale.forLanguageTag(language))
        if(available==TextToSpeech.LANG_MISSING_DATA||available==TextToSpeech.LANG_NOT_SUPPORTED){status="Bu dil için Android ses verisi gerekli";return false}
        val candidates=t.voices.orEmpty().filter{it.locale.language==Locale.forLanguageTag(language).language&&(allowNetwork||!it.isNetworkConnectionRequired)&&"notInstalled" !in it.features.orEmpty()}
        val picked=candidates.firstOrNull{it.name==voice}?:candidates.maxWithOrNull(compareBy<android.speech.tts.Voice>{it.quality}.thenBy{if(it.isNetworkConnectionRequired)0 else 1})
        if(picked!=null)t.voice=picked
        if(!allowNetwork&&t.voice?.isNetworkConnectionRequired==true){status="Çevrimdışı ses bulunamadı; bir ses paketi yükle veya çevrimiçi seslere izin ver.";return false}
        t.setPitch(pitch.coerceIn(.65f,1.4f));t.setSpeechRate(speed);base=start.coerceIn(0,text.length);if(base==text.length)return false
        generation++
        val end=endExclusive.coerceIn(base,text.length)
        if(end<=base)return false
        val focusGranted=HayalAudioFocusCoordinator.request(
            context = ctx,
            owner = HayalAudioFocusCoordinator.Owner.HAYBOOK_TTS,
            transient = false,
            onPause = { handler.post { stop() } }
        )
        if(!focusGranted){status="Ses odağı alınamadı; diğer ses kaynağını durdurup tekrar dene.";return false}
        val result=t.speak(text.substring(base,end),TextToSpeech.QUEUE_FLUSH,null,generation.toString())==TextToSpeech.SUCCESS
        if(!result){HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.HAYBOOK_TTS);status="Seslendirme başlatılamadı"}
        return result
    }
    fun voices(language:String,allowNetwork:Boolean):List<android.speech.tts.Voice> = engine?.voices.orEmpty().filter{it.locale.language==Locale.forLanguageTag(language).language&&(allowNetwork||!it.isNetworkConnectionRequired)&&"notInstalled" !in it.features.orEmpty()}.sortedWith(compareByDescending<android.speech.tts.Voice>{it.quality}.thenBy{it.name})
    fun engines():List<TextToSpeech.EngineInfo> = engine?.engines.orEmpty().sortedBy{it.label}
    fun stop(){generation++;HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.HAYBOOK_TTS);engine?.stop()}
    fun close(){closed=true;stop();engine?.shutdown();engine=null}
}
@Composable
internal fun HayBookPage(initialUri:String="",onBack:()->Unit){
    val ctx=LocalContext.current
    val cfg=androidx.compose.ui.platform.LocalConfiguration.current
    val landscape=cfg.screenWidthDp>=cfg.screenHeightDp
    val bookThemeId=LocalTheme.current.id
    val bookLayout=HayBookLayout.forTheme(bookThemeId)
    val prefs=remember{ctx.getSharedPreferences("haybook_appearance",Context.MODE_PRIVATE)}
    val scope=rememberCoroutineScope()
    var books by remember{mutableStateOf<List<HayBookRecord>>(emptyList())}
    var chosen by rememberSaveable{mutableStateOf("")}
    LaunchedEffect(chosen) { if (chosen.isNotBlank()) HayalFocusHub.rememberItem("haybook", chosen) }
    var loaded by remember{mutableStateOf<HayBookContent?>(null)}
    var loadedId by remember{mutableStateOf("")}
    var searchFocus by remember(chosen){mutableStateOf<HayBookSearchHit?>(null)}
    var error by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var tab by rememberSaveable{mutableIntStateOf(0)}
    var examOpen by rememberSaveable{mutableStateOf(false)}
    var query by rememberSaveable{mutableStateOf("")}
    var ageFilter by rememberSaveable{mutableStateOf("Tümü")}
    var languageFilter by rememberSaveable{mutableStateOf("Tümü")}
    var genreFilter by rememberSaveable{mutableStateOf("Tümü")}
    var libraryCatalogPage by rememberSaveable(query,genreFilter,languageFilter,ageFilter){mutableIntStateOf(0)}
    var tagRefresh by remember{mutableIntStateOf(0)}
    var favorites by remember{mutableStateOf(HayBookLibrary.favorites(ctx))}
    var page by rememberSaveable{mutableIntStateOf(0)}
    var offset by rememberSaveable{mutableIntStateOf(0)}
    var audioMs by rememberSaveable{mutableLongStateOf(0)}
    var audioSeek by remember{mutableLongStateOf(-1)}
    var audioToggle by remember{mutableIntStateOf(0)}
    var audioPauseEpoch by remember{mutableIntStateOf(0)}
    var sleepTimer by remember{mutableStateOf<HayBookSleepTimerPolicy.Timer?>(null)}
    var sleepSeconds by remember{mutableLongStateOf(0)}
    var sleepMessage by remember{mutableStateOf("")}
    val studyProfile=AdvancedPrefs.get(ctx).profile
    var shelfStyle by remember(studyProfile,bookThemeId){mutableStateOf(HayBookShelfStyleStore.read(ctx,bookThemeId))}
    var shelfLayoutPrefs by remember(studyProfile,bookThemeId){mutableStateOf(HayBookShelfLayoutPrefsStore.read(ctx,bookThemeId))}
    val studyToken=remember(studyProfile){Any()}
    var progressWritingId by remember{mutableStateOf<String?>(null)}
    var study by remember(studyProfile){mutableStateOf<HayBookStudyPolicy.Session?>(null)}
    var studySeconds by remember(studyProfile){mutableLongStateOf(0)}
    var studyFocus by remember(studyProfile){mutableIntStateOf(25)}
    var studyBreak by remember(studyProfile){mutableIntStateOf(5)}
    var studyQuiet by remember(studyProfile){mutableStateOf(false)}
    DisposableEffect(studyToken){onDispose{HayBookStudyQuiet.clear(studyToken)}}

    var marks by remember{mutableStateOf<List<HayBookPosition>>(emptyList())}
    var notes by remember{mutableStateOf<List<HayBookNote>>(emptyList())}
    var dialog by rememberSaveable{mutableStateOf("")}
    var bookInfoId by rememberSaveable{mutableStateOf("")}
    var coverTarget by remember{mutableStateOf<HayBookRecord?>(null)}
    var coverSource by remember{mutableStateOf<android.graphics.Bitmap?>(null)}
    var coverStyle by remember{mutableStateOf(HayBookCoverStyle())}
    var coverEpoch by remember{mutableIntStateOf(0)}
    var coverPickTicket by remember{mutableStateOf<Pair<String,Int>?>(null)}
    var coverStatus by remember{mutableStateOf("")}
    val coverAllowed=HayBookCustomCover.allowed(ctx)
    LaunchedEffect(dialog,coverAllowed){
        if(dialog!="Kitap kapağı"||!coverAllowed){coverTarget=null;coverSource=null;coverStatus=""}
        if(dialog=="Kitap kapağı"&&!coverAllowed)dialog=""
    }
    var wordbookCandidates by remember { mutableStateOf<List<String>>(emptyList()) }
    var wordbookSource by remember { mutableStateOf<Pair<String,Int>?>(null) }
    var draft by rememberSaveable(studyProfile,chosen){mutableStateOf("")}
    var pageDraft by rememberSaveable{mutableStateOf("")}
    var doublePage by rememberSaveable{mutableStateOf(prefs.getBoolean("double",true))}
    var font by rememberSaveable{mutableIntStateOf(prefs.getInt("font",17).coerceIn(12,32))}
    var spacing by rememberSaveable{mutableIntStateOf(prefs.getInt("spacing",5).coerceIn(2,12))}
    var theme by rememberSaveable{mutableIntStateOf(prefs.getInt("theme",0).coerceIn(0,3))}
    var texture by rememberSaveable{mutableIntStateOf(prefs.getInt("texture",0).coerceIn(0,2))}
    var brightness by rememberSaveable{mutableFloatStateOf(prefs.getFloat("brightness",1f).coerceIn(.4f,1f))}
    var serif by rememberSaveable{mutableStateOf(prefs.getBoolean("serif",true))}
    var speed by rememberSaveable{mutableFloatStateOf(prefs.getFloat("speed",1f).coerceIn(.6f,1.8f))}
    var tracking by rememberSaveable{mutableStateOf(prefs.getBoolean("tracking",true))}
    val cursorKey=HayBookCursorPolicy.key(studyProfile.name)
    var cursorMode by remember(studyProfile){mutableStateOf(HayBookCursorPolicy.parse(cursorKey?.let{prefs.getString(it,null)}))}
    fun setCursorMode(mode:HayBookCursorPolicy.Mode):Boolean{
        if(AdvancedPrefs.get(ctx).profile!=studyProfile)return false
        if(cursorKey!=null&&!prefs.edit().putString(cursorKey,mode.name).commit())return false
        cursorMode=mode
        return true
    }

    var voice by rememberSaveable{mutableStateOf(prefs.getString("voice","").orEmpty())}
    var enginePackage by rememberSaveable{mutableStateOf(prefs.getString("engine","").orEmpty())}
    var pitch by rememberSaveable{mutableFloatStateOf(prefs.getFloat("pitch",1f).coerceIn(.65f,1.4f))}
    var allowNetwork by rememberSaveable{mutableStateOf(prefs.getBoolean("networkVoice",false))}
    var narrationMode by rememberSaveable{mutableIntStateOf(prefs.getInt("narrationMode",-1).coerceIn(-1,bookNarrations.lastIndex))}
    var expressive by rememberSaveable{mutableStateOf(prefs.getBoolean("expressive",true))}
    var speechChunkEnd by remember{mutableIntStateOf(0)}
    var previewing by remember{mutableStateOf(false)}
    var languageOverride by rememberSaveable{mutableStateOf("")}
    var speakPage by remember{mutableIntStateOf(0)}
    var speakEnd by remember{mutableIntStateOf(0)}
    var speaking by remember{mutableStateOf(false)}
    var autoRead by rememberSaveable{mutableStateOf(true)}
    var animate by rememberSaveable{mutableStateOf(true)}
    var showLibrary by rememberSaveable{mutableStateOf(true)}
    var libraryFullscreen by rememberSaveable{mutableStateOf(false)}
    var drawerOpen by rememberSaveable(bookLayout.name){mutableStateOf(bookLayout.initialDrawer(cfg.screenWidthDp >= 650 && cfg.screenWidthDp > cfg.screenHeightDp))}
    var popularShelf by rememberSaveable{mutableStateOf(false)}
    val referenceAtlas=rememberShelfDecor()
    var pageSound by rememberSaveable{mutableStateOf(prefs.getBoolean("pageSound",true))}
    var catalog by remember{mutableStateOf<List<HayBookCatalog>>(emptyList())}
    var openedRevision by remember{mutableIntStateOf(0)}
    var importAddress by rememberSaveable{mutableStateOf("")}
    var translationSource by rememberSaveable(chosen){mutableStateOf("")}
    var translateFirst by rememberSaveable(chosen){mutableStateOf("1")}
    var translateLast by rememberSaveable(chosen){mutableStateOf("")}
    var operationLabel by remember{mutableStateOf("")}
    var operationProgress by remember{mutableFloatStateOf(-1f)}
    LaunchedEffect(Unit){catalog=withContext(Dispatchers.IO){runCatching{HayBookDiscovery.bundled(ctx)}.getOrDefault(emptyList())}}
    LaunchedEffect(pageSound){prefs.edit().putBoolean("pageSound",pageSound).apply()}
    var controls by rememberSaveable{mutableStateOf(true)}
    var textFocus by remember{mutableStateOf(false)}
    val flip=remember{Animatable(0f)}
    var turning by remember{mutableStateOf(false)}
    var speechEvent by remember{mutableStateOf<(Int,Int,Boolean,String)->Unit>({_,_,_,_->})}
    val speech=remember(enginePackage){BookSpeech(ctx,enginePackage){s,e,d,msg->speechEvent(s,e,d,msg)}}
    DisposableEffect(speech){onDispose{speech.close()}}
    val book=books.firstOrNull{it.id==chosen}
    val pdfCropKey=HayBookPdfCropPolicy.key(studyProfile.name,chosen)
    var pdfZoom by remember(studyProfile,chosen){mutableFloatStateOf(1f)}
    var remoteLaser by remember(studyProfile,chosen){mutableStateOf<Offset?>(null)}
    var pdfCrop by remember(studyProfile,chosen){mutableStateOf(pdfCropKey?.let{runCatching{HayBookPdfCropPolicy.decode(prefs.getString(it,null))}.getOrNull()}?:HayBookPdfCropPolicy.Crop())}
    val comicKey=HayBookComicPolicy.key(studyProfile.name,chosen)
    var comicView by remember(studyProfile,chosen){mutableStateOf(HayBookComicPolicy.decode(comicKey?.let{prefs.getString(it,null)}))}
    val canComic=book?.format=="cbz"&&loadedId==chosen&&loaded?.images?.isNotEmpty()==true
    val comicRtl=canComic&&comicView.rtl
    fun applyComicView(next:HayBookComicPolicy.View):Boolean{
        if(!next.valid()||!canComic||showLibrary||AdvancedPrefs.get(ctx).profile!=studyProfile||book?.id!=chosen||loadedId!=chosen)return false
        if(comicKey!=null&&!prefs.edit().putString(comicKey,HayBookComicPolicy.encode(next)).commit())return false
        comicView=next
        return true
    }
    val canCropPdf=book?.format=="pdf"&&loadedId==chosen&&(loaded?.pdfCount?:0)>0
    fun applyPdfCrop(next:HayBookPdfCropPolicy.Crop):Boolean{
        if(!next.valid()||!canCropPdf||showLibrary||AdvancedPrefs.get(ctx).profile!=studyProfile||book?.id!=chosen||loadedId!=chosen)return false
        if(pdfCropKey!=null&&!prefs.edit().putString(pdfCropKey,HayBookPdfCropPolicy.encode(next)).commit())return false
        pdfCrop=next
        return true
    }

    val audio=book?.let{HayBookLibrary.isAudio(it)}==true
    val language=languageOverride.ifBlank{val tagged=book?.let{HayBookLibrary.tags(ctx,it.id).language};val known=mapOf("Türkçe" to "tr-TR","İngilizce" to "en-US","Arapça" to "ar","Almanca" to "de","Fransızca" to "fr","İspanyolca" to "es")[tagged];val origin=book?.origin.orEmpty();if(known!=null)known else if(origin.startsWith("Gutenberg")){val code=origin.substringAfter(" • ","en");if(code=="tr")"tr-TR" else if(code=="en")"en-US" else code}else "tr-TR"}
    val narrationTags=book?.let{remember(it.id,tagRefresh){HayBookLibrary.tags(ctx,it.id)}}
    val activeNarration=if(narrationMode<0)automaticBookNarration(listOf(book?.title.orEmpty(),book?.origin.orEmpty(),narrationTags?.genre.orEmpty(),narrationTags?.age.orEmpty()).joinToString(" ")) else narrationMode
    val narration=bookNarrations[activeNarration]
    val total=loaded?.count?:0
    val textPages=loaded?.pages.orEmpty()
    val first=remember{FocusRequester()}
    val tabMenuFocus=remember{FocusRequester()}
    val menuToggle=remember{FocusRequester()}
    val referenceFirst=remember{FocusRequester()}
    val readerFocus=remember{FocusRequester()}
    val featuredFocus=remember{FocusRequester()}
    val libraryReturnFocus=remember{FocusRequester()}
    val selectedShelfFocus=remember{FocusRequester()}
    fun requestBookFocus(vararg targets:FocusRequester) {
        targets.any { runCatching { it.requestFocus() }.isSuccess }
    }
    var returningFromReader by rememberSaveable{mutableStateOf(false)}
    val visibleLines=remember(chosen){mutableStateMapOf<Int,List<Int>>()}
    fun spreadStart(index:Int):Int=if(doublePage&&landscape)index.coerceAtLeast(0)/2*2 else index.coerceAtLeast(0)
    LaunchedEffect(controls,showLibrary,libraryFullscreen,drawerOpen,examOpen,dialog,tab,book?.id){
        if(!examOpen&&dialog.isBlank()){
            textFocus=false
            withFrameNanos{}
            runCatching{
                if(showLibrary&&controls){
                    if(libraryFullscreen) requestBookFocus(featuredFocus,referenceFirst,menuToggle)
                    else if(drawerOpen) {
                        if(bookLayout==HayBookLayout.NOVA)requestBookFocus(tabMenuFocus,first,menuToggle) else first.requestFocus()
                    }
                    else if(returningFromReader){
                        returningFromReader=false
                        requestBookFocus(selectedShelfFocus,libraryReturnFocus,featuredFocus,referenceFirst,menuToggle)
                    } else if(tab==0&&query.isBlank()&&ageFilter=="Tümü"&&languageFilter=="Tümü"&&genreFilter=="Tümü"&&books.isNotEmpty()){
                        requestBookFocus(featuredFocus,referenceFirst,menuToggle)
                    } else menuToggle.requestFocus()
                } else readerFocus.requestFocus()
            }
        }
    }
    LaunchedEffect(doublePage,landscape){page=spreadStart(speakPage)}
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var foreground by remember{mutableStateOf(lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED))}
    var paceResumed by remember(lifecycle){mutableStateOf(lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))}
    var paceEpoch by remember(lifecycle){mutableIntStateOf(0)}
    DisposableEffect(lifecycle){
        val observer=androidx.lifecycle.LifecycleEventObserver{_,_->
            foreground=lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
            paceResumed=lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
            if(!paceResumed)paceEpoch++
        }
        lifecycle.addObserver(observer);onDispose{lifecycle.removeObserver(observer)}
    }
    val paceKey=HayBookReadingPacePolicy.bookKey(studyProfile.name,chosen)
    var paceEnabled by remember(studyProfile){mutableStateOf(HayBookReadingPaceStore.enabled(ctx,studyProfile.name))}
    var paceSamples by remember(studyProfile,chosen){mutableStateOf(HayBookReadingPaceStore.read(ctx,studyProfile.name,chosen))}
    var paceVisit by remember(studyProfile,chosen){mutableStateOf<HayBookReadingPacePolicy.PageVisit?>(null)}
    var paceMessage by remember(studyProfile,chosen){mutableStateOf("")}
    var paceShelfRevision by remember(studyProfile){mutableIntStateOf(0)}
    val paceEligible=paceEnabled&&paceKey!=null&&HayBookReadingPaceStore.enabled(ctx,studyProfile.name)&&
        paceResumed&&!showLibrary&&!examOpen&&dialog.isBlank()&&!audio&&!doublePage&&!busy&&!turning&&
        !speaking&&!previewing&&loadedId==chosen&&textPages.getOrNull(page)?.isNotBlank()==true
    LaunchedEffect(paceEligible,paceKey,page,paceEpoch,loaded){
        paceVisit=paceKey?.let{HayBookReadingPacePolicy.start(it,page,android.os.SystemClock.elapsedRealtime(),paceEligible)}
        if(paceEligible && HayBookReadingPaceStore.recordShelfSnapshot(ctx,studyProfile.name,chosen,page,textPages.size))paceShelfRevision++
    }

    SideEffect{HayBookStudyQuiet.update(studyToken,study?.quietActive==true&&study?.bookId==chosen&&foreground&&!showLibrary&&!examOpen)}
    LaunchedEffect(study?.bookId,study?.focusEnd,chosen,foreground,showLibrary,examOpen,studyProfile){
        if(!foreground||showLibrary||examOpen||study?.bookId!=chosen){
            study=null;studySeconds=0L;HayBookStudyQuiet.clear(studyToken);return@LaunchedEffect
        }
        while(study!=null){
            val current=study?:break
            val now=android.os.SystemClock.elapsedRealtime()
            val next=HayBookStudyPolicy.advance(current,now)
            study=next;studySeconds=HayBookStudyPolicy.remainingSeconds(next,now)
            if(next.phase==HayBookStudyPolicy.Phase.FINISHED)break
            delay(1000)
        }
    }
    val remotePdfOwner=AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN
    LaunchedEffect(chosen,loadedId,page,total,showLibrary,examOpen,foreground,remotePdfOwner,book?.format){
        HayTvPhoneRemote.updateBookStatus(HayCastBookStatusPolicy.visible(
            foreground&&!showLibrary&&!examOpen&&book!=null&&loadedId==chosen,
            remotePdfOwner,book?.format.orEmpty(),page,total))
    }
    DisposableEffect(Unit){onDispose{HayTvPhoneRemote.updateBookStatus(null)}}
    fun stopSpeech(){speech.stop();speaking=false;previewing=false}
    LaunchedEffect(foreground){if(!foreground)stopSpeech()}
    fun savePosition(){if(chosen.isNotBlank()&&loaded!=null&&loadedId==chosen&&progressWritingId!=chosen)HayBookLibrary.savePosition(ctx,chosen,HayBookPosition(speakPage,offset,audioMs))}
    LaunchedEffect(sleepTimer,chosen,foreground,showLibrary,examOpen){
        val timer=sleepTimer?:return@LaunchedEffect
        if(!HayBookSleepTimerPolicy.belongs(timer,chosen,foreground,!showLibrary&&!examOpen)){
            if(sleepTimer==timer&&chosen==timer.bookId&&!foreground){stopSpeech();audioPauseEpoch++}
            sleepTimer=null;sleepSeconds=0;sleepMessage="Okuma oturumu sona erdi; zamanlayıcı kapatıldı."
            return@LaunchedEffect
        }
        while(sleepTimer==timer&&chosen==timer.bookId&&foreground&&!showLibrary&&!examOpen){
            val remaining=HayBookSleepTimerPolicy.remainingSeconds(timer,android.os.SystemClock.elapsedRealtime())
            sleepSeconds=remaining
            if(remaining<=0){
                stopSpeech();audioPauseEpoch++;savePosition()
                sleepTimer=null;sleepMessage="Uyku süresi doldu. Ses duraklatıldı, okuma konumu korundu."
                break
            }
            delay(1000)
        }
    }
    fun readingStyle()=HayBookReadingStyle(font,spacing,theme,texture,brightness,serif,doublePage,tracking).normalize()
    fun applyReadingStyle(raw:HayBookReadingStyle){
        val style=raw.normalize();font=style.font;spacing=style.spacing;theme=style.theme;texture=style.texture
        brightness=style.brightness;serif=style.serif;doublePage=style.doublePage;tracking=style.tracking
    }
    fun startBookSleepTimer(minutes:Int){
        if(chosen.isBlank()||showLibrary||examOpen||!foreground)return
        val prepared=HayBookSleepTimerPolicy.start(chosen,minutes,android.os.SystemClock.elapsedRealtime())?:return
        sleepTimer=prepared;sleepSeconds=minutes*60L;sleepMessage="Zamanlayıcı başlatıldı."
    }
    fun returnToLibrary(){savePosition();stopSpeech();returningFromReader=!showLibrary;drawerOpen=bookLayout==HayBookLayout.NOVA&&bookLayout.initialDrawer(cfg.screenWidthDp>=650&&cfg.screenWidthDp>cfg.screenHeightDp);showLibrary=true;controls=true;openedRevision++}
    fun selectBook(id:String){savePosition();stopSpeech();if(chosen!=id){loaded=null;loadedId="";chosen=id};textFocus=false;drawerOpen=false;showLibrary=false;controls=false;HayBookLibrary.noteOpened(ctx,id);openedRevision++}
    fun showBookInfo(id:String){if(books.any{it.id==id}){bookInfoId=id;dialog="Kitap ayrıntısı";textFocus=false}}
    fun showBookMetadata(id:String){if(books.any{it.id==id}){bookInfoId=id;dialog="Kitap bilgileri";textFocus=false}else error="Önce kütüphanenden bir kitap seç."}
    fun showCoverEditor(entry:HayBookRecord){
        if(busy||coverPickTicket!=null||!HayBookCustomCover.allowed(ctx))return
        if(HayBookLibrary.books(ctx).none{it==entry})return
        coverEpoch++;coverTarget=entry;coverSource=null;coverStyle=HayBookCoverStyle();coverStatus="";dialog="Kitap kapağı"
    }
    fun importUri(uri:Uri){if(busy)return;busy=true;error="";scope.launch{try{val b=withContext(Dispatchers.IO){HayBookLibrary.importBook(ctx,uri)};books=HayBookLibrary.books(ctx);selectBook(b.id)}catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty().ifBlank{"Kitap açılamadı."}}finally{busy=false}}}
    val coverPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        val ticket=coverPickTicket;coverPickTicket=null
        if(uri!=null&&ticket!=null&&!busy&&dialog=="Kitap kapağı"&&coverTarget?.id==ticket.first&&coverEpoch==ticket.second&&HayBookCustomCover.allowed(ctx)){
            busy=true;coverStatus="Görsel hazırlanıyor…"
            scope.launch{
                try{
                    val image=withContext(Dispatchers.IO){HayBookCustomCover.decode(ctx,uri)}
                    if(dialog=="Kitap kapağı"&&coverTarget?.id==ticket.first&&coverEpoch==ticket.second&&HayBookCustomCover.allowed(ctx)){coverSource=image;coverStatus="Görsel hazır. Önizlemeyi inceleyip kaydedin."}
                }catch(c:CancellationException){throw c}catch(e:Exception){
                    if(dialog=="Kitap kapağı"&&coverEpoch==ticket.second)coverStatus=e.message.orEmpty().ifBlank{"Görsel okunamadı."}
                }finally{busy=false}
            }
        }
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){uris->
        if(uris.isNotEmpty()&&!busy){
            busy=true;error="";scope.launch{
                var last:HayBookRecord?=null
                val errors=mutableListOf<String>()
                try{
                    uris.forEachIndexed{i,uri->
                        operationLabel="Kitap ekleniyor: "+(i+1)+"/"+uris.size
                        operationProgress=i.toFloat()/uris.size
                        try{last=withContext(Dispatchers.IO){HayBookLibrary.importBook(ctx,uri)}}catch(c:CancellationException){throw c}catch(e:Exception){errors.add(e.message.orEmpty())}
                    }
                    books=HayBookLibrary.books(ctx)
                    if(uris.size==1)last?.let{selectBook(it.id)}
                    if(errors.isNotEmpty())error=errors.size.toString()+" dosya eklenemedi: "+errors.first()
                }finally{busy=false;operationLabel="";operationProgress=-1f}
            }
        }
    }
    var pendingAnnotationExport by remember{mutableStateOf<Pair<HayBookAnnotationExportSnapshot,String>?>(null)}
    var annotationExportStatus by remember{mutableStateOf("")}
    fun finishAnnotationExport(uri:Uri?){
        val selected=pendingAnnotationExport
        pendingAnnotationExport=null
        if(uri==null){annotationExportStatus="Dışa aktarma iptal edildi.";return}
        if(selected==null||busy){annotationExportStatus="Not arşivi kaydedilemedi. Kitabı açıp yeniden deneyin.";return}
        val (snapshot,format)=selected
        busy=true;operationLabel="Not arşivi kaydediliyor…";annotationExportStatus=operationLabel
        scope.launch{
            try{
                withContext(Dispatchers.IO){
                    val output=HayBookAnnotationExport.encode(snapshot,format)
                    val stream=ctx.contentResolver.openOutputStream(uri,"w")?:throw java.io.IOException("Dosya açılmadı.")
                    stream.bufferedWriter(Charsets.UTF_8).use{it.write(output)}
                }
                annotationExportStatus="Not arşivi kaydedildi."
            }catch(c:CancellationException){throw c}catch(_:Exception){annotationExportStatus="Not arşivi kaydedilemedi. Dosya erişimini ve depolama alanını kontrol edin."}
            finally{busy=false;operationLabel=""}
        }
    }
    val exportAnnotationJson=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){finishAnnotationExport(it)}
    val exportAnnotationMarkdown=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")){finishAnnotationExport(it)}
    var progressTargetId by remember(studyProfile){mutableStateOf("")}
    var transferId by rememberSaveable{mutableStateOf("")}
    val transferExport=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->if(uri!=null&&!busy){val record=books.firstOrNull{it.id==transferId};if(record!=null){busy=true;scope.launch{try{withContext(Dispatchers.IO){HayBookLibrary.exportTransfer(ctx,record,uri)};error="Aktarım dosyası kaydedildi. Telefona gönderip HayBook aktarımını aç."}catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty().ifBlank{"Aktarım kaydedilemedi."}}finally{busy=false}}}}}
    val transferImport=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null&&!busy){busy=true;scope.launch{try{val record=withContext(Dispatchers.IO){HayBookLibrary.importTransfer(ctx,uri)};books=HayBookLibrary.books(ctx);favorites=HayBookLibrary.favorites(ctx);selectBook(record.id);tab=0;error=""}catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty().ifBlank{"Aktarım okunamadı."}}finally{busy=false}}}}
    fun importFile(){picker.launch(arrayOf("*/*"))}
    fun importLink(){
        if(busy||importAddress.isBlank())return
        busy=true;error="";dialog="";operationLabel="Kitap dosyası indiriliyor…"
        scope.launch{
            try{val b=withContext(Dispatchers.IO){HayBookLibrary.importUrl(ctx,importAddress)};books=HayBookLibrary.books(ctx);selectBook(b.id);importAddress=""}
            catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty().ifBlank{"Bağlantı indirilemedi."}}
            finally{busy=false;operationLabel="";operationProgress=-1f}
        }
    }
    fun extractReadableBook(){
        val original=book?:return
        if(busy)return
        stopSpeech();busy=true;dialog="";error="";operationLabel="Kitap metni çıkarılıyor…";operationProgress=0f
        scope.launch{
            try{
                val extracted=HayBookTextExtraction.createReadableCopy(ctx,original){done,count->
                    withContext(Dispatchers.Main){operationLabel="Sayfa metni çıkarılıyor: "+done+"/"+count;operationProgress=done.toFloat()/count.coerceAtLeast(1)}
                }
                books=HayBookLibrary.books(ctx);selectBook(extracted.id)
            }catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty().ifBlank{"Metin çıkarılamadı."}}
            finally{busy=false;operationLabel="";operationProgress=-1f}
        }
    }
    fun downloadTurkishVoice(spec: HayBookVoiceDownload.VoicePackSpec = HayBookVoiceDownload.catalog.first()){
        if(busy)return
        stopSpeech();busy=true;error="";dialog="";operationLabel="${spec.displayName} indiriliyor…";operationProgress=-1f
        scope.launch{
            try{
                val apk=HayBookVoiceDownload.download(ctx,spec){progress->withContext(Dispatchers.Main){operationProgress=if(progress<0)-1f else progress/100f;operationLabel="${spec.displayName} "+if(progress<0)"indiriliyor…" else "%"+progress}}
                HayBookVoiceDownload.install(ctx,apk)
                error="Android kurulumunu onayladıktan sonra Ses menüsünden yeni motoru seç."
            }catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty().ifBlank{"Ses motoru kurulamadı."}}
            finally{busy=false;operationLabel="";operationProgress=-1f}
        }
    }
    fun translationReady(): Boolean {
        if (HayalComponents.isInstalled(ctx, HayalComponent.TRANSLATION)) return true
        HayalComponents.openInstaller(ctx, HayalComponent.TRANSLATION)
        return false
    }
    fun prepareTranslationModels(all:Boolean){
        if (!translationReady()) return
        if(busy)return
        stopSpeech();busy=true;dialog="";operationLabel="Dil modelleri indiriliyor…";operationProgress=0f;error=""
        scope.launch{
            try{
                val failures=HayBookTranslation.prepareLanguages(ctx,all){done,count,code->withContext(Dispatchers.Main){operationLabel="Dil paketi: "+Locale.forLanguageTag(code).getDisplayLanguage(Locale("tr","TR"))+" • "+done+"/"+count;operationProgress=done.toFloat()/count.coerceAtLeast(1)}}
                error=if(failures.isEmpty())"Çeviri dil paketleri hazır." else "İndirilemeyen diller: "+failures.joinToString(", ")
            }catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty()}
            finally{busy=false;operationLabel="";operationProgress=-1f}
        }
    }
    fun translateBook(first:Int=0,last:Int=-1){
        if (!translationReady()) return
        val original=book?:return
        if(busy)return
        stopSpeech();busy=true;error="";dialog="";operationLabel="Türkçe dil modeli hazırlanıyor…";operationProgress=0f
        scope.launch{
            try{
                val translated=HayBookTranslation.translate(ctx,original,translationSource.ifBlank{language},first,last){done,count->
                    withContext(Dispatchers.Main){operationLabel=if(done==0)"Türkçe dil modeli hazırlanıyor…" else "Türkçeye çevriliyor: "+done+"/"+count;operationProgress=done.toFloat()/count}
                }
                books=HayBookLibrary.books(ctx);languageOverride="";selectBook(translated.id)
            }catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty().ifBlank{"Çeviri tamamlanamadı."}}
            finally{busy=false;operationLabel="";operationProgress=-1f}
        }
    }
    fun downloadSacred(meal:Boolean){
        if(busy)return
        busy=true;error=""
        scope.launch{
            try{
                val b=withContext(Dispatchers.IO){if(meal)HayBookLibrary.downloadElmalili(ctx)else HayBookLibrary.downloadQuran(ctx)}
                books=HayBookLibrary.books(ctx);selectBook(b.id);tab=0
            }catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty().ifBlank{"Eser indirilemedi."}}
            finally{busy=false}
        }
    }
    fun openTurkishVersion(){
        val original=book?:return
        if(busy)return
        if(original.origin.startsWith("Tanzil Quran Text")){downloadSacred(true);return}
        HayBookLibrary.turkishEdition(ctx,original)?.let{selectBook(it.id);dialog="";return}
        val edition=HayBookLibrary.turkishCatalogEdition(ctx,original,catalog)
        if(edition!=null){dialog="";busy=true;error="";operationLabel="Türkçe baskı indiriliyor…";scope.launch{
            try{val record=withContext(Dispatchers.IO){HayBookLibrary.download(ctx,edition)};books=HayBookLibrary.books(ctx);selectBook(record.id)}
            catch(c:CancellationException){throw c}catch(e:Exception){error="Türkçe baskı indirilemedi: "+e.message.orEmpty();dialog="Türkçeye çevir"}
            finally{busy=false;operationLabel=""}
        };return}
        translateFirst=(speakPage+1).coerceAtLeast(1).toString();translateLast="";dialog="Türkçeye çevir"
    }
    fun downloadTurkish(title:String){if(busy)return;busy=true;error="";scope.launch{try{val b=withContext(Dispatchers.IO){HayBookLibrary.downloadTurkishStory(ctx,title)};books=HayBookLibrary.books(ctx);selectBook(b.id);tab=0}catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty().ifBlank{"Eser indirilemedi."}}finally{busy=false}}}
    fun download(item:HayBookCatalog,open:Boolean=true){if(busy)return;busy=true;error="";operationLabel="Tam kitap indiriliyor: "+item.title;scope.launch{try{val b=withContext(Dispatchers.IO){HayBookLibrary.download(ctx,item)};books=HayBookLibrary.books(ctx);if(open){selectBook(b.id);tab=0}}catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty().ifBlank{"İndirme başarısız."}}finally{busy=false;operationLabel="";operationProgress=-1f}}}
    LaunchedEffect(Unit){busy=true;operationLabel="Kütüphane açılıyor…";try{withContext(Dispatchers.IO){HayBookLibrary.removeDemoBooks(ctx)};books=HayBookLibrary.books(ctx);if(chosen.isBlank()||books.none{it.id==chosen})chosen=HayBookLibrary.last(ctx).takeIf{id->books.any{it.id==id}}?:books.firstOrNull()?.id.orEmpty()}catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty()}finally{busy=false;operationLabel=""}}
    LaunchedEffect(initialUri){if(initialUri.startsWith("content://"))importUri(Uri.parse(initialUri))}
    LaunchedEffect(chosen,book){loaded=null;loadedId="";stopSpeech();val b=book?:return@LaunchedEffect;val pos=HayBookLibrary.position(ctx,b.id);page=pos.page;speakPage=page;offset=pos.offset;audioMs=pos.audio;audioSeek=-1;marks=HayBookLibrary.marks(ctx,b.id);notes=HayBookLibrary.notes(ctx,b.id);try{loaded=withContext(Dispatchers.IO){HayBookLibrary.load(b)};speakPage=page.coerceIn(0,(loaded!!.count-1).coerceAtLeast(0));page=spreadStart(speakPage);offset=offset.coerceIn(0,loaded!!.pages.getOrNull(speakPage)?.length?:0);speakEnd=offset;loadedId=b.id}catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty().ifBlank{"Kitap okunamadı."}}}
    LaunchedEffect(chosen,page,offset,audioMs,speakPage,loaded){if(chosen.isNotBlank()&&loaded!=null)savePosition()}
    LaunchedEffect(font,spacing,theme,texture,brightness,serif,doublePage,speed,tracking){prefs.edit().putInt("font",font).putInt("spacing",spacing).putInt("theme",theme).putInt("texture",texture).putFloat("brightness",brightness).putBoolean("serif",serif).putBoolean("double",doublePage).putFloat("speed",speed).putBoolean("tracking",tracking).apply()}
    fun startSpeech(index:Int,start:Int){
        searchFocus=null
        if(book?.origin?.startsWith("Tanzil Quran Text")==true)return
        val text=textPages.getOrNull(index)?:return
        speakPage=index;offset=start.coerceIn(0,text.length);speakEnd=offset
        speechChunkEnd=narrationSegmentEnd(text,offset,expressive)
        val part=text.substring(offset,speechChunkEnd).trimEnd()
        val lively=expressive&&part.endsWith("!")
        val question=expressive&&part.endsWith("?")
        val rate=(speed*narration.rate*(if(lively)1.05f else if(question).96f else 1f)).coerceIn(.6f,1.8f)
        val tone=(pitch*narration.tone*(if(lively)1.06f else if(question)1.03f else 1f)).coerceIn(.65f,1.4f)
        speaking=speech.speak(text,offset,rate,language,voice,tone,allowNetwork,speechChunkEnd)
        if(!speaking)error=speech.status
    }
    LaunchedEffect(narrationMode,expressive){prefs.edit().putInt("narrationMode",narrationMode).putBoolean("expressive",expressive).apply()}
    LaunchedEffect(enginePackage,voice,pitch,allowNetwork){prefs.edit().putString("engine",enginePackage).putString("voice",voice).putFloat("pitch",pitch).putBoolean("networkVoice",allowNetwork).apply()}
    SideEffect{speechEvent={s,e,done,msg->
        if(previewing){if(done||msg.isNotBlank()){previewing=false;if(msg.isNotBlank())error=msg}}else
        if(msg.isNotBlank()){error=msg;stopSpeech()}else if(done){if(speaking&&speechChunkEnd<(textPages.getOrNull(speakPage)?.length?:0)){val current=textPages[speakPage];var next=speechChunkEnd;while(next<current.length&&current[next].isWhitespace())next++;if(next<current.length)startSpeech(speakPage,next)else{offset=current.length;speaking=false;if(autoRead&&speakPage+1<textPages.size){val following=speakPage+1;page=spreadStart(following);startSpeech(following,0)}}}else if(speaking&&autoRead&&speakPage+1<textPages.size){val next=speakPage+1;page=spreadStart(next);startSpeech(next,0)}else{offset=textPages.getOrNull(speakPage)?.length?:0;speaking=false}}else if(speaking&&loadedId==book?.id&&HayBookCursorPolicy.validEngineRange(textPages.getOrNull(speakPage).orEmpty(),s,e,speechChunkEnd)){offset=s;speakEnd=e}
    }}
    fun jump(next:Int,nextOffset:Int=0){if(total<=0)return;remoteLaser=null;paceVisit=null;searchFocus=null;stopSpeech();speakPage=next.coerceIn(0,total-1);page=spreadStart(speakPage);offset=nextOffset.coerceIn(0,textPages.getOrNull(speakPage)?.length?:0);speakEnd=(offset+1).coerceAtMost(textPages.getOrNull(speakPage)?.length?:0)}
    val decorativePageMotion=LocalDecorativeMotionEnabled.current
    val paperAudio=remember{BookPaperSound()}
    DisposableEffect(paperAudio){onDispose{paperAudio.close()}}
    fun turn(delta:Int,spread:Boolean=doublePage&&landscape){
        if(turning||total==0||audio)return
        val target=(page+delta*(if(spread)2 else 1)).coerceAtLeast(0)
        if(target>=total||target==page)return
        val sampledBook=chosen;val sampledContent=loaded;val sampledProfile=studyProfile;val sampledEpoch=paceEpoch
        val paceSeconds=paceKey?.let{HayBookReadingPacePolicy.sample(paceVisit,it,page,target,
            android.os.SystemClock.elapsedRealtime(),paceEligible&&!spread&&delta==1&&
            lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))}
        paceVisit=null
        turning=true
        if(pageSound)paperAudio.play()
        stopSpeech()
        val physical=HayBookComicPolicy.physicalDelta(delta,comicRtl)
        scope.launch{
            try{
                if(animate&&decorativePageMotion)flip.animateTo(if(physical>0)-86f else 86f,tween(240))
                jump(target)
                if(paceSeconds!=null&&page==target&&sampledEpoch==paceEpoch&&sampledBook==chosen&&loadedId==sampledBook&&
                    sampledContent===loaded&&AdvancedPrefs.get(ctx).profile==sampledProfile&&paceEnabled&&
                    !showLibrary&&!examOpen&&dialog.isBlank()&&!busy&&!doublePage&&
                    lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)){
                    if(HayBookReadingPaceStore.append(ctx,sampledProfile.name,sampledBook,paceSeconds)){
                        paceSamples=HayBookReadingPaceStore.read(ctx,sampledProfile.name,sampledBook);paceMessage="";paceShelfRevision++
                    }else paceMessage="Süre kaydı kaydedilemedi; önceki ölçümler korundu."
                }
                if(animate&&decorativePageMotion){flip.snapTo(if(physical>0)88f else -88f);flip.animateTo(0f,tween(310))}
            }finally{turning=false;flip.snapTo(0f)}
        }
    }
    fun toggleRead(){if(book?.origin?.startsWith("Tanzil Quran Text")==true){error="Kur’an tilaveti için Dinî ve Antik Eserler içindeki gerçek okuyucu kaynağını kullan. Sistem TTS tilavet değildir.";return};if(audio){audioToggle=if(audioToggle<0)1 else audioToggle+1;return};if(speaking){stopSpeech();return};if(textPages.isEmpty()){error="Bu dosya görsel sayfalardan oluşuyor; metin seslendirme desteklenmiyor.";return};val current=textPages.getOrNull(speakPage)?:return;if(offset>=current.length&&speakPage<textPages.lastIndex){val next=speakPage+1;page=spreadStart(next);startSpeech(next,0)}else startSpeech(speakPage,if(offset>=current.length)0 else offset)}
    fun readingCursor(index:Int):HayBookCursorPolicy.Range?{
        if(index!=speakPage)return null
        val text=textPages.getOrNull(index)?:return null
        searchFocus?.takeIf{it.page==index&&it.start==offset&&HayBookCursorPolicy.validEngineRange(text,it.start,it.end,text.length)}?.let{
            return HayBookCursorPolicy.Range(it.start,it.end)
        }
        if(!tracking)return null
        return HayBookCursorPolicy.range(text,offset,speakEnd,cursorMode,visibleLines[index].orEmpty(),language)
    }
    fun readingOffsets(index:Int):List<Int>{
        val text=textPages.getOrNull(index).orEmpty()
        if(text.isEmpty())return listOf(0)
        return visibleLines[index]?.filter{it in 0 until text.length}?.distinct()?.takeIf{it.isNotEmpty()}
            ?: (listOf(0)+Regex("[.!?\\n]+\\s*").findAll(text).map{it.range.last+1}.filter{it<text.length}.toList()).distinct()
    }
    fun moveReadingOffset(delta:Int){
        if(turning||total==0)return
        if(audio){audioSeek=(audioMs+delta*15000L).coerceAtLeast(0);return}
        if(textPages.isEmpty()){turn(delta);return}
        val resume=speaking
        val points=readingOffsets(speakPage)
        val line=points.indexOfLast{it<=offset}.coerceAtLeast(0)
        var targetPage=speakPage
        var targetOffset=points.getOrNull(line+delta)
        if(targetOffset==null){
            targetPage=speakPage+delta
            if(targetPage !in textPages.indices)return
            val next=readingOffsets(targetPage)
            targetOffset=if(delta>0)next.first() else next.last()
        }
        val nextOffset=targetOffset?:return
        jump(targetPage,nextOffset)
        val text=textPages.getOrNull(targetPage).orEmpty()
        speakEnd=readingOffsets(targetPage).firstOrNull{it>offset}?:text.length
        if(resume)startSpeech(targetPage,nextOffset)
    }
    val (bookVoice,toggleBookVoice)=rememberHayVoice(!examOpen&&dialog.isBlank(),speaking||previewing){alternatives->
        var handled=false
        for(heard in alternatives){
            when(normalizeHayVoice(heard)){
                "sonraki sayfa","ileri sayfa","sayfayi cevir","sonraki"->{turn(1);handled=true}
                "onceki sayfa","geri sayfa","onceki"->{turn(-1);handled=true}
                "asagi kaydir","sonraki satir"->{moveReadingOffset(1);handled=true}
                "yukari kaydir","onceki satir"->{moveReadingOffset(-1);handled=true}
                "okumaya basla","devam et","oku"->{if(!speaking)toggleRead();handled=true}
                "duraklat","dur","okumayi durdur"->{stopSpeech();handled=true}
                "kitapligi ac","kutuphaneyi ac"->{returnToLibrary();handled=true}
                "okuma menusu","menuyu ac"->{controls=true;handled=true}
                "tam ekran"->{if(book!=null){controls=false;showLibrary=false};handled=true}
            }
            if(handled)break
        }
        handled
    }
    fun listenBook(){if(!bookVoice.enabled)stopSpeech();toggleBookVoice()}
    fun currentBookLocationReady()=book!=null&&loadedId==chosen&&loaded!=null
    val wordbookAllowed = HayBookWordbookStore.allowed(ctx)
    fun openWordbook() {
        if (!HayBookWordbookStore.allowed(ctx)) return
        stopSpeech()
        val pageText = if (!showLibrary && !audio && currentBookLocationReady()) textPages.getOrNull(speakPage) else null
        wordbookCandidates = pageText?.let { HayBookWordbookPolicy.candidates(it) }.orEmpty()
        wordbookSource = if (pageText != null) chosen to speakPage else null
        dialog = "Kelime defteri"
    }
    LaunchedEffect(wordbookAllowed, dialog, chosen, speakPage, showLibrary) {
        if (!wordbookAllowed && dialog == "Kelime defteri") dialog = ""
        if (!wordbookAllowed || dialog != "Kelime defteri" || showLibrary || wordbookSource != (chosen to speakPage)) {
            wordbookSource = null; wordbookCandidates = emptyList()
        }
    }
    fun beginAnnotationExport(format:String){
        if(book!=null&&currentBookLocationReady()&&!busy&&pendingAnnotationExport==null){
            if(marks.size>10_000||notes.size>10_000||notes.sumOf{it.text.length.toLong()}>1_000_000L){
                annotationExportStatus="Not arşivi dışa aktarma boyut sınırını aşıyor.";return
            }
            val snapshot=HayBookAnnotationExportSnapshot(book.title,book.author,book.format,audio,total,marks.toList(),notes.toList())
            annotationExportStatus=""
            pendingAnnotationExport=snapshot to format
            val filename="haybook-notlar-"+book.id.filter(Char::isLetterOrDigit).take(12)
            try{
                if(format=="json")exportAnnotationJson.launch(filename+".json")else exportAnnotationMarkdown.launch(filename+".md")
            }catch(_:Exception){pendingAnnotationExport=null;annotationExportStatus="Dosya seçici açılamadı."}
        }
    }
    fun openSavedLocation(position:HayBookPosition){
        if(!currentBookLocationReady())return
        if(!HayBookBookmarkTimeline.valid(position,audio,total))return
        if(showLibrary)selectBook(chosen)
        if(audio)audioSeek=position.audio else jump(position.page,position.offset)
        showLibrary=false;controls=true;dialog=""
    }
    fun mark(){
        if(!currentBookLocationReady())return
        val pos=if(audio)HayBookPosition(audio=audioMs)else HayBookPosition(speakPage,offset)
        if(!HayBookBookmarkTimeline.valid(pos,audio,total))return
        val existing=marks.firstOrNull{if(audio)it.audio==pos.audio else it.page==pos.page&&it.offset==pos.offset}
        marks=if(existing!=null)marks-existing else marks+pos
        HayBookLibrary.marks(ctx,chosen,marks)
    }
    fun toggleFavorite(){if(book==null)return;favorites=if(chosen in favorites)favorites-chosen else favorites+chosen;HayBookLibrary.favorites(ctx,favorites)}
    fun back(){when{dialog.isNotBlank()->{if(previewing)stopSpeech();dialog="";textFocus=false};showLibrary&&libraryFullscreen->{libraryFullscreen=false};!controls->{controls=true};!showLibrary->{returnToLibrary()};drawerOpen->{drawerOpen=false};else->{savePosition();stopSpeech();onBack()}}}
    BackHandler{back()}
    DisposableEffect(ctx){var current:Context?=ctx;while(current!=null&&current !is MainActivity)current=(current as? ContextWrapper)?.baseContext;val owner=current as? MainActivity;var last=0L;val h:(MotionEvent)->Boolean={e->val code=bookAxisDirection(e.getAxisValue(MotionEvent.AXIS_X),e.getAxisValue(MotionEvent.AXIS_Y))?:bookAxisDirection(e.getAxisValue(MotionEvent.AXIS_HAT_X),e.getAxisValue(MotionEvent.AXIS_HAT_Y));if(code!=null&&android.os.SystemClock.uptimeMillis()-last>170){last=android.os.SystemClock.uptimeMillis();dispatchPhoneRemoteKey(ctx,code)};true};owner?.bookJoystickHandler=h;onDispose{if(owner!=null&&owner.bookJoystickHandler===h)owner.bookJoystickHandler=null}}
    if(examOpen){HayBookExamPage(onBack={examOpen=false},onPdf={source->if(!busy){busy=true;scope.launch{try{val record=withContext(Dispatchers.IO){HayBookLibrary.downloadDrivingPdf(ctx,source)};books=HayBookLibrary.books(ctx);examOpen=false;selectBook(record.id);tab=0}catch(c:CancellationException){throw c}catch(ex:Exception){error=ex.message.orEmpty().ifBlank{"Belge açılamadı."};examOpen=false}finally{busy=false}}}});return}
    val bookRemoteOwner=remember(studyProfile,chosen,book?.file,loadedId){Any()}
    val pdfRemoteActive=studyProfile==HayalProfile.MAIN&&canCropPdf&&foreground&&!showLibrary&&!examOpen&&dialog.isBlank()&&!busy&&total>0&&loaded?.pages?.getOrNull(page)==null
    DisposableEffect(bookRemoteOwner){onDispose{HayCastBookControl.clear(bookRemoteOwner)}}
    LaunchedEffect(pdfRemoteActive,page,chosen){if(!pdfRemoteActive)remoteLaser=null}
    SideEffect{
        if(pdfRemoteActive)HayCastBookControl.publish(bookRemoteOwner,page+1,total,pdfZoom,apply={command->
            if(AdvancedPrefs.get(ctx).profile!=HayalProfile.MAIN||!canCropPdf||!foreground||showLibrary||examOpen||dialog.isNotBlank()||busy||turning||loadedId!=chosen||loaded?.pages?.getOrNull(page)!=null||!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))false
            else when(command.kind){
                "previous","next"->{
                    val delta=if(command.kind=="next")1 else -1
                    val target=(page+delta*(if(doublePage&&landscape)2 else 1)).coerceAtLeast(0)
                    if(target>=total||target==page)false else{jump(target);page==spreadStart(target)}
                }
                "zoom_in","zoom_out","zoom_reset"->{
                    val next=when(command.kind){"zoom_in"->(pdfZoom+.25f).coerceAtMost(4f);"zoom_out"->(pdfZoom-.25f).coerceAtLeast(1f);else->1f}
                    if(next==pdfZoom)false else{pdfZoom=next;true}
                }
                "laser"->if(command.x.isFinite()&&command.y.isFinite()&&command.x in 0f..1f&&command.y in 0f..1f){remoteLaser=Offset(command.x,command.y);true}else false
                "hide_laser"->{remoteLaser=null;true}
                else->false
            }
        },hideLaser={remoteLaser=null})
        else HayCastBookControl.clear(bookRemoteOwner)
    }
    val visibleLayout=if(controls)bookLayout else HayBookLayout.LEGACY
    val visiblePalette=visibleLayout.palette()
    androidx.compose.runtime.CompositionLocalProvider(
        LocalFocusSection provides if (showLibrary) "haybook_tab_$tab" else "haybook_reader",
        LocalHayBookLayout provides visibleLayout,
        LocalHayBookPalette provides visiblePalette,
        LocalHayBookShelfStyle provides if(showLibrary&&studyProfile==HayalProfile.MAIN)shelfStyle else HayBookShelfStyle.THEME,
        LocalHayBookShelfLayoutPrefs provides (if(showLibrary&&studyProfile==HayalProfile.MAIN)(shelfLayoutPrefs?:HayBookShelfLayoutPrefs()) else HayBookShelfLayoutPrefs())
    ) {
    BoxWithConstraints(Modifier.fillMaxSize().background(if(showLibrary&&bookLayout!=HayBookLayout.LEGACY)Brush.verticalGradient(listOf(visiblePalette.surface,visiblePalette.panel)) else if(showLibrary)homeBackgroundBrush(LocalTheme.current) else Brush.radialGradient(listOf(Color(0xFF352416),Color(0xFF100D0C),Color(0xFF090B0D)))).onPreviewKeyEvent{e->
        val code=e.nativeKeyEvent.keyCode
        if((textFocus&&showLibrary&&controls)||dialog.isNotBlank())false else {
            val supported=(!showLibrary&&code in NativeKey.KEYCODE_F1..NativeKey.KEYCODE_F12) || code in setOf(NativeKey.KEYCODE_MENU,NativeKey.KEYCODE_BUTTON_START,NativeKey.KEYCODE_VOICE_ASSIST,NativeKey.KEYCODE_MEDIA_PLAY_PAUSE,NativeKey.KEYCODE_BUTTON_X,NativeKey.KEYCODE_BUTTON_Y,NativeKey.KEYCODE_BUTTON_B,NativeKey.KEYCODE_BUTTON_L1,NativeKey.KEYCODE_BUTTON_R1,NativeKey.KEYCODE_MEDIA_NEXT,NativeKey.KEYCODE_MEDIA_PREVIOUS,NativeKey.KEYCODE_MEDIA_STOP,NativeKey.KEYCODE_MEDIA_REWIND,NativeKey.KEYCODE_MEDIA_FAST_FORWARD,NativeKey.KEYCODE_PAGE_UP,NativeKey.KEYCODE_PAGE_DOWN) || (!controls&&!showLibrary&&code in setOf(NativeKey.KEYCODE_DPAD_UP,NativeKey.KEYCODE_DPAD_DOWN,NativeKey.KEYCODE_DPAD_LEFT,NativeKey.KEYCODE_DPAD_RIGHT,NativeKey.KEYCODE_DPAD_CENTER,NativeKey.KEYCODE_ENTER,NativeKey.KEYCODE_NUMPAD_ENTER,NativeKey.KEYCODE_BUTTON_A))
            if(!supported)false else{
                val openMenu=!controls&&!showLibrary&&code in setOf(NativeKey.KEYCODE_DPAD_CENTER,NativeKey.KEYCODE_ENTER,NativeKey.KEYCODE_NUMPAD_ENTER,NativeKey.KEYCODE_BUTTON_A)
                val trackRepeat=!controls&&!showLibrary&&code in setOf(NativeKey.KEYCODE_DPAD_UP,NativeKey.KEYCODE_DPAD_DOWN)
                if(openMenu){if(e.type==KeyEventType.KeyUp&&!e.nativeKeyEvent.isCanceled)controls=true}
                else if(e.type==KeyEventType.KeyDown&&(e.nativeKeyEvent.repeatCount==0||trackRepeat))when(code){
                NativeKey.KEYCODE_MENU,NativeKey.KEYCODE_BUTTON_START->if(!showLibrary)controls=true else if(libraryFullscreen)libraryFullscreen=false else drawerOpen=!drawerOpen
                NativeKey.KEYCODE_F1->if(!speaking)toggleRead()
                NativeKey.KEYCODE_F2->stopSpeech()
                NativeKey.KEYCODE_F3->moveReadingOffset(-1)
                NativeKey.KEYCODE_F4->moveReadingOffset(1)
                NativeKey.KEYCODE_F10->turn(1)
                NativeKey.KEYCODE_F11->turn(-1)
                NativeKey.KEYCODE_F12->{returnToLibrary()}
                NativeKey.KEYCODE_VOICE_ASSIST->if(!showLibrary)listenBook()
                NativeKey.KEYCODE_BUTTON_B->back()
                NativeKey.KEYCODE_BUTTON_Y->{controls=!controls;showLibrary=false;textFocus=false}
                NativeKey.KEYCODE_BUTTON_X,NativeKey.KEYCODE_MEDIA_PLAY_PAUSE->toggleRead()
                NativeKey.KEYCODE_MEDIA_STOP->if(audio){audioSeek=0;audioToggle= -1}else stopSpeech()
                NativeKey.KEYCODE_MEDIA_REWIND->if(audio)audioSeek=(audioMs-15000).coerceAtLeast(0)else moveReadingOffset(-1)
                NativeKey.KEYCODE_MEDIA_FAST_FORWARD->if(audio)audioSeek=audioMs+15000 else moveReadingOffset(1)
                NativeKey.KEYCODE_BUTTON_L1,NativeKey.KEYCODE_MEDIA_PREVIOUS,NativeKey.KEYCODE_PAGE_UP->turn(-1)
                NativeKey.KEYCODE_BUTTON_R1,NativeKey.KEYCODE_MEDIA_NEXT,NativeKey.KEYCODE_PAGE_DOWN->turn(1)
                NativeKey.KEYCODE_DPAD_LEFT->turn(HayBookComicPolicy.physicalDelta(-1,comicRtl))
                NativeKey.KEYCODE_DPAD_RIGHT->turn(HayBookComicPolicy.physicalDelta(1,comicRtl))
                NativeKey.KEYCODE_DPAD_UP->moveReadingOffset(-1)
                NativeKey.KEYCODE_DPAD_DOWN->moveReadingOffset(1)
                NativeKey.KEYCODE_DPAD_CENTER,NativeKey.KEYCODE_ENTER->controls=true
            };true}
        }
    }){
        if(showLibrary)SectionWallpaperLayer("haybook")
        if(showLibrary)SceneAtmosphereLayer("haybook")
        val wide=maxWidth>=650.dp&&maxWidth>maxHeight
        val showDetailPanel=wide&&maxWidth>=850.dp
        val referenceReadingWidth=(maxWidth*.34f).coerceIn(184.dp,310.dp)
        val htmlBook=bookLayout.htmlReference&&wide
        val htmlHeaderHeight=(maxHeight*(79f/720f)).coerceIn(40.dp,64.dp)
        val htmlFrameInset=(maxWidth*(34f/1280f)).coerceAtLeast(10.dp)
        val htmlGridViewport=(maxHeight*(558f/720f)-91.dp).coerceAtLeast(210.dp)
        var htmlBookTools by rememberSaveable(bookLayout.name){mutableStateOf(false)}
        val htmlSideWidth=(maxWidth*(when(bookLayout){HayBookLayout.NEON->215f/1280f;HayBookLayout.THEATER->260f/1280f;HayBookLayout.TERRA->280f/1280f;else->290f/1280f})).coerceIn(130.dp,260.dp)
        val showIvoryReading=bookLayout.readingSidebar&&wide&&maxWidth>=650.dp&&!drawerOpen&&!htmlBook
        val shelfViewport=(maxHeight-if(bookLayout.topCategories)96.dp else 48.dp).coerceAtLeast(240.dp)
        val referenceHome=tab==0&&query.isBlank()&&ageFilter=="Tümü"&&languageFilter=="Tümü"&&genreFilter=="Tümü"
        val portrait=maxHeight>maxWidth
        val spread=doublePage&&!portrait
        val readerHeight=(maxHeight*.64f).coerceAtLeast(180.dp)
        val menu:@Composable ()->Unit={
            BookPanel(Modifier.fillMaxWidth()){
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    Image(androidx.compose.ui.res.painterResource(R.drawable.ic_haybook),null,Modifier.size(43.dp));Column{Text("HayBook",color=BookGold,fontFamily=FontFamily.Serif,fontSize=26.sp,fontWeight=FontWeight.Bold);Text("Dijital Kütüphane",color=BookMuted,fontSize=10.sp)}
                }
                HorizontalDivider(color=BookGold.copy(.30f))
                BookKey("Ana ekran",Icons.Rounded.Home,Modifier.fillMaxWidth().focusRequester(first)){savePosition();stopSpeech();onBack()}
                bookTabs.forEachIndexed{i,label->BookKey(label,bookIcons[i],Modifier.fillMaxWidth().then(if(bookLayout==HayBookLayout.NOVA&&i==tab)Modifier.focusRequester(tabMenuFocus)else Modifier),tab==i){if(bookLayout !in setOf(HayBookLayout.NOVA,HayBookLayout.ECLIPSE,HayBookLayout.TERRA,HayBookLayout.NEON)||!wide||i==6)drawerOpen=false;if(i==6){savePosition();stopSpeech();examOpen=true}else{tab=i;popularShelf=false;showLibrary=true}}}
                Spacer(Modifier.height(4.dp))
                book?.let{b->Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){BookCover(b,Modifier.width(48.dp).height(68.dp));Column(Modifier.weight(1f)){Text("Kaldığın yerden devam et",color=BookGold,fontSize=11.sp);Text(b.title,color=BookInk,fontSize=11.sp,maxLines=2);Text(if(total>0)"%"+((page+1)*100/total)else "Sesli kitap",color=BookMuted,fontSize=10.sp)}}}
                BookKey("Kitap ekle",Icons.Rounded.FolderOpen,Modifier.fillMaxWidth()){dialog="Kitap ekle"}
                if(wordbookAllowed) BookKey("Kelime defteri",Icons.Rounded.Quiz,Modifier.fillMaxWidth(),contentId="wordbook_library"){openWordbook()}
                if(HayBookLearningStats.allowed(ctx))BookKey("Öğrenme panosu",Icons.Rounded.Quiz,Modifier.fillMaxWidth(),contentId="book_learning_dashboard"){dialog="Öğrenme panosu"}
                if(studyProfile==HayalProfile.MAIN)BookKey("Kitaplık görünümü",Icons.Rounded.AutoStories,Modifier.fillMaxWidth(),contentId="shelf_appearance"){dialog="Kitaplık görünümü"}
                BookKey("Kitaplık denetimi",Icons.Rounded.Info,Modifier.fillMaxWidth()){dialog="Kitaplık denetimi"}
                if(studyProfile==HayalProfile.MAIN)BookKey("Aile kitap kulübü",Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),contentId="owner_family_reading"){dialog="Aile kitap kulübü"}
                BookKey("Kitap bilgileri / yaş / dil / tür",Icons.Rounded.Edit,Modifier.fillMaxWidth()){showBookMetadata(chosen)}
                BookKey("Telefonda devam et",Icons.Rounded.PhoneAndroid,Modifier.fillMaxWidth()){dialog="Cihazlar arası aktarım"}
                BookKey("Menüyü kapat",Icons.Rounded.Close,Modifier.fillMaxWidth()){drawerOpen=false}
            }
        }
        val shelf:@Composable ()->Unit={
            val shelfGeometry=LocalHayBookShelfLayoutPrefs.current
            val measuredShelf=remember(books,paceShelfRevision,openedRevision,studyProfile,paceEnabled,foreground){
                if(studyProfile!=HayalProfile.MAIN||!paceEnabled||!foreground||!HayBookReadingPaceStore.enabled(ctx,studyProfile.name))emptyList()
                else HayBookReadingShelfPolicy.rank(books.take(512).map{it.id to HayBookReadingPaceStore.shelfEta(ctx,studyProfile.name,it)})
            }
            val measuredMinutes=remember(measuredShelf){measuredShelf.toMap()}
            if(referenceHome){
                val tags=remember(books,tagRefresh){books.associate{it.id to HayBookLibrary.tags(ctx,it.id)}}
                val history=remember(books,openedRevision){books.filter{HayBookLibrary.openCount(ctx,it.id)>0||HayBookLibrary.position(ctx,it.id)!=HayBookPosition()}.sortedByDescending{HayBookLibrary.openedAt(ctx,it.id)}}
                val popular=remember(history,openedRevision){history.sortedByDescending{HayBookLibrary.openCount(ctx,it.id)}}
                val fav=books.filter{it.id in favorites}
                val recommended=catalog.filter{it.category=="Dünya klasikleri"||it.category=="Macera ve gezi"||it.category=="Polisiye ve gizem"}.distinctBy{it.title}.take(10)
                fun localTile(b:HayBookRecord,badge:String=""):ReferenceShelfBook{
                    val path:Any?=b.cover.takeIf{it.isNotBlank()&&File(it).exists()}?.let{File(it)}?:catalog.firstOrNull{HayBookLibrary.catalogOrigin(it)==b.origin}?.let{HayBookLibrary.coverUrl(it)}
                    val pg=HayBookLibrary.position(ctx,b.id).page+1
                    return ReferenceShelfBook(b.title,b.author,path,badge.ifBlank{if(b.id==chosen&&total>0)"%"+((page+1)*100/total).coerceIn(1,100) else "Sayfa "+pg},b.id==chosen){showBookInfo(b.id)}
                }
                fun onlineTile(b:HayBookCatalog):ReferenceShelfBook{
                    val found=HayBookLibrary.findInstalledMatch(books,b)
                    val cover=HayBookLibrary.coverUrl(b)
                    return if(found!=null)ReferenceShelfBook(found.title,found.author,found.cover.takeIf{it.isNotBlank()}?.let{File(it)}?:cover,"Ayrıntılar",found.id==chosen){showBookInfo(found.id)}
                    else ReferenceShelfBook(b.title,b.author,cover,b.language.uppercase()+" • İNDİR"){download(b)}
                }
                fun fillRow(actual:List<ReferenceShelfBook>,count:Int,extra:List<ReferenceShelfBook>):List<ReferenceShelfBook> = (actual+extra.filter{candidate->actual.none{it.title==candidate.title}}).distinctBy{it.title}.take(count)
                val hero=history.take(3).map{localTile(it)}
                val popularBooks=popular.take(7).map{localTile(it,"Oku")}
                val favBooks=fav.take(6).map{localTile(it,"Favori")}
                val children=fillRow(books.filter{tags[it.id]?.genre=="Çocuk ve masal"}.sortedBy{if(tags[it.id]?.language=="Türkçe")0 else 1}.map{localTile(it,(tags[it.id]?.language?:"")+" • Oku")},6,catalog.filter{it.category=="Çocuk ve masal"}.map{onlineTile(it)})
                val religious=(listOf(ReferenceShelfBook("Kur’an-ı Kerim","Arapça asıl",null,"İndir / oku"){downloadSacred(false)},ReferenceShelfBook("Elmalılı Türkçe meal","Elmalılı M. Hamdi Yazır",null,"İndir / oku"){downloadSacred(true)})+hayBookHeritageDownloads.map{onlineTile(it)}).take(6)
                val heroHeight=(if(wide)(shelfViewport*.48f).coerceAtLeast(184.dp) else 200.dp)*shelfGeometry.heightFactor()
                val normalHeight=(if(wide)(shelfViewport*.39f).coerceAtLeast(156.dp) else 184.dp)*shelfGeometry.heightFactor()
                Column(Modifier.fillMaxWidth().padding(bottom=12.dp),verticalArrangement=Arrangement.spacedBy(if(wide)14.dp else 10.dp)){
                    val featured = books.firstOrNull { it.id == chosen } ?: history.firstOrNull() ?: books.firstOrNull()
                    if (featured != null && !showIvoryReading && bookLayout!=HayBookLayout.MOSAIC&&!htmlBook) {
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brush.horizontalGradient(if(bookLayout==HayBookLayout.LEGACY)listOf(Color(0xFF39271D),Color(0xFF161D32)) else listOf(visiblePalette.panel,visiblePalette.surface))).border(1.dp,BookGold.copy(alpha=.55f),RoundedCornerShape(14.dp)).padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                            BookCover(featured,Modifier.width(if(wide)96.dp else 65.dp).height(if(wide)138.dp else 96.dp))
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                                val hasHistory = history.any { it.id == featured.id }
                                Text(if(hasHistory) "OKUMAYA DEVAM ET" else "KÜTÜPHANENDEN SEÇKİ",color=BookGold,fontSize=10.sp,fontWeight=FontWeight.Bold)
                                Text(featured.title,color=if(bookLayout==HayBookLayout.LEGACY)Color.White else BookInk,fontSize=if(wide)24.sp else 19.sp,fontFamily=FontFamily.Serif,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis)
                                Text(featured.author,color=if(bookLayout==HayBookLayout.LEGACY)Color(0xFFE2D3BF) else BookInk,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                                val position=HayBookLibrary.position(ctx,featured.id)
                                if(hasHistory){
                                    val currentTotal=if(featured.id==chosen&&loadedId==chosen)total else 0
                                    val currentPage=(position.page+1).coerceAtLeast(1)
                                    Text(if(HayBookLibrary.isAudio(featured))"Kayıtlı ses konumu" else if(currentTotal>0)"Sayfa ${currentPage.coerceAtMost(currentTotal)} / $currentTotal" else "Kaldığın sayfa: $currentPage",color=if(bookLayout==HayBookLayout.LEGACY)Color(0xFFE8D6B9) else BookMuted,fontSize=11.sp)
                                    if(currentTotal>0&&!HayBookLibrary.isAudio(featured))LinearProgressIndicator(progress={ (currentPage.toFloat()/currentTotal).coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth().height(4.dp),color=BookGold,trackColor=Color(0xFF483C30))
                                }
                                BookKey(if(hasHistory) "Okumaya devam et" else "Hemen oku",Icons.Rounded.PlayCircle,Modifier.fillMaxWidth().focusRequester(featuredFocus),contentId="featured_${featured.id}"){selectBook(featured.id)}
                            }
                        }
                    }
                    if(!bookLayout.topCategories&&!htmlBook) Row(Modifier.fillMaxWidth().horizontalScroll(rememberHayalScrollState("haybook_premium_categories")).focusGroup(),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                        listOf(3,7,11,6,4,5).forEach { index -> BookKey(bookTabs[index],bookIcons[index],Modifier.width(if(wide)112.dp else 100.dp),contentId="premium_category_$index"){if(index==6)examOpen=true else {tab=index;popularShelf=false}} }
                    }
                    // Empty personal history cannot displace the actual library on the first screen.
                    val mosaicCoverWall=(bookLayout==HayBookLayout.MOSAIC&&wide)||htmlBook
                    val recommendationsFirst = bookLayout.posterShelf || history.isEmpty()
                    if(shelfGeometry.fullOrder==null){
                    if(mosaicCoverWall){
                        val preferredCatalog=catalog.sortedWith(compareBy<HayBookCatalog>{if(it.language=="tr"||it.language=="Türkçe")0 else 1}.thenBy{it.title})
                        val columns=shelfGeometry.effective("catalog").columns(if(htmlBook)bookLayout.gridColumns(wide) else 5,wide)
                        val coverWall=fillRow(books.take(columns*2).map{localTile(it)},columns*2,preferredCatalog.take(24).map{onlineTile(it)})
                        if(htmlBook)Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(5.dp)){
                            Text("Kitap koleksiyonu",color=BookInk,fontSize=20.sp,fontWeight=FontWeight.Bold)
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberHayalScrollState("html_book_genre")).focusGroup(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                listOf("Tümü","Roman","Tarih","Bilim","Çocuk ve masal","Din").forEach{genre->BookKey(genre,Icons.Rounded.MenuBook,Modifier.width(if(genre=="Çocuk ve masal")108.dp else 82.dp),genreFilter==genre){genreFilter=genre;tab=0;query=""}}
                            }
                        }
                        MosaicReferenceBookGrid(coverWall,wide,if(htmlBook)htmlGridViewport else shelfViewport,referenceFirst,columns)
                    }
                    if(recommendationsFirst&&!mosaicCoverWall) {
                        val visibleCount=shelfGeometry.effective("suggested").columns(bookLayout.gridColumns(wide),wide)
                        if(shelfGeometry.suggested)ReferenceLibraryShelf("Sizin İçin Önerilenler",Icons.Rounded.AutoStories,recommended.take(visibleCount).map{onlineTile(it)},5,normalHeight,wide,referenceAtlas,firstFocus=referenceFirst,section="suggested"){tab=3}
                        val selection=fillRow(popularBooks,shelfGeometry.effective("popular").columns(bookLayout.gridColumns(wide),wide),catalog.filter{it.category!="Çocuk ve masal"}.map{onlineTile(it)})
                        ReferenceLibraryShelf(if(popularBooks.isEmpty()) "Kütüphaneden Seçkiler" else "En Çok Okunan ve Seçkiler",Icons.Rounded.BarChart,selection,1,normalHeight,wide,referenceAtlas,firstFocus=if(shelfGeometry.suggested)null else referenceFirst,section="popular"){popularShelf=popularBooks.isNotEmpty();tab=if(popularBooks.isNotEmpty())1 else 3}
                    }
                    ReferenceLibraryShelf("Okumaya Devam Et",Icons.Rounded.MenuBook,hero,0,heroHeight,wide,referenceAtlas,"Bir kitap açınca burada görünür.",firstFocus=if(recommendationsFirst)null else referenceFirst,section="recent"){popularShelf=false;tab=1}
                    if(measuredShelf.isNotEmpty()&&HayBookReadingPaceStore.enabled(ctx,studyProfile.name)){
                        val shortReads=measuredShelf.mapNotNull{(id,minutes)->books.firstOrNull{it.id==id}?.let{localTile(it,HayBookReadingPacePolicy.formatEtaTurkish(minutes).orEmpty())}}
                        ReferenceLibraryShelf("Kısa okuma seçkisi",Icons.Rounded.Timer,shortReads,5,normalHeight,wide,referenceAtlas,section="short"){popularShelf=false;tab=1}
                    }
                    if(!recommendationsFirst)ReferenceLibraryShelf("En Çok Okunan",Icons.Rounded.BarChart,popularBooks,1,normalHeight,wide,referenceAtlas,"Okuduğun kitaplardan sıralama oluşur.",section="popular"){popularShelf=true;tab=1}
                    shelfGeometry.order.forEach{section->key(section){when(section){
                        "favorites"->if(shelfGeometry.favorites)ReferenceLibraryShelf("Favori Kitaplar",Icons.Rounded.FavoriteBorder,favBooks,2,normalHeight,wide,referenceAtlas,"Beğendiğin kitapları favorilerine ekle.",section="favorites"){popularShelf=false;tab=4} else Unit
                        "suggested"->if(shelfGeometry.suggested&&(!recommendationsFirst||mosaicCoverWall))ReferenceLibraryShelf("Sana Önerilenler",Icons.Rounded.AutoStories,recommended.take(6).map{onlineTile(it)},5,normalHeight,wide,referenceAtlas,section="suggested"){tab=3} else Unit
                        "children"->if(shelfGeometry.children)ReferenceLibraryShelf("Çocuk ve Masal",Icons.Rounded.AutoStories,children,3,normalHeight,wide,referenceAtlas,section="children"){tab=7} else Unit
                        "heritage"->if(shelfGeometry.heritage)ReferenceLibraryShelf("Dinî ve Tarihî Eserler",Icons.Rounded.AccountBalance,religious,4,normalHeight,wide,referenceAtlas,section="heritage"){tab=11} else Unit
                        else->Unit
                    }}}
                    val turkish=HayBookLibrary.turkishStoryTitles.map{title->ReferenceShelfBook(title,"Ömer Seyfettin",null,"Türkçe • İndir"){downloadTurkish(title)}}
                    ReferenceLibraryShelf("Türkçe Klasik Hikâyeler",Icons.Rounded.MenuBook,turkish,5,normalHeight,wide,referenceAtlas,section="catalog"){genreFilter="Hikâye"}
                    catalog.groupBy{it.category}.filterKeys{it!="Çocuk ve masal"}.forEach{(genre,items)->
                        ReferenceLibraryShelf(genre,Icons.Rounded.MenuBook,items.distinctBy{it.title}.take(6).map{onlineTile(it)},5,normalHeight,wide,referenceAtlas,section="catalog"){genreFilter=genre}
                    }
                    BookKey("İndirilen ve hazır kitaplar",Icons.Rounded.Download,Modifier.fillMaxWidth()){tab=5}
                    }else{
                        val actualOrder=shelfGeometry.fullOrder.filter{section->when(section){
                            "favorites"->shelfGeometry.favorites
                            "suggested"->shelfGeometry.suggested
                            "children"->shelfGeometry.children
                            "heritage"->shelfGeometry.heritage
                            "short"->measuredShelf.isNotEmpty()&&HayBookReadingPaceStore.enabled(ctx,studyProfile.name)
                            else->true
                        }}
                        val firstSection=actualOrder.firstOrNull()
                        actualOrder.forEach{section->key("custom-shelf-$section"){
                            val focus=if(section==firstSection)referenceFirst else null
                            when(section){
                                "recent"->ReferenceLibraryShelf("Okumaya Devam Et",Icons.Rounded.MenuBook,hero,0,heroHeight,wide,referenceAtlas,
                                    "Bir kitap açınca burada görünür.",firstFocus=focus,section=section){popularShelf=false;tab=1}
                                "short"->ReferenceLibraryShelf("Kısa okuma seçkisi",Icons.Rounded.Timer,measuredShelf.mapNotNull{(id,minutes)->books.firstOrNull{it.id==id}?.let{localTile(it,HayBookReadingPacePolicy.formatEtaTurkish(minutes).orEmpty())}},5,normalHeight,wide,referenceAtlas,firstFocus=focus,section=section){popularShelf=false;tab=1}
                                "popular"->ReferenceLibraryShelf("En Çok Okunan",Icons.Rounded.BarChart,popularBooks,1,normalHeight,wide,referenceAtlas,"Okuduğun kitaplardan sıralama oluşur.",firstFocus=focus,section=section){popularShelf=true;tab=1}
                                "favorites"->ReferenceLibraryShelf("Favori Kitaplar",Icons.Rounded.FavoriteBorder,favBooks,2,normalHeight,wide,referenceAtlas,"Beğendiğin kitapları favorilerine ekle.",firstFocus=focus,section=section){popularShelf=false;tab=4}
                                "suggested"->ReferenceLibraryShelf("Sana Önerilenler",Icons.Rounded.AutoStories,recommended.take(shelfGeometry.effective(section).columns(bookLayout.gridColumns(wide),wide)).map{onlineTile(it)},5,normalHeight,wide,referenceAtlas,firstFocus=focus,section=section){tab=3}
                                "children"->ReferenceLibraryShelf("Çocuk ve Masal",Icons.Rounded.AutoStories,children,3,normalHeight,wide,referenceAtlas,firstFocus=focus,section=section){tab=7}
                                "heritage"->ReferenceLibraryShelf("Dinî ve Tarihî Eserler",Icons.Rounded.AccountBalance,religious,4,normalHeight,wide,referenceAtlas,firstFocus=focus,section=section){tab=11}
                                "catalog"->{
                                    if(mosaicCoverWall){
                                        val preferred=catalog.sortedWith(compareBy<HayBookCatalog>{if(it.language=="tr"||it.language=="Türkçe")0 else 1}.thenBy{it.title})
                                        val columns=shelfGeometry.effective(section).columns(if(htmlBook)bookLayout.gridColumns(wide)else 5,wide)
                                        val wall=fillRow(books.take(columns*2).map{localTile(it)},columns*2,preferred.take(24).map{onlineTile(it)})
                                        Text("Kitap koleksiyonu",color=BookInk,fontSize=20.sp,fontWeight=FontWeight.Bold)
                                        if(htmlBook)Row(Modifier.fillMaxWidth().horizontalScroll(rememberHayalScrollState("html_book_genre_custom")).focusGroup(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                            listOf("Tümü","Roman","Tarih","Bilim","Çocuk ve masal","Din").forEach{genre->BookKey(genre,Icons.Rounded.MenuBook,Modifier.width(if(genre=="Çocuk ve masal")108.dp else 82.dp),genreFilter==genre){genreFilter=genre;tab=0;query=""}}
                                        }
                                        MosaicReferenceBookGrid(wall,wide,if(htmlBook)htmlGridViewport else shelfViewport,focus,columns)
                                    }
                                    val turkish=HayBookLibrary.turkishStoryTitles.map{title->ReferenceShelfBook(title,"Ömer Seyfettin",null,"Türkçe • İndir"){downloadTurkish(title)}}
                                    ReferenceLibraryShelf("Türkçe Klasik Hikâyeler",Icons.Rounded.MenuBook,turkish,5,normalHeight,wide,referenceAtlas,firstFocus=if(!mosaicCoverWall)focus else null,section=section){genreFilter="Hikâye"}
                                    catalog.groupBy{it.category}.filterKeys{it!="Çocuk ve masal"}.forEach{(genre,items)->
                                        ReferenceLibraryShelf(genre,Icons.Rounded.MenuBook,items.distinctBy{it.title}.take(6).map{onlineTile(it)},5,normalHeight,wide,referenceAtlas,section=section){genreFilter=genre}
                                    }
                                }
                                "ready"->BookKey("İndirilen ve hazır kitaplar",Icons.Rounded.Download,Modifier.fillMaxWidth().then(if(focus!=null)Modifier.focusRequester(focus)else Modifier)){tab=5}
                            }
                        }}
                    }
                    BookKey("Sınav ve eğitim",Icons.Rounded.Quiz,Modifier.fillMaxWidth()){examOpen=true}
                }
            }else BookPanel(Modifier.fillMaxWidth()){
                Row(verticalAlignment=Alignment.CenterVertically){Text(bookTabs[tab],color=BookInk,fontFamily=FontFamily.Serif,fontSize=18.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));Text("Cihazda "+books.size+" kitap",color=BookMuted,fontSize=11.sp)}
                if(tab==3){HayBookCatalogShelf(wide,books,onDownload={download(it)},onInstall={download(it,false)})}
                else if(tab==7){HayBookChildren{story->if(!busy){busy=true;scope.launch{try{val b=withContext(Dispatchers.IO){HayBookLibrary.childBook(ctx,story)};books=HayBookLibrary.books(ctx);selectBook(b.id);tab=0}catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty()}finally{busy=false}}}}}
                else if(tab==8){HayBookStores{importFile()}}
                else if(tab==9||tab==11){HayBookHeritage(tab==9,onDownload={download(it)},onQuran={if(!busy){busy=true;scope.launch{try{val record=withContext(Dispatchers.IO){HayBookLibrary.downloadQuran(ctx)};books=HayBookLibrary.books(ctx);selectBook(record.id);tab=0}catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty()}finally{busy=false}}}},onMeal={if(!busy){busy=true;scope.launch{try{val record=withContext(Dispatchers.IO){HayBookLibrary.downloadElmalili(ctx)};books=HayBookLibrary.books(ctx);selectBook(record.id);tab=0}catch(c:CancellationException){throw c}catch(e:Exception){error=e.message.orEmpty()}finally{busy=false}}}})}
                else if(tab==10){HayBookWriter(onRead={record->books=HayBookLibrary.books(ctx);selectBook(record.id);tab=0},onImport={importFile()})}
                else{
                    val tags=remember(books,tagRefresh){books.associate{it.id to HayBookLibrary.tags(ctx,it.id)}}
                    if(ageFilter!="Tümü"||languageFilter!="Tümü"||genreFilter!="Tümü")Text("Yaş: "+ageFilter+" • Dil: "+languageFilter+" • Tür: "+genreFilter,color=BookMuted,fontSize=11.sp)
                    val list=books.filter{b->val t=tags[b.id]?:HayBookTags();(ageFilter=="Tümü"||t.age==ageFilter)&&(languageFilter=="Tümü"||t.language==languageFilter)&&(if(bookLayout==HayBookLayout.MOSAIC)HayBookLayout.matchesMosaicGenre(t.genre,genreFilter) else genreFilter=="Tümü"||t.genre==genreFilter)&&(query.isBlank()||(b.title+" "+b.author).contains(query,true))&&when(tab){1->HayBookLibrary.openCount(ctx,b.id)>0||HayBookLibrary.position(ctx,b.id)!=HayBookPosition();2->HayBookLibrary.isAudio(b);4->b.id in favorites;5->HayBookLibrary.isDownloaded(b);else->true}}.sortedBy{if(tags[it.id]?.language=="Türkçe")0 else 1}
                    val columns=if(wide)6 else 3
                    val history=remember(list,openedRevision){list.filter{HayBookLibrary.openCount(ctx,it.id)>0||HayBookLibrary.position(ctx,it.id)!=HayBookPosition()}.sortedByDescending{HayBookLibrary.openedAt(ctx,it.id)}}
                    val popular=remember(history,openedRevision){history.sortedByDescending{HayBookLibrary.openCount(ctx,it.id)}}
                    val groups=if(tab==1)linkedMapOf(if(popularShelf) "En Çok Okunan" to popular else "Okumaya Devam Et" to history) else if(tab==0){
                        linkedMapOf("Okumaya devam et" to history,"En çok okudukların" to popular).apply{
                            shelfGeometry.order.forEach{section->when(section){
                                "favorites"->if(shelfGeometry.favorites)put("Favori kitaplar",list.filter{it.id in favorites}) else Unit
                                "children"->if(shelfGeometry.children)put("Çevrimdışı Türkçe masallar",list.filter{it.origin.startsWith("HayBook özgün kısa masal")}) else Unit
                                else->Unit
                            }}
                            put("İndirilen ve hazır kitaplar",list)
                        }
                    }else linkedMapOf(bookTabs[tab] to list)
                    if(tab==0&&measuredShelf.isNotEmpty()&&HayBookReadingPaceStore.enabled(ctx,studyProfile.name)){
                        val shortReads=measuredShelf.mapNotNull{(id,_)->list.firstOrNull{it.id==id}}
                        if(shortReads.isNotEmpty())groups["Kısa okuma seçkisi"]=shortReads
                    }
                    val selectedGroup=groups.entries.firstOrNull{(_,items)->items.take(if(tab==0)18 else 120).any{it.id==chosen}}?.key
                    groups.forEach{(genre,items)->
                        BookShelfHeader(genre,items.size)
                        if(items.isEmpty())Text(when { query.isNotBlank() -> "Bu aramayla eşleşen kitap yok."; tab == 5 -> "Keşfet bölümünden indirdiğin kitaplar burada görünür."; genre.contains("Favori") -> "Beğendiğin kitapları favorilere ekle."; else -> "Kitap okudukça bu raf dolacak." },color=BookMuted,fontSize=12.sp,modifier=Modifier.padding(8.dp))
                        else BookShelfRow("local_${tab}_$genre",section=HayBookShelfLayoutPrefs.localSection(genre)){items.take(if(tab==0)18 else 120).forEach{b->
                            BookShelfTile(b.title,b.author,b.cover.takeIf{it.isNotBlank()}?.let{File(it)},if(genre=="Kısa okuma seçkisi")HayBookReadingPacePolicy.formatEtaTurkish(measuredMinutes[b.id])?:"Ayrıntılar" else "Ayrıntılar",wide,chosen==b.id,contentId="local_${b.id}",modifier=if(chosen==b.id&&genre==selectedGroup)Modifier.focusRequester(selectedShelfFocus)else Modifier){showBookInfo(b.id)}
                        }}
                    }
                    if(tab==0){
                        val turkish=HayBookLibrary.turkishStoryTitles.filter{query.isBlank()||it.contains(query,true)||"Ömer Seyfettin".contains(query,true)}
                        if(languageFilter in listOf("Tümü","Türkçe")&&genreFilter in listOf("Tümü","Hikâye","Belirtilmemiş")&&ageFilter=="Tümü"&&turkish.isNotEmpty()){
                            BookShelfHeader("Türkçe klasik hikâyeler",turkish.size)
                            BookShelfRow("tr_classic",section="catalog"){turkish.forEach{title->BookShelfTile(title,"Ömer Seyfettin",null,"Türkçe • İndir / oku",wide,contentId="tr_classic_$title"){downloadTurkish(title)}}}
                        }
                        val langCodes=mapOf("Türkçe" to "tr","İngilizce" to "en","Arapça" to "ar","Almanca" to "de","Fransızca" to "fr","İspanyolca" to "es")
                        val ready=catalog.filter{(languageFilter=="Tümü"||it.language==langCodes[languageFilter])&&(if(bookLayout==HayBookLayout.MOSAIC)HayBookLayout.matchesMosaicGenre(it.category,genreFilter) else genreFilter=="Tümü"||it.category==genreFilter)&&(query.isBlank()||(it.title+" "+it.author).contains(query,true))&&ageFilter=="Tümü"}
                        ready.groupBy{it.category}.forEach{(genre,items)->
                            val expanded = genreFilter==genre
                            val pages = HayBookLibrary.catalogPageCount(items,24)
                            val currentPage = libraryCatalogPage.coerceIn(0,pages-1)
                            BookShelfHeader(genre,items.size)
                            BookShelfRow("cat_${genre}_${if(expanded)currentPage else 0}",section="catalog"){
                                HayBookLibrary.catalogPage(items,if(expanded)currentPage else 0,if(expanded)24 else 5).forEach{item->
                                    BookShelfTile(item.title,item.author,HayBookLibrary.coverUrl(item),(if(item.wikiPage.isNotBlank())"Vikikaynak" else item.language.uppercase())+" • İndir / oku",wide,contentId="cat_${genre}_${item.id}_${item.language}"){download(item)}
                                }
                                BookKey(if(expanded)"Tüm raflar" else "Tümünü gör",Icons.Rounded.ArrowForward,Modifier.width(100.dp).height(54.dp)){genreFilter=if(expanded)"Tümü" else genre}
                            }
                            if(expanded && pages>1) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                BookKey("Önceki",Icons.Rounded.SkipPrevious,Modifier.weight(1f)){libraryCatalogPage=(currentPage-1).coerceAtLeast(0)}
                                Text("${currentPage+1} / $pages",color=BookMuted,fontSize=12.sp,modifier=Modifier.align(Alignment.CenterVertically))
                                BookKey("Sonraki",Icons.Rounded.SkipNext,Modifier.weight(1f)){libraryCatalogPage=(currentPage+1).coerceAtMost(pages-1)}
                            }
                        }
                        if(query.isBlank()&&ageFilter=="Tümü"&&genreFilter=="Tümü"&&languageFilter=="Tümü"){
                            BookShelfHeader("Dinî ve antik eserler",0)
                            BookShelfRow("sacred"){BookKey("Kur’an ve meal",Icons.Rounded.MenuBook,Modifier.width(145.dp).height(72.dp)){tab=11};BookKey("Dinler ve tarih",Icons.Rounded.AccountBalance,Modifier.width(145.dp).height(72.dp)){tab=11}}
                            BookShelfHeader("Sınav ve eğitim",0)
                            BookShelfRow("exams"){BookKey("Ehliyet sınavları",Icons.Rounded.Quiz,Modifier.width(145.dp).height(72.dp)){examOpen=true};BookKey("Soru bankası",Icons.Rounded.School,Modifier.width(145.dp).height(72.dp)){examOpen=true};BookKey("Çocuk kitaplığı",Icons.Rounded.AutoStories,Modifier.width(145.dp).height(72.dp)){tab=7}}
                        }
                    }
                }
            }
        }
        val reader:@Composable (Dp)->Unit={pageHeight->
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(5.dp)){
                if(book==null)BookPanel(Modifier.fillMaxWidth().height(pageHeight)){Text("Kütüphanen hazırlanıyor…",color=BookInk)}
                else if(audio&&loadedId!=book.id)BookPanel(Modifier.fillMaxWidth().height(pageHeight)){Text("Sesli kitap hazırlanıyor…",color=BookInk)}
                else if(audio){BookPanel(Modifier.fillMaxWidth().heightIn(min=pageHeight)){
                    BookCover(book,Modifier.align(Alignment.CenterHorizontally).width(124.dp).height(180.dp))
                    Text(book.title,color=BookGold,fontFamily=FontFamily.Serif,fontSize=22.sp)
                    key(book.id,book.file,studyProfile){
                        val audioCurrent:()->Boolean={chosen==book.id&&loadedId==book.id&&AdvancedPrefs.get(ctx).profile==studyProfile&&HayalSections.enabled(ctx,"book")}
                        HayBookAudio(book,audioMs,foreground,audioToggle,audioPauseEpoch,audioSeek,isCurrent=audioCurrent,
                            onSeekHandled={if(audioCurrent())audioSeek=-1}){if(audioCurrent())audioMs=it}
                    }
                }}
                else{
                    Box(Modifier.fillMaxWidth().height(pageHeight).then(if(controls)Modifier.shadow(13.dp,RoundedCornerShape(13.dp)).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(Color(0xFF714420),Color(0xFF21110B),Color(0xFFB28248)))).border(2.dp,BookGold.copy(.8f),RoundedCornerShape(13.dp)).padding(5.dp)else Modifier.clipToBounds())){
                        Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(2.dp)){
                            val firstCursor=readingCursor(page)
                            val secondCursor=if(spread)readingCursor(page+1)else null
                            HayBookComicPolicy.visualPages(page,spread,comicRtl).forEachIndexed{visualIndex,logicalPage->
                                key(logicalPage){
                                    val cursor=if(logicalPage==page)firstCursor else secondCursor
                                    val right=visualIndex==1
                                    PaperLeaf(book,loaded,logicalPage,font,spacing,theme,texture,brightness,serif,cursor?.start?:-1,cursor?.end?:-1,marks.any{it.page==logicalPage},pdfCrop,if(canComic)comicView else HayBookComicPolicy.View(),if(canCropPdf)pdfZoom else 1f,
                                        Modifier.weight(1f).fillMaxHeight().graphicsLayer{
                                            rotationY=if(!spread||right)flip.value else 0f
                                            cameraDistance=(if(right)20f else 18f)*density
                                            if(right)transformOrigin=TransformOrigin(0f,.5f)
                                        },right,{lines->visibleLines[logicalPage]=lines}){o->
                                        stopSpeech();speakPage=logicalPage;offset=o;speakEnd=(o+1).coerceAtMost(textPages.getOrNull(logicalPage)?.length?:0)
                                    }
                                }
                            }
                        }
                        if(spread)Box(Modifier.align(Alignment.Center).fillMaxHeight().width(12.dp).background(Brush.horizontalGradient(listOf(Color.Transparent,Color.Black.copy(.32f),Color.Transparent))))
                        if(controls)Canvas(Modifier.align(Alignment.TopCenter).width(18.dp).height(50.dp)){val path=Path().apply{moveTo(0f,0f);lineTo(size.width,0f);lineTo(size.width,size.height);lineTo(size.width/2,size.height*.82f);lineTo(0f,size.height);close()};drawPath(path,Brush.horizontalGradient(listOf(Color(0xFF7D1822),Color(0xFFC54A47),Color(0xFF6D1020))));drawLine(Color(0xFFE9C17B),Offset(2f,1f),Offset(2f,size.height*.84f),1f)}
                        if(pdfRemoteActive)remoteLaser?.let{point->
                            Canvas(Modifier.fillMaxSize()){
                                val location=Offset(point.x.coerceIn(0f,1f)*size.width,point.y.coerceIn(0f,1f)*size.height)
                                drawCircle(Color.White.copy(alpha=.90f),9.dp.toPx(),location)
                                drawCircle(Color(0xFFE52A36),5.dp.toPx(),location)
                            }
                        }
                    }
                    if(controls){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){BookKey("Önceki",Icons.Rounded.SkipPrevious,Modifier.weight(1f).focusRequester(readerFocus)){turn(-1,spread)};BookKey("Sayfa "+(if(total>0)page+1 else 0)+" / "+total,Icons.Rounded.MenuBook,Modifier.weight(1f)){pageDraft=(page+1).toString();dialog="Sayfaya Git"};BookKey("Sonraki",Icons.Rounded.SkipNext,Modifier.weight(1f)){turn(1,spread)}}
                        if(total>0)LinearProgressIndicator(progress={((page+1f)/total).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(3.dp),color=BookGold,trackColor=Color(0xFF483C30))
                        if(paceEnabled&&HayBookReadingPaceStore.allowed(ctx,studyProfile.name)&&loadedId==chosen&&textPages.isNotEmpty()){
                            val estimate=HayBookReadingPacePolicy.formatEtaTurkish(
                                HayBookReadingPacePolicy.remainingMinutes(page,total,paceSamples.orEmpty()))
                            Text(when{
                                paceMessage.isNotBlank()->paceMessage
                                paceSamples==null->"Okuma süresi kaydı okunamadı."
                                doublePage->"Süre tahmini için tek sayfaya geç."
                                estimate!=null->"Yaklaşık kalan okuma süresi • $estimate"
                                else->"Süre tahmini için en az iki uygun sayfa geçişi gerekli."
                            },color=BookMuted,fontSize=11.sp,modifier=Modifier.testTag("haybook-reading-pace"))
                        }
                    }
                }
                if(controls){BookPanel(Modifier.fillMaxWidth()){
                    ReaderActionGroup("Ses ve takip",listOf(
                        ReaderAction(if(speaking)"Duraklat"else"Sesli okuma",if(speaking)Icons.Rounded.Pause else Icons.Rounded.Headphones,speaking,"reader_voice",if(audio||book==null)readerFocus else null){toggleRead()},
                        ReaderAction("Ses ayarları",Icons.Rounded.RecordVoiceOver,id="reader_voice_settings"){dialog="Ses"},
                        ReaderAction(if(bookVoice.enabled)"Mikrofonu kapat"else"Sesli komut",Icons.Rounded.Mic,bookVoice.enabled,"reader_mic"){listenBook()},
                        ReaderAction("%.1f".format(speed)+"×",Icons.Rounded.Speed,id="reader_speed"){stopSpeech();speed=if(speed>=1.8f).6f else (speed+.2f).coerceAtMost(1.8f)},
                        ReaderAction("Takip: "+(if(tracking)cursorMode.label else "Kapalı"),Icons.Rounded.CenterFocusStrong,tracking,"reader_tracking"){
                            if(AdvancedPrefs.get(ctx).profile==studyProfile){
                                if(!tracking){if(setCursorMode(HayBookCursorPolicy.Mode.ENGINE))tracking=true}
                                else if(cursorMode==HayBookCursorPolicy.Mode.SENTENCE)tracking=false
                                else setCursorMode(cursorMode.next())
                            }
                        }
                    ))
                    ReaderActionGroup("Okuma görünümü",buildList{
                        add(ReaderAction("Aa −",Icons.Rounded.Remove,id="reader_font_down"){font=(font-1).coerceAtLeast(12)})
                        add(ReaderAction("Aa +",Icons.Rounded.Add,id="reader_font_up"){font=(font+1).coerceAtMost(32)})
                        add(ReaderAction("Tema",Icons.Rounded.Palette,id="reader_theme"){theme=(theme+1)%4})
                        add(ReaderAction("Satır",Icons.Rounded.FormatLineSpacing,id="reader_spacing"){spacing=if(spacing>=12)2 else spacing+2})
                        add(ReaderAction(if(spread)"Çift sayfa"else"Tek sayfa",Icons.Rounded.MenuBook,spread,"reader_spread"){doublePage=!doublePage})
                        add(ReaderAction("Ayarlar",Icons.Rounded.Settings,id="reader_appearance"){dialog="Ayarlar"})
                        if(canCropPdf&&loaded?.pages?.getOrNull(page)==null){
                            add(ReaderAction("PDF −",Icons.Rounded.Remove,id="reader_pdf_zoom_out"){pdfZoom=(pdfZoom-.25f).coerceAtLeast(1f)})
                            add(ReaderAction("PDF %"+(pdfZoom*100).toInt(),Icons.Rounded.CenterFocusStrong,id="reader_pdf_zoom_reset"){pdfZoom=1f})
                            add(ReaderAction("PDF +",Icons.Rounded.Add,id="reader_pdf_zoom_in"){pdfZoom=(pdfZoom+.25f).coerceAtMost(4f)})
                        }
                    },maxColumns=4)
                    ReaderActionGroup("Kitap araçları",buildList{
                        add(ReaderAction("Yer imleri ("+marks.size+")",Icons.Rounded.Bookmark,id="reader_marks"){dialog="Yer İşaretleri"})
                        add(ReaderAction("İşaretle",Icons.Rounded.BookmarkAdd,id="reader_mark"){mark()})
                        add(ReaderAction("Notlar ("+notes.size+")",Icons.Rounded.EditNote,id="reader_notes"){dialog="Notlar"})
                        add(ReaderAction("Favori",Icons.Rounded.Favorite,chosen in favorites,"reader_favorite"){toggleFavorite()})
                        if(!audio)add(ReaderAction(if(book?.origin?.startsWith("Tanzil Quran Text")==true)"Türkçe meal"else"Türkçesi / Çevir",Icons.Rounded.Translate,id="reader_translate"){openTurkishVersion()})
                        if(book?.format in setOf("pdf","cbz"))add(ReaderAction("Metni çıkar",Icons.Rounded.TextFields,id="reader_extract"){dialog="Metni çıkar"})
                        if(canCropPdf&&studyProfile==HayalProfile.MAIN)add(ReaderAction("PDF içindekiler",Icons.Rounded.MenuBook,id="reader_pdf_outline"){dialog="PDF içindekiler"})
                    },maxColumns=4)
                    if(canComic)BookKey("Çizgi roman görünümü · ${if(comicView.rtl)"Sağdan sola" else "Soldan sağa"} · %${comicView.zoom}",Icons.Rounded.Crop,Modifier.fillMaxWidth()){dialog="Çizgi roman görünümü"}
                    if(book!=null)BookKey(if(sleepTimer!=null)"Uyku • %02d:%02d".format(sleepSeconds/60,sleepSeconds%60) else "Uyku zamanlayıcısı",Icons.Rounded.Timer,Modifier.fillMaxWidth(),sleepTimer!=null,contentId="book_sleep_timer"){dialog="Uyku zamanlayıcısı"}
                    if(sleepMessage.isNotBlank())Text(sleepMessage,color=BookMuted,fontSize=11.sp)
                    if(book!=null)BookKey("Çalışma oturumu",Icons.Rounded.Timer,Modifier.fillMaxWidth(),study!=null,contentId="book_study_timer"){dialog="Çalışma oturumu"}
                    if(!audio&&book!=null&&loadedId==chosen&&textPages.isNotEmpty()&&HayBookReadingPaceStore.allowed(ctx,studyProfile.name))
                        BookKey("Okuma süresi tahmini",Icons.Rounded.Timer,Modifier.fillMaxWidth(),paceEnabled,contentId="book_reading_pace"){dialog="Okuma süresi tahmini"}

                    if(!audio&&textPages.isNotEmpty()&&loadedId==book?.id)BookKey("Metinde ara",Icons.Rounded.Search,Modifier.fillMaxWidth()){dialog="Kitap içinde ara"}
                    if(wordbookAllowed)BookKey("Kelime defteri",Icons.Rounded.Quiz,Modifier.fillMaxWidth(),contentId="wordbook_candidates"){openWordbook()}
                }}
            }
        }
        Column(Modifier.fillMaxSize().padding(if(showLibrary&&controls)0.dp else 6.dp),verticalArrangement=Arrangement.spacedBy(if(showLibrary&&controls)0.dp else 4.dp)){
            if(busy){if(operationProgress>=0f)LinearProgressIndicator(progress={operationProgress.coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth(),color=BookGold)else LinearProgressIndicator(Modifier.fillMaxWidth(),color=BookGold);if(operationLabel.isNotBlank())Text(operationLabel,color=BookGold,fontSize=11.sp)}
            if(error.isNotBlank())Text(error,color=Color(0xFFFFBBA5),fontSize=12.sp)
            if(showLibrary&&controls){
                if(libraryFullscreen){
                    Row(Modifier.fillMaxWidth().height(40.dp).padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        Text("HayBook • Tam ekran kütüphane",color=BookGold,fontSize=15.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                        BookKey("Tam ekrandan çık",Icons.Rounded.FullscreenExit,Modifier.width(160.dp).focusRequester(menuToggle),contentId="book_library_fullscreen_exit"){libraryFullscreen=false}
                    }
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberHayalScrollState("haybook_fullscreen_shelf_$tab"))){shelf()}
                }else{
                if(htmlBook)HtmlModuleHeader(LocalTheme.current,"haybook",Modifier.height(htmlHeaderHeight),{savePosition();stopSpeech();onBack()},{htmlBookTools=!htmlBookTools})
                if(!htmlBook||htmlBookTools)Row(Modifier.fillMaxWidth().height(if(htmlBook)38.dp else if(wide)52.dp else 48.dp).background(Brush.horizontalGradient(if(bookLayout==HayBookLayout.LEGACY)listOf(Color(0xFF2C201C),Color(0xFF192337),Color(0xFF111722)) else listOf(visiblePalette.panel,visiblePalette.surface))).padding(horizontal=10.dp),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
                    BookKey("",if(drawerOpen)Icons.Rounded.Close else Icons.Rounded.Menu,Modifier.width(39.dp).focusRequester(menuToggle)){drawerOpen=!drawerOpen}
                    Icon(Icons.Rounded.MenuBook,null,tint=homeFocus(LocalTheme.current),modifier=Modifier.size(28.dp))
                    Text("HayBook",color=if(bookLayout==HayBookLayout.LEGACY)Color(0xFFFFE2AE) else BookGold,fontFamily=FontFamily.Serif,fontSize=if(wide)27.sp else 20.sp,fontWeight=FontWeight.Bold)
                    if(wide){Box(Modifier.width(1.dp).height(23.dp).background(BookGold.copy(.65f)));Text("Dijital Kütüphane",color=if(bookLayout==HayBookLayout.LEGACY)Color(0xFFE3D7C5) else BookMuted,fontFamily=FontFamily.Serif,fontSize=14.sp);Spacer(Modifier.width(14.dp))}
                    BookKey(if(query.isBlank())"Kitap veya yazar ara" else query,Icons.Rounded.Search,Modifier.weight(1f)){tab=0;drawerOpen=false;dialog="Kitap ara"}
                    BookKey(if(wide)"Filtrele" else "",Icons.Rounded.FilterList,Modifier.width(if(wide)106.dp else 38.dp)){tab=0;drawerOpen=false;dialog="Kitap filtreleri"}
                    BookKey("",Icons.Rounded.Fullscreen,Modifier.width(40.dp),contentId="book_library_fullscreen"){drawerOpen=false;libraryFullscreen=true}
                }
                if(bookLayout.topCategories&&!drawerOpen){
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberHayalScrollState("haybook_mosaic_tabs")).focusGroup().padding(horizontal=8.dp,vertical=4.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        if(bookLayout==HayBookLayout.MOSAIC&&wide){
                            val actualGenres=listOf("Tümü" to "Tümü","Roman" to "Roman","Tarih" to "Tarih","Bilim" to "Bilim","Düşünce" to "Felsefe","Çocuk" to "Çocuk ve masal","Din" to "Din")
                            actualGenres.forEach{(label,target)->
                                BookKey(label,Icons.Rounded.MenuBook,Modifier.width(if(label=="Düşünce")96.dp else 76.dp),genreFilter==target,contentId="mosaic_genre_$label"){
                                    tab=0;popularShelf=false;genreFilter=target;query=""
                                }
                            }
                            BookKey("Kütüphanem",Icons.Rounded.MenuBook,Modifier.width(100.dp),contentId="mosaic_library"){tab=1;genreFilter="Tümü"}
                            BookKey("Tüm bölümler",Icons.Rounded.Menu,Modifier.width(110.dp),contentId="mosaic_more"){drawerOpen=true}
                        }else bookTabs.forEachIndexed{i,label->BookKey(label,bookIcons[i],Modifier.width(if(wide)138.dp else 124.dp),tab==i,contentId="mosaic_tab_$i"){if(i==6){savePosition();stopSpeech();examOpen=true}else{tab=i;popularShelf=false}}}
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal=if(htmlBook)htmlFrameInset else 0.dp),horizontalArrangement=Arrangement.spacedBy(if(htmlBook)9.dp else 6.dp)){
                    val htmlSideRight=bookLayout in setOf(HayBookLayout.TERRA,HayBookLayout.THEATER)
                    val htmlSidebar:@Composable ()->Unit={
                        Column(Modifier.width(htmlSideWidth).fillMaxHeight().verticalScroll(rememberHayalScrollState("html_book_side")).testTag("haybook-html-sidebar")){
                            if(drawerOpen)menu()else BookPanel(Modifier.fillMaxWidth().heightIn(min=300.dp)){
                                Text("HAYBOOK • KİTAPLIK",color=BookMuted,fontSize=10.sp,fontWeight=FontWeight.Bold)
                                Text("Dijital okuma odan",color=BookInk,fontSize=25.sp,fontWeight=FontWeight.Bold,maxLines=3)
                                Text("Kitaplar, kategoriler ve kaldığın sayfa.",color=BookMuted,fontSize=12.sp)
                                Spacer(Modifier.height(10.dp))
                                BookKey("Okumaya devam",Icons.Rounded.MenuBook,Modifier.fillMaxWidth()){tab=1;popularShelf=false}
                                BookKey("Dosya ekle",Icons.Rounded.FolderOpen,Modifier.fillMaxWidth()){dialog="Kitap ekle"}
                                BookKey("Sesli okuma",Icons.Rounded.Headphones,Modifier.fillMaxWidth()){tab=2}
                                BookKey("Sınav merkezi",Icons.Rounded.Quiz,Modifier.fillMaxWidth()){examOpen=true}
                                Spacer(Modifier.height(8.dp))
                                BookKey("Tüm bölümler",Icons.Rounded.Menu,Modifier.fillMaxWidth()){drawerOpen=true}
                            }
                        }
                    }
                    if(htmlBook&&!htmlSideRight)htmlSidebar()
                    if(!htmlBook&&drawerOpen&&!(wide&&bookLayout==HayBookLayout.TERRA))Column((if(wide)Modifier.width(210.dp)else Modifier.weight(1f)).fillMaxHeight().verticalScroll(rememberHayalScrollState("haybook_drawer"))){menu()}
                    if((!showIvoryReading||bookLayout==HayBookLayout.THEATER)&&(wide||!drawerOpen))Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberHayalScrollState("haybook_shelf_$tab"))){shelf()}
                    if(htmlBook&&htmlSideRight)htmlSidebar()
                    if(!htmlBook&&((showDetailPanel && book != null && !bookLayout.topCategories && !bookLayout.readingSidebar)||showIvoryReading)) Column(Modifier.width(if(showIvoryReading)referenceReadingWidth else 196.dp).fillMaxHeight()
                        .then(if(showIvoryReading)Modifier.testTag("haybook-reference-reading-sidebar")else Modifier).verticalScroll(rememberHayalScrollState("haybook_detail"))){
                        val currentBook=book
                        if(currentBook==null)BookPanel(Modifier.fillMaxWidth()){
                            Text("Henüz okumaya başlamadın",color=BookGold,fontSize=15.sp,fontWeight=FontWeight.Bold)
                            Text("Gerçek bir kitap seçtiğinde burada kapak, sayfa ve okuma durumun görünür.",color=BookMuted,fontSize=12.sp)
                            BookKey("Kitap keşfet",Icons.Rounded.AutoStories,Modifier.fillMaxWidth().focusRequester(libraryReturnFocus),contentId="detail_empty_discover"){tab=3;popularShelf=false}
                        }else{
                        val detailTags = remember(currentBook.id, tagRefresh) { HayBookLibrary.tags(ctx, currentBook.id) }
                        val detailPos = remember(currentBook.id, openedRevision) { HayBookLibrary.position(ctx, currentBook.id) }
                        BookPanel(Modifier.fillMaxWidth()) {
                            val hasReadingHistory=remember(currentBook.id,openedRevision){HayBookLibrary.openCount(ctx,currentBook.id)>0||detailPos!=HayBookPosition()}
                            if(showIvoryReading)Text(if(hasReadingHistory)"Şu an okuduğum" else "Kütüphanenden seçki",color=BookGold,fontSize=14.sp,fontWeight=FontWeight.Bold)
                            if(showIvoryReading){
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                                    BookCover(currentBook,Modifier.width(70.dp).height(102.dp))
                                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                        Text(currentBook.title,color=BookGold,fontWeight=FontWeight.Bold,fontSize=15.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
                                        Text(currentBook.author,color=BookInk,fontSize=11.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                                        if(hasReadingHistory&&currentBook.id==chosen&&total>0&&!HayBookLibrary.isAudio(currentBook)){
                                            LinearProgressIndicator(progress={((detailPos.page+1f)/total).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth(),color=BookGold)
                                            Text("Sayfa ${(detailPos.page+1).coerceAtMost(total)} / $total",color=BookMuted,fontSize=10.sp)
                                        }
                                    }
                                }
                            }else{
                                BookCover(currentBook,Modifier.align(Alignment.CenterHorizontally).width(104.dp).height(148.dp))
                                Text(currentBook.title,color=BookGold,fontWeight=FontWeight.Bold,fontSize=17.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
                                Text(currentBook.author,color=BookInk,fontSize=12.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                            }
                            Text(listOf(currentBook.format.uppercase(Locale.ROOT), detailTags.language, detailTags.genre).filter { it.isNotBlank() && it != "Belirtilmemiş" }.joinToString(" • "),color=BookMuted,fontSize=10.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                            if (detailPos.page > 0 && !HayBookLibrary.isAudio(currentBook)) {
                                Text("Kaldığın sayfa: ${detailPos.page + 1}", color = BookGold.copy(alpha = .9f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }
                            BookKey(if(showIvoryReading&&!hasReadingHistory)"Hemen oku" else "Okumaya devam et",Icons.Rounded.PlayCircle,Modifier.fillMaxWidth().focusRequester(libraryReturnFocus),contentId="detail_read"){selectBook(currentBook.id)}
                            BookKey("Kitap ayrıntısı",Icons.Rounded.Info,Modifier.fillMaxWidth(),contentId="detail_info"){showBookInfo(currentBook.id)}
                            BookKey(if(chosen in favorites) "Favoriden çıkar" else "Favoriye ekle",Icons.Rounded.Favorite,Modifier.fillMaxWidth(),chosen in favorites,contentId="detail_favorite"){toggleFavorite()}
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                BookKey("Yer İmi (${marks.size})", Icons.Rounded.Bookmark, Modifier.weight(1f), contentId = "detail_marks") { dialog = "Yer İşaretleri" }
                                BookKey("Not (${notes.size})", Icons.Rounded.EditNote, Modifier.weight(1f), contentId = "detail_notes") { dialog = "Notlar" }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                BookKey("Sesli Oku", Icons.Rounded.Headphones, Modifier.weight(1f), contentId = "detail_audio") { selectBook(currentBook.id); dialog = "Ses" }
                                BookKey("Aktar", Icons.Rounded.Share, Modifier.weight(1f), contentId = "detail_transfer") { dialog = "Cihazlar arası aktarım" }
                            }
                        }
                        }
                        if(showIvoryReading)BookPanel(Modifier.fillMaxWidth()){
                            listOf(3,0,1,4,5,6,7,11).forEach { index ->
                                BookKey(bookTabs[index],bookIcons[index],Modifier.fillMaxWidth(),tab==index,contentId="reference_side_$index"){
                                    if(index==6){savePosition();stopSpeech();examOpen=true}else{tab=index;popularShelf=false}
                                }
                            }
                        }
                    }
                    if(!htmlBook&&drawerOpen&&wide&&bookLayout==HayBookLayout.TERRA)Column(Modifier.width(210.dp).fillMaxHeight().verticalScroll(rememberHayalScrollState("haybook_drawer"))){menu()}
                    if(showIvoryReading&&bookLayout!=HayBookLayout.THEATER)Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberHayalScrollState("haybook_shelf_$tab"))){shelf()}
                }
                if(htmlBook)HtmlModuleDock(Modifier.fillMaxWidth().padding(horizontal=htmlFrameInset,vertical=4.dp).height(39.dp))
                }
            }
            else{
                val readerScroll=rememberHayalScrollState("haybook_reader_${book?.id ?: "none"}")
                Column(Modifier.weight(1f).fillMaxWidth().then(if(controls||audio)Modifier.verticalScroll(readerScroll)else Modifier)){
                    if(controls)Row(Modifier.fillMaxWidth().padding(bottom=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        BookKey("Kütüphanem",Icons.Rounded.ArrowBack,Modifier.weight(1f),contentId="reader_library"){returnToLibrary()}
                        Text(book?.title.orEmpty(),color=BookInk,fontSize=14.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1.7f))
                        BookKey("Tam ekran",Icons.Rounded.Fullscreen,Modifier.weight(1f),contentId="reader_fullscreen"){controls=false;showLibrary=false}
                    }
                    study?.let{activeStudy->
                        val stage=when(activeStudy.phase){HayBookStudyPolicy.Phase.FOCUS->"Odak";HayBookStudyPolicy.Phase.BREAK->"Mola";HayBookStudyPolicy.Phase.FINISHED->"Oturum tamamlandı"}
                        BookKey("$stage • "+ "%02d:%02d".format(studySeconds/60,studySeconds%60),Icons.Rounded.Timer,Modifier.fillMaxWidth(),true,contentId="book_study_status"){dialog="Çalışma oturumu"}
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth().then(if(!controls&&!audio)Modifier.weight(1f)else Modifier)){
                        reader(if(!controls&&!audio)maxHeight.coerceAtLeast(1.dp)else readerHeight)
                    }
                    if(!controls){
                        Row(Modifier.fillMaxWidth().testTag("haybook_immersive_reader_bar"),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
                            if(!audio)BookKey("Önceki",Icons.Rounded.SkipPrevious,Modifier.weight(1f),contentId="immersive_previous"){turn(-1,spread)}
                            if(!audio)Text("${if(total>0)page+1 else 0} / $total",color=BookMuted,fontSize=11.sp,modifier=Modifier.weight(.6f),textAlign=TextAlign.Center)
                            BookKey("Okuma menüsü",Icons.Rounded.FullscreenExit,Modifier.weight(1.3f).focusRequester(readerFocus),contentId="immersive_menu"){controls=true}
                            if(!audio)BookKey("Sonraki",Icons.Rounded.SkipNext,Modifier.weight(1f),contentId="immersive_next"){turn(1,spread)}
                        }
                    }
                }
            }
        }
        if(bookVoice.enabled)Column(Modifier.align(Alignment.TopEnd).width(145.dp).padding(5.dp),horizontalAlignment=Alignment.End){
            BookKey("Mikrofon açık",Icons.Rounded.Mic,Modifier.fillMaxWidth(),true){listenBook()}
            Text(bookVoice.status,color=Color(0xFFBDEDD7),fontSize=10.sp,maxLines=2,modifier=Modifier.background(Color(0xDD15252B)).padding(3.dp))
        }

    }
    if(dialog=="Aile kitap kulübü")HayBookOwnerFamilyPanel{dialog=""}
    else if(dialog.isNotBlank()){
        HayalDialogFocusGuard("haybook_dialog_$dialog")
        AlertDialog(onDismissRequest={if(previewing)stopSpeech();dialog="";textFocus=false},containerColor=visiblePalette.surface,title={Text(dialog,color=BookGold,fontWeight=FontWeight.Bold)},text={
        Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
            when(dialog){
                "Okuma süresi tahmini" -> {
                    val allowed=HayBookReadingPaceStore.allowed(ctx,studyProfile.name)&&!showLibrary&&!audio&&loadedId==chosen
                    if(allowed){
                        Text("İsteğe bağlı tahmin; tek sayfada, ön planda ve seslendirme kapalıyken sayfanın ekranda kaldığı 10–600 saniyelik ardışık geçişlerden hesaplanır. Kitap metni ve içerik dışarı gönderilmez. Her profil ve kitap ayrı tutulur.",color=BookInk,fontSize=12.sp)
                        BookKey(if(paceEnabled)"Tahmin açık" else "Tahmin kapalı",Icons.Rounded.Timer,Modifier.fillMaxWidth(),paceEnabled){
                            if(HayBookReadingPaceStore.setEnabled(ctx,studyProfile.name,!paceEnabled)){
                                paceEnabled=!paceEnabled;paceVisit=null;paceMessage=""
                            }else error="Okuma süresi tercihi kaydedilemedi."
                        }
                        Text("Bu kitapta ölçülen sayfa: ${paceSamples?.size?:0} / ${HayBookReadingPacePolicy.MAX_SAMPLES}",color=BookMuted,fontSize=11.sp)
                        if(paceSamples==null||paceSamples?.isNotEmpty()==true){
                            BookKey("Bu kitabın süre kaydını temizle",Icons.Rounded.Restore,Modifier.fillMaxWidth()){dialog="Okuma süresi verisini temizle"}
                        }
                    }else Text("Önce desteklenen metinli kitabı aç.",color=BookMuted)
                }
                "Okuma süresi verisini temizle" -> {
                    Text("Yalnız bu kitap ve mevcut profilin süre ölçümleri silinir. Okuma konumu, notlar ve diğer kitaplar korunur.",color=BookInk,fontSize=12.sp)
                    BookKey("Bu kitabın süre kaydını temizle",Icons.Rounded.Delete,Modifier.fillMaxWidth()){
                        if(!showLibrary&&loadedId==chosen&&HayBookReadingPaceStore.clear(ctx,studyProfile.name,chosen)){
                            paceSamples=HayBookReadingPaceStore.read(ctx,studyProfile.name,chosen);paceVisit=null;paceMessage="";paceShelfRevision++;dialog=""
                        }else error="Okuma süresi kaydı temizlenemedi."
                    }
                }
                "Çizgi roman görünümü" -> {
                    var draft by remember(chosen,comicView){mutableStateOf(comicView)}
                    if(canComic&&!showLibrary){
                        Text("CBZ • Sayfa sırası ve yakınlaştırma yalnız görünümü değiştirir; yer işaretleri ve okuma konumu aynı kalır.",color=BookInk,fontSize=12.sp)
                        BookKey(if(draft.rtl)"Sağdan sola (manga)" else "Soldan sağa",Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),draft.rtl){draft=draft.copy(rtl=!draft.rtl)}
                        Text("Tam ekranda yatay yön tuşları seçilen okuma yönünü izler; medya önceki/sonraki tuşları ve sayfa numarası değişmez.",color=BookMuted,fontSize=11.sp)
                        BookKey("Yakınlaştır: %${draft.zoom}",Icons.Rounded.Crop,Modifier.fillMaxWidth()){
                            val levels=HayBookComicPolicy.zoomLevels;draft=draft.copy(zoom=levels[(levels.indexOf(draft.zoom)+1)%levels.size])
                        }
                        if(draft.zoom>100){
                            Text("İncelenecek sayfa alanı",color=BookGold,fontSize=13.sp)
                            listOf("Sol","Orta","Sağ").let{labels->
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){labels.forEachIndexed{i,label->BookKey(label,Icons.Rounded.Crop,Modifier.weight(1f),draft.x==i){draft=draft.copy(x=i)}}}
                            }
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf("Üst","Orta","Alt").forEachIndexed{i,label->BookKey(label,Icons.Rounded.Crop,Modifier.weight(1f),draft.y==i){draft=draft.copy(y=i)}}}
                        }
                        BookKey("Sıfırla",Icons.Rounded.Restore,Modifier.fillMaxWidth()){draft=HayBookComicPolicy.View()}
                        BookKey("Uygula",Icons.Rounded.Check,Modifier.fillMaxWidth()){if(applyComicView(draft))dialog="" else error="Çizgi roman görünümü kaydedilemedi."}
                    }else Text("Önce CBZ kitabını açın.",color=BookMuted)
                }
                "PDF içindekiler"->{
                    val selected=book
                    if(selected==null||!canCropPdf||showLibrary||studyProfile!=HayalProfile.MAIN)Text("Önce yerel PDF kitabını açın.",color=BookMuted)
                    else HayBookPdfOutlinePanel(selected,active=foreground&&!busy,isCurrent={
                        foreground&&!busy&&dialog=="PDF içindekiler"&&!showLibrary&&loadedId==selected.id&&chosen==selected.id&&AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN
                    },onPage={target->
                        if(target in 0 until total&&loadedId==selected.id&&chosen==selected.id&&AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN){
                            jump(target);dialog="";controls=true
                        }
                    })
                }
                "PDF metni / yeniden akış"->{
                    HayBookDialogSection {
                    val selected=book
                    if(selected==null||!canCropPdf||showLibrary||studyProfile!=HayalProfile.MAIN){
                        Text("Geçerli PDF sayfasını açın.",color=BookMuted)
                    }else{
                        val anchor=speakPage
                        var previewPage by remember(selected.id,anchor,studyProfile,total){mutableIntStateOf(anchor)}
                        val target=previewPage
                        val scopeReady:()->Boolean={
                            AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN&&HayalSections.enabled(ctx,"book")&&
                                foreground&&!busy&&dialog=="PDF metni / yeniden akış"&&!showLibrary&&
                                loadedId==selected.id&&chosen==selected.id&&speakPage==anchor&&
                                HayBookReaderNavigationPolicy.valid(target,total)&&previewPage==target
                        }
                        HayBookPreviewNavigator(target,total,foreground&&!busy,onNavigate={newPage->
                            if(scopeReady()&&HayBookReaderNavigationPolicy.valid(newPage,total))previewPage=newPage
                        },onResume={if(scopeReady())openSavedLocation(HayBookPosition(target))})
                        key(selected.id,target,studyProfile){
                            HayBookPdfReflowPreview(selected,target,foreground&&!busy,scopeReady)
                        }
                    }
                    BookKey("PDF ayarlarına dön",Icons.Rounded.ArrowBack,Modifier.fillMaxWidth()){dialog="PDF kenarları"}
                    }
                }
                "PDF kenarları" -> {
                    var draft by remember(chosen,pdfCrop){mutableStateOf(pdfCrop)}
                    Text("Yalnız bu PDF'nin görüntü alanı değişir. Dosya, sayfa numarası ve okuma konumu korunur.",color=BookInk,fontSize=12.sp)
                    if(canCropPdf&&!showLibrary){
                        fun cycle(value:Int):Int{val options=HayBookPdfCropPolicy.values;return options[(options.indexOf(value)+1)%options.size]}
                        BookKey("Sağ/sol kenar: %${draft.horizontal}",Icons.Rounded.Crop,Modifier.fillMaxWidth()){draft=draft.copy(horizontal=cycle(draft.horizontal))}
                        BookKey("Üst/alt kenar: %${draft.vertical}",Icons.Rounded.Crop,Modifier.fillMaxWidth()){draft=draft.copy(vertical=cycle(draft.vertical))}
                        BookKey("Kenarları sıfırla",Icons.Rounded.Restore,Modifier.fillMaxWidth()){draft=HayBookPdfCropPolicy.Crop()}
                        BookKey("Uygula",Icons.Rounded.Check,Modifier.fillMaxWidth()){if(applyPdfCrop(draft))dialog="" else error="PDF görünümü kaydedilemedi."}
                        Text("Kırpma her kenara ayrı uygulanır; görünmeyen kısmı geri getirmek için sıfırla.",color=BookMuted,fontSize=11.sp)
                    }else Text("Görüntü tabanlı PDF sayfası açık değil.",color=BookMuted)
                }
                "Okuma profilleri" -> {
                    var revision by remember(chosen){mutableIntStateOf(0)}
                    var profileMessage by remember(chosen){mutableStateOf("")}
                    val saved=remember(chosen,revision){HayBookReadingProfiles.read(ctx,chosen)}
                    val customAllowed=HayBookReadingProfiles.allowed(ctx)&&!showLibrary&&books.any{it.id==chosen}
                    Text("Okuyucunun gerçek yazı, kâğıt, parlaklık, satır ve sayfa düzenini tek seçimle değiştir. Kitabın ve okuma konumun korunur.",color=BookInk,fontSize=12.sp)
                    HayBookReadingProfiles.presets.forEach{(label,style)->
                        BookKey(label,Icons.Rounded.Palette,Modifier.fillMaxWidth(),readingStyle()==style,contentId="reading_preset_$label"){
                            applyReadingStyle(style);profileMessage="$label görünümü uygulandı."
                        }
                    }
                    if(customAllowed){
                        Text("Yalnız ana profil • bu kitaba özel kayıt",color=BookGold,fontWeight=FontWeight.Bold,fontSize=13.sp)
                        BookKey("Şu anki görünümü bu kitaba kaydet",Icons.Rounded.Save,Modifier.fillMaxWidth(),contentId="save_book_style"){
                            if(!showLibrary&&HayBookReadingProfiles.allowed(ctx)&&HayBookReadingProfiles.save(ctx,chosen,readingStyle())){revision++;profileMessage="Bu kitap için görünüm kaydedildi."}else profileMessage="Görünüm kaydedilemedi; mevcut kayıtlar korundu."
                        }
                        if(saved!=null){
                            BookKey("Bu kitabın kayıtlı görünümünü uygula",Icons.Rounded.AutoStories,Modifier.fillMaxWidth(),contentId="apply_book_style"){
                                if(HayBookReadingProfiles.allowed(ctx)&&!showLibrary){HayBookReadingProfiles.read(ctx,chosen)?.let{applyReadingStyle(it);profileMessage="Kayıtlı görünüm uygulandı."}}
                            }
                            BookKey("Bu kitabın görünüm kaydını kaldır",Icons.Rounded.Close,Modifier.fillMaxWidth(),contentId="remove_book_style"){
                                if(HayBookReadingProfiles.allowed(ctx)&&!showLibrary&&HayBookReadingProfiles.remove(ctx,chosen)){revision++;profileMessage="Bu kitabın görünüm kaydı kaldırıldı."}
                            }
                        }
                        Text("Kayıtlı kişisel görünüm otomatik uygulanmaz; burada dilediğin zaman geri çağırabilirsin.",color=BookMuted,fontSize=11.sp)
                    }
                    if(profileMessage.isNotBlank())Text(profileMessage,color=BookGold,fontSize=12.sp)
                }
                "Çalışma oturumu" -> {
                    Text("Okuma ve çalışma süresi ile mola planı. Kitap değişince, kütüphaneye çıkınca veya uygulama arka plana geçince oturum iptal edilir.",color=BookInk,fontSize=12.sp)
                    val current=study
                    if(current!=null){
                        Text(when(current.phase){HayBookStudyPolicy.Phase.FOCUS->"Odak süresi";HayBookStudyPolicy.Phase.BREAK->"Mola süresi";HayBookStudyPolicy.Phase.FINISHED->"Oturum tamamlandı"}+" • %02d:%02d".format(studySeconds/60,studySeconds%60),color=BookGold,fontSize=24.sp,fontWeight=FontWeight.Bold)
                        BookKey("Oturumu bitir",Icons.Rounded.Close,Modifier.fillMaxWidth()){study=null;studySeconds=0;HayBookStudyQuiet.clear(studyToken);dialog=""}
                    } else if(!showLibrary&&!examOpen&&foreground&&chosen.isNotBlank()){
                        Text("Odak süresi",color=BookGold)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){HayBookStudyPolicy.focusMinutes.forEach{m->BookKey("$m dk",Icons.Rounded.Timer,Modifier.weight(1f),studyFocus==m){studyFocus=m}}}
                        Text("Mola süresi",color=BookGold)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){HayBookStudyPolicy.breakMinutes.forEach{m->BookKey("$m dk",Icons.Rounded.Timer,Modifier.weight(1f),studyBreak==m){studyBreak=m}}}
                        BookKey(if(studyQuiet)"HayalOS bildirim kartları gizli"else"HayalOS bildirim kartları normal",Icons.Rounded.Notifications,Modifier.fillMaxWidth(),studyQuiet){studyQuiet=!studyQuiet}
                        Text("İsteğe bağlı gizleme odak süresince HayalOS ekran üstü bildirim kartlarını durdurur, bildirimleri silmez. Android sistem bildirimi ve Rahatsız Etmeyin değişmez.",color=BookMuted,fontSize=11.sp)
                        BookKey("Çalışmaya başla",Icons.Rounded.PlayArrow,Modifier.fillMaxWidth()){
                            if(!showLibrary&&!examOpen&&foreground&&chosen.isNotBlank()&&study==null){
                                study=HayBookStudyPolicy.start(chosen,studyFocus,studyBreak,android.os.SystemClock.elapsedRealtime(),studyQuiet)
                                studySeconds=studyFocus*60L;dialog=""
                            }
                        }
                    }
                }
                "Uyku zamanlayıcısı" -> {
                    Text("Bu okuma oturumunda seçilen süre dolunca sesli kitap ve sesli okuma duraklar. Okuma konumu korunur. Başka kitaba veya kütüphaneye geçince zamanlayıcı iptal olur.",color=BookInk,fontSize=12.sp)
                    if(sleepTimer!=null){
                        Text("Kalan: %02d:%02d".format(sleepSeconds/60,sleepSeconds%60),color=BookGold,fontWeight=FontWeight.Bold,fontSize=20.sp)
                        BookKey("Zamanlayıcıyı kapat",Icons.Rounded.Close,Modifier.fillMaxWidth()){sleepTimer=null;sleepSeconds=0;sleepMessage="Zamanlayıcı kapatıldı."}
                    }
                    if(!showLibrary&&!examOpen&&foreground&&chosen.isNotBlank()){
                        HayBookSleepTimerPolicy.minutes.chunked(3).forEach{group->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){group.forEach{minute->BookKey("$minute dk",Icons.Rounded.Timer,Modifier.weight(1f)){startBookSleepTimer(minute)}}}}
                    }
                    if(sleepMessage.isNotBlank())Text(sleepMessage,color=BookMuted,fontSize=12.sp)
                }
                "Kitap ayrıntısı" -> {
                    HayBookDialogSection {
                    val entry=books.firstOrNull{it.id==bookInfoId}
                    if(entry==null) Text("Kitap artık kütüphanede bulunmuyor.",color=BookMuted)
                    else {
                        val info=remember(entry.id,tagRefresh){HayBookLibrary.tags(ctx,entry.id)}
                        val bib=remember(entry,tagRefresh,studyProfile){HayBookBibliographicStore.read(ctx,entry)}
                        val saved=remember(entry.id,openedRevision){HayBookLibrary.position(ctx,entry.id)}
                        val readBefore=remember(entry.id,openedRevision){HayBookLibrary.openCount(ctx,entry.id)>0||saved!=HayBookPosition()}
                        val markCount=remember(entry.id,openedRevision){HayBookLibrary.marks(ctx,entry.id).size}
                        val noteCount=remember(entry.id,openedRevision){HayBookLibrary.notes(ctx,entry.id).size}
                        val fileAvailable=remember(entry.id,entry.file){File(entry.file).isFile}
                        val isAudioBook=HayBookLibrary.isAudio(entry)
                        val knownPages=if(loadedId==entry.id&&!isAudioBook)total else 0
                        BookPanel(Modifier.fillMaxWidth()){
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
                                BookCover(entry,Modifier.width(86.dp).height(124.dp))
                                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)){
                                    Text(entry.title,color=BookGold,fontWeight=FontWeight.Bold,fontSize=18.sp,maxLines=4,overflow=TextOverflow.Ellipsis)
                                    Text(entry.author.ifBlank{"Yazar belirtilmemiş"},color=BookInk,fontSize=13.sp)
                                    Text(entry.format.uppercase(Locale.ROOT)+" • "+info.language,color=BookMuted,fontSize=11.sp)
                                    Text(info.genre+" • "+info.age,color=BookMuted,fontSize=11.sp)
                                    bib?.let{meta->
                                        if(meta.publisher.isNotBlank())Text(meta.publisher,color=BookMuted,fontSize=11.sp)
                                        if(meta.series.isNotBlank())Text(meta.series+if(meta.volume.isNotBlank())" · #"+meta.volume else "",color=BookMuted,fontSize=11.sp)
                                        if(meta.year.isNotBlank())Text("Yayın yılı "+meta.year,color=BookMuted,fontSize=11.sp)
                                        if(meta.isbn.isNotBlank())Text("ISBN "+meta.isbn,color=BookMuted,fontSize=11.sp)
                                    }
                                }
                            }
                            if(!bib?.description.isNullOrBlank())Text(bib?.description.orEmpty(),color=BookInk,fontSize=12.sp)
                            if(HayBookBibliographicStore.allowed(ctx)&&!bib?.labels.isNullOrEmpty())Text("Etiketler: "+bib?.labels.orEmpty().joinToString(" · "),color=BookMuted,fontSize=11.sp)
                            if(!fileAvailable)Text("Kitap dosyası bulunamadı. Kitaplık denetiminden kontrol edebilirsin.",color=BookGold,fontSize=12.sp)
                            else Text("Cihazdaki kitap • "+String.format(Locale("tr","TR"),"%.1f MiB",File(entry.file).length()/1048576.0),color=BookMuted,fontSize=11.sp)
                        }
                        BookPanel(Modifier.fillMaxWidth()){
                            Text("Okuma durumun",color=BookGold,fontSize=14.sp,fontWeight=FontWeight.Bold)
                            if(!readBefore)Text("Henüz açılmadı.",color=BookInk,fontSize=12.sp)
                            else if(isAudioBook) Text("Kaldığın süre: "+(saved.audio.coerceAtLeast(0)/60000)+" dk "+(saved.audio.coerceAtLeast(0)/1000%60)+" sn",color=BookInk,fontSize=12.sp)
                            else {
                                val position=(saved.page.toLong().coerceAtLeast(0)+1).coerceAtMost(Int.MAX_VALUE.toLong())
                                Text(if(knownPages>0)"Sayfa ${position.coerceAtMost(knownPages.toLong())} / $knownPages" else "Kaldığın sayfa $position • Toplam sayfa henüz doğrulanmadı",color=BookInk,fontSize=12.sp)
                                if(knownPages>0)LinearProgressIndicator(progress={(position.toFloat()/knownPages).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth(),color=BookGold)
                                // The detail card uses the same opt-in samples as the live reader, never the old unscoped history.
                                val etaText=remember(entry.id,saved.page,knownPages,openedRevision,studyProfile,paceEnabled,paceSamples){
                                    if(knownPages>0&&paceEnabled&&HayBookReadingPaceStore.enabled(ctx,studyProfile.name)){
                                        HayBookReadingPaceStore.read(ctx,studyProfile.name,entry.id)?.let{samples->
                                            HayBookReadingPacePolicy.formatEtaTurkish(HayBookReadingPacePolicy.remainingMinutes(saved.page,knownPages,samples))
                                        }
                                    }else null
                                }
                                if(etaText!=null&&HayBookReadingPaceStore.enabled(ctx,studyProfile.name))
                                    Text("Tahmini kalan süre (ölçülen okuma hızına göre): $etaText",color=BookMuted,fontSize=11.sp,modifier=Modifier.testTag("haybook-detail-reading-pace"))
                            }
                            Text("Yer işareti: $markCount • Not: $noteCount",color=BookMuted,fontSize=12.sp)
                        }
                        if(fileAvailable)BookKey(if(readBefore)"Okumaya devam et" else "Hemen oku",Icons.Rounded.PlayCircle,Modifier.fillMaxWidth(),contentId="book_info_read"){
                            if(HayBookLibrary.books(ctx).any{it.id==entry.id&&it.file==entry.file}&&File(entry.file).isFile){dialog="";selectBook(entry.id)}
                            else {dialog="";error="Kitap dosyası artık erişilebilir değil."}
                        }
                        BookKey(if(entry.id in favorites)"Favoriden çıkar" else "Favoriye ekle",Icons.Rounded.Favorite,Modifier.fillMaxWidth(),entry.id in favorites,contentId="book_info_favorite"){
                            if(HayBookLibrary.books(ctx).any{it.id==entry.id&&it.file==entry.file}){
                                val latest=HayBookLibrary.favorites(ctx)
                                favorites=if(entry.id in latest)latest-entry.id else latest+entry.id
                                HayBookLibrary.favorites(ctx,favorites)
                            }
                        }
                        HayBookEditionEditor(ctx,entry,books,studyProfile){version->
                            dialog="";selectBook(version.id)
                        }
                        if(coverAllowed)BookKey("Kapak tasarla",Icons.Rounded.Edit,Modifier.fillMaxWidth(),contentId="book_info_cover"){showCoverEditor(entry)}
                        BookKey("Kitap bilgilerini düzenle",Icons.Rounded.Edit,Modifier.fillMaxWidth(),contentId="book_info_edit"){
                            if(HayBookLibrary.books(ctx).any{it.id==entry.id&&it.file==entry.file})showBookMetadata(entry.id)
                        }
                    }
                    }
                }
                "Kitap kapağı" -> {
                    HayBookDialogSection {
                    val entry=coverTarget
                    if(!coverAllowed||entry==null)Text("Kapağı düzenlemek için ana profilde kitabı yeniden seç.",color=BookMuted)
                    else {
                        val preview=remember(entry,coverSource,coverStyle){HayBookCustomCover.render(coverSource,entry,coverStyle)}
                        BookPanel(Modifier.fillMaxWidth()){
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
                                Column(horizontalAlignment=Alignment.CenterHorizontally){
                                    Text("Önceki",color=BookMuted,fontSize=10.sp)
                                    BookCover(entry,Modifier.width(80.dp).height(120.dp))
                                }
                                Column(horizontalAlignment=Alignment.CenterHorizontally){
                                    Text("Önizleme",color=BookGold,fontSize=10.sp)
                                    Image(preview.asImageBitmap(),contentDescription="Yeni kapak önizlemesi",modifier=Modifier.width(96.dp).height(144.dp).clip(RoundedCornerShape(6.dp)),contentScale=ContentScale.Fit)
                                }
                            }
                            Text("Kapağın yalnız bu cihazdaki görünümü değişir; kitap dosyası, kimliği ve asıl kapağı korunur.",color=BookMuted,fontSize=11.sp)
                        }
                        BookKey("Kendi görselini seç",Icons.Rounded.FolderOpen,Modifier.fillMaxWidth()){
                            if(!busy&&coverPickTicket==null&&HayBookCustomCover.allowed(ctx)){
                                coverPickTicket=entry.id to coverEpoch
                                coverPicker.launch(arrayOf("image/jpeg","image/png","image/webp"))
                            }
                        }
                        if(coverSource!=null)BookKey("Görseli taslaktan çıkar",Icons.Rounded.Close,Modifier.fillMaxWidth()){if(!busy)coverSource=null}
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                            HayBookCoverFit.entries.forEach{fit->BookKey(fit.label,Icons.Rounded.AspectRatio,Modifier.weight(1f),coverStyle.fit==fit){if(!busy)coverStyle=coverStyle.copy(fit=fit)}}
                        }
                        Text("Arka plan",color=BookGold,fontWeight=FontWeight.Bold,fontSize=13.sp)
                        HayBookCoverPalette.entries.chunked(3).forEach{choices->
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                choices.forEach{palette->BookKey(palette.label,Icons.Rounded.Palette,Modifier.weight(1f),coverStyle.palette==palette){if(!busy)coverStyle=coverStyle.copy(palette=palette)}}
                            }
                        }
                        BookKey(if(coverSource==null||coverStyle.title)"Başlık açık" else "Başlık kapalı",Icons.Rounded.TextFields,Modifier.fillMaxWidth(),coverSource==null||coverStyle.title){if(!busy&&coverSource!=null)coverStyle=coverStyle.copy(title=!coverStyle.title)}
                        BookKey(if(busy)"İşlem sürüyor…" else "Kapağı kaydet",Icons.Rounded.Save,Modifier.fillMaxWidth(),contentId="save_custom_cover"){
                            if(!busy&&dialog=="Kitap kapağı"&&HayBookCustomCover.allowed(ctx)&&coverTarget==entry){
                                val epoch=coverEpoch;busy=true
                                scope.launch{
                                    try{withContext(Dispatchers.IO){HayBookLibrary.saveCustomCover(ctx,entry,preview)};books=HayBookLibrary.books(ctx)
                                        if(dialog=="Kitap kapağı"&&coverEpoch==epoch&&HayBookCustomCover.allowed(ctx))showBookInfo(entry.id)
                                    }catch(c:CancellationException){throw c}catch(e:Exception){if(dialog=="Kitap kapağı"&&coverEpoch==epoch)coverStatus=e.message.orEmpty().ifBlank{"Kapak kaydedilemedi."}}
                                    finally{busy=false}
                                }
                            }
                        }
                        if(HayBookLibrary.hasOriginalCover(ctx,entry.id))BookKey("Asıl kapağa dön",Icons.Rounded.Refresh,Modifier.fillMaxWidth(),contentId="restore_original_cover"){
                            if(!busy&&dialog=="Kitap kapağı"&&HayBookCustomCover.allowed(ctx)&&coverTarget==entry){
                                val epoch=coverEpoch;busy=true
                                scope.launch{
                                    try{withContext(Dispatchers.IO){HayBookLibrary.restoreOriginalCover(ctx,entry)};books=HayBookLibrary.books(ctx)
                                        if(dialog=="Kitap kapağı"&&coverEpoch==epoch&&HayBookCustomCover.allowed(ctx))showBookInfo(entry.id)
                                    }catch(c:CancellationException){throw c}catch(e:Exception){if(dialog=="Kitap kapağı"&&coverEpoch==epoch)coverStatus=e.message.orEmpty().ifBlank{"Asıl kapak geri yüklenemedi."}}
                                    finally{busy=false}
                                }
                            }
                        }
                        if(coverStatus.isNotBlank())Text(coverStatus,color=BookGold,fontSize=12.sp)
                    }
                    }
                }
                "Kelime defteri" -> {
                    if(wordbookAllowed) HayBookWordbookContent(ctx,
                        if(!showLibrary && currentBookLocationReady() && !audio && wordbookSource == (chosen to speakPage)) wordbookCandidates else emptyList())
                    else Text("Kelime defteri yalnız ana profile özeldir.",color=BookMuted)
                }
                "Cihazlar arası aktarım"->{Text("Kitabı, okuma konumunu, yer işaretlerini ve notlarını tek .haybook dosyasına kaydet. USB, yerel paylaşım veya kendi bulut depolamana aktar; telefondaki HayBook uygulamasında içe aktar. Otomatik senkronizasyon değildir.",color=BookInk,fontSize=13.sp);BookKey("Aktarım dosyasını kaydet",Icons.Rounded.Save,Modifier.fillMaxWidth()){if(book!=null&&!busy){stopSpeech();savePosition();transferId=book.id;dialog="";transferExport.launch("kitap-"+book.id.take(12)+".haybook")}};BookKey("HayBook aktarımını aç",Icons.Rounded.FolderOpen,Modifier.fillMaxWidth()){dialog="";transferImport.launch(arrayOf("*/*"))};Text("Yalnızca kişisel kullanım ve aktarma hakkın olan kitapları taşı. Dosya notlarını da içerir.",color=BookMuted,fontSize=11.sp)
                    if(book!=null&&HayBookLibrary.progressTransferAllowed(ctx)&&!HayBookLibrary.isAudio(book))
                        BookKey("Aynı kitabın ilerlemesini eşleştir",Icons.Rounded.Share,Modifier.fillMaxWidth(),contentId="book_progress_transfer"){
                            if(!busy&&progressWritingId==null){stopSpeech();savePosition();if(!showLibrary)returnToLibrary();progressTargetId=book.id;dialog="İlerleme aktarımı"}
                        }
                }
                "İlerleme aktarımı"->{
                    val target=books.singleOrNull{it.id==progressTargetId}
                    if(target==null||!HayBookLibrary.progressTransferAllowed(ctx)||HayBookLibrary.isAudio(target)){
                        Text("Aynı metin kitabını ana profilde seç.",color=BookMuted)
                    }else key(target.id,studyProfile){
                        var protectedExchange by remember(target.id){mutableStateOf(false)}
                        val stillCurrent:()->Boolean={
                            foreground&&dialog=="İlerleme aktarımı"&&progressTargetId==target.id&&
                                HayBookLibrary.progressTransferAllowed(ctx)
                        }
                        val beginApply:()->Boolean={
                            if(progressWritingId==null&&HayBookLibrary.progressTransferAllowed(ctx)){
                                savePosition();progressWritingId=target.id;true
                            }else false
                        }
                        val finishApply:()->Unit={
                            if(progressWritingId==target.id){
                                if(chosen==target.id&&loadedId==chosen&&HayBookLibrary.progressTransferAllowed(ctx)){
                                    val received=HayBookLibrary.position(ctx,target.id)
                                    speakPage=received.page.coerceIn(0,(total-1).coerceAtLeast(0))
                                    page=spreadStart(speakPage);offset=received.offset.coerceIn(0,textPages.getOrNull(speakPage)?.length?:0)
                                    speakEnd=offset;audioMs=received.audio
                                    marks=HayBookLibrary.marks(ctx,target.id);notes=HayBookLibrary.notes(ctx,target.id)
                                }
                                progressWritingId=null;openedRevision++;paceShelfRevision++
                            }
                        }
                        BookKey(if(protectedExchange)"Standart aktarıma dön"else"Şifreli aktarım",Icons.Rounded.Share,Modifier.fillMaxWidth(),protectedExchange,contentId="protected_progress_mode"){
                            if(progressWritingId==null)protectedExchange=!protectedExchange
                        }
                        if(protectedExchange)HayBookProtectedProgressPanel(target,stillCurrent,beginApply,finishApply)
                        else HayBookProgressTransferPanel(target,stillCurrent,beginApply,finishApply)
                    }
                    BookKey("Aktarım seçeneklerine dön",Icons.Rounded.ArrowBack,Modifier.fillMaxWidth()){dialog="Cihazlar arası aktarım"}
                }
                "Kitaplık görünümü"->{
                    HayBookDialogSection {
                    if(studyProfile!=HayalProfile.MAIN)Text("Bu ayar ana profile özeldir.",color=BookMuted)
                    else{
                        var draftStyle by remember(bookThemeId,shelfStyle){mutableStateOf(shelfStyle)}
                        var draftLayout by remember(bookThemeId,shelfLayoutPrefs){mutableStateOf(shelfLayoutPrefs?:HayBookShelfLayoutPrefs())}
                        val palette=LocalHayBookPalette.current
                        Text("Bu temadaki raf yüzeyi ve derinliği. Kart konumu, kumanda odak sırası ve içerik değişmez.",color=BookMuted,fontSize=12.sp)
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(draftStyle.surface(palette)).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                            Text(draftStyle.label,color=BookInk,fontWeight=FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                repeat(3){Box(Modifier.weight(1f).height(70.dp).clip(RoundedCornerShape(5.dp)).background(palette.panel).border(1.dp,palette.edge,RoundedCornerShape(5.dp)))}
                            }
                            Box(Modifier.fillMaxWidth().height(if(draftStyle==HayBookShelfStyle.THEME)4.dp else draftStyle.edgeDp.dp).background(draftStyle.ledge(palette)))
                        }
                        HayBookShelfStyle.entries.forEach{style->BookKey(style.label,Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),draftStyle==style){draftStyle=style}}
                        Text("Raf düzeni ve kart ölçüleri",color=BookGold,fontWeight=FontWeight.Bold)
                        if(shelfLayoutPrefs==null)Text("Özel düzen okunamadı; mevcut kayıt korunur.",color=BookMuted)
                        else{
                            BookKey("Kart genişliği: %"+draftLayout.width,Icons.Rounded.Tune,Modifier.fillMaxWidth()){
                                val options=listOf(85,100,115);draftLayout=draftLayout.copy(width=options[(options.indexOf(draftLayout.width)+1)%options.size])
                            }
                            BookKey("Raf yüksekliği: %"+draftLayout.height,Icons.Rounded.Tune,Modifier.fillMaxWidth()){
                                val options=listOf(85,100,115);draftLayout=draftLayout.copy(height=options[(options.indexOf(draftLayout.height)+1)%options.size])
                            }
                            val labels=mapOf("favorites" to "Favoriler","suggested" to "Öneriler","children" to "Çocuk ve masal","heritage" to "Dinî ve tarihî")
                            draftLayout.order.forEachIndexed{index,id->
                                val shown=when(id){"favorites"->draftLayout.favorites;"suggested"->draftLayout.suggested;"children"->draftLayout.children;else->draftLayout.heritage}
                                BookKey(labels[id].orEmpty()+if(shown)" • Görünür"else" • Gizli",Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),shown){
                                    draftLayout=when(id){"favorites"->draftLayout.copy(favorites=!shown);"suggested"->draftLayout.copy(suggested=!shown);"children"->draftLayout.copy(children=!shown);else->draftLayout.copy(heritage=!shown)}
                                }
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                    if(index>0)BookKey("Yukarı",Icons.Rounded.KeyboardArrowUp,Modifier.weight(1f),contentId="book_shelf_up_"+id){draftLayout=draftLayout.move(id,-1)}
                                    if(index<draftLayout.order.lastIndex)BookKey("Aşağı",Icons.Rounded.KeyboardArrowDown,Modifier.weight(1f),contentId="book_shelf_down_"+id){draftLayout=draftLayout.move(id,1)}
                                }
                            }
                            HayBookIndividualShelfEditor(draftLayout){draftLayout=it}
                            Text("Devam edilen ve temel kitaplık rafları her zaman kalır; gizlenen rafın ayrı sekmesi erişilebilirdir.",color=BookMuted,fontSize=11.sp)
                            BookKey("Düzeni varsayılana döndür",Icons.Rounded.Refresh,Modifier.fillMaxWidth()){draftLayout=HayBookShelfLayoutPrefs()}
                            BookKey("Raf düzenini kaydet",Icons.Rounded.Check,Modifier.fillMaxWidth()){
                                val before=shelfLayoutPrefs
                                if(before!=null&&HayBookShelfLayoutPrefsStore.save(ctx,bookThemeId,before,draftLayout))shelfLayoutPrefs=draftLayout
                                else error="Raf düzeni değişti veya kaydedilemedi."
                            }
                        }
                        BookKey("Yüzeyi bu temaya uygula",Icons.Rounded.Check,Modifier.fillMaxWidth()){
                            if(HayBookShelfStyleStore.save(ctx,bookThemeId,draftStyle)){shelfStyle=draftStyle;dialog=""}
                            else error="Raf görünümü kaydedilemedi."
                        }
                        BookKey("Vazgeç",Icons.Rounded.Close,Modifier.fillMaxWidth()){dialog=""}
                    }
                    }
                }
                "Öğrenme panosu" -> HayBookLearningDashboard(ctx)
                "Kitaplık denetimi" -> {
                    var report by remember { mutableStateOf<HayBookAuditReport?>(null) }
                    var running by remember { mutableStateOf(false) }
                    var auditError by remember { mutableStateOf("") }
                    val auditScope = rememberCoroutineScope()
                    Text("Eksik ve okunamayan dosyaları, kapak ve bilgi sorunlarını, aynı boyuttaki kitapların gerçek dosya eşitliğini denetle. Hiçbir kitap veya not silinmez.", color=BookInk, fontSize=12.sp)
                    BookKey(if(running) "Denetim sürüyor…" else "Yerel denetimi başlat", Icons.Rounded.Search, Modifier.fillMaxWidth()) {
                        if(!running) {
                            running=true; report=null; auditError=""
                            auditScope.launch {
                                try {
                                    val records=withContext(Dispatchers.IO){HayBookLibrary.recordsForAudit(ctx)}
                                    report=HayBookLibraryAudit.scan(records,File(ctx.filesDir,"haybook"))
                                } catch(c:CancellationException){throw c}
                                catch(_:Exception){auditError="Kitaplık verisi okunamadı; kayıtlar değiştirilmedi."}
                                finally{running=false}
                            }
                        }
                    }
                    if(running) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if(auditError.isNotBlank()) Text(auditError,color=BookInk,fontSize=12.sp)
                    report?.let { result ->
                        Text("${result.checked} / ${result.records} kayıt • ${result.hashChecked} dosya özeti • ${result.findings.size} bulgu",color=BookGold,fontSize=13.sp,fontWeight=FontWeight.Bold)
                        if(result.hashSkipped>0 || result.checked<result.records) Text("Denetim sınırlı: ${result.hashSkipped} aday dosya özetlenemedi; büyük/erişilemeyen kitaplar veya okuma bütçesi nedeniyle tüm eşitlikler doğrulanmadı.",color=BookMuted,fontSize=11.sp)
                        if(result.findings.isEmpty()) Text("Denetlenen kayıtlarda sorun bulunmadı.",color=BookInk,fontSize=12.sp)
                        result.findings.take(100).forEach { issue ->
                            BookPanel(Modifier.fillMaxWidth()) {
                                Text(issue.kind.label+" • "+issue.title,color=BookGold,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis)
                                Text(issue.detail,color=BookMuted,fontSize=11.sp)
                            }
                        }
                        if(result.findings.size>100) Text("İlk 100 bulgu gösteriliyor; diğer kayıtlar silinmedi.",color=BookMuted,fontSize=11.sp)
                    }
                }
                "Kitap ekle"->{Text("Birden fazla dosya seçebilir, doğrudan HTTPS kitap bağlantısı yapıştırabilir veya telefondan HayBook aktarımı açabilirsin.",color=BookInk,fontSize=12.sp);BookKey("Kitaplık denetimi",Icons.Rounded.Info,Modifier.fillMaxWidth()){dialog="Kitaplık denetimi"};BookKey("Dosya / çoklu seçim",Icons.Rounded.FolderOpen,Modifier.fillMaxWidth()){dialog="";importFile()};HayalGatedTextField(importAddress,{importAddress=it.take(2048)},label={Text("Doğrudan kitap dosyası HTTPS adresi")},modifier=Modifier.fillMaxWidth());BookKey("Bağlantıdan indir",Icons.Rounded.Download,Modifier.fillMaxWidth()){importLink()};BookKey("HayBook aktarımı aç",Icons.Rounded.PhoneAndroid,Modifier.fillMaxWidth()){dialog="";transferImport.launch(arrayOf("*/*"))}}
                "Metni çıkar"->{Text("PDF içindeki yazılar doğrudan çıkarılır; taranmış ve görsel sayfalarda Latin alfabesi OCR kullanılır. İşlem cihazda yapılır. Orijinal dosya korunur, okunamayan sayfalar işaretlenir. OCR her yazı dilini desteklemez ve hata yapabilir.",color=BookInk,fontSize=12.sp);if(canCropPdf&&!showLibrary&&studyProfile==HayalProfile.MAIN)BookKey("Bu PDF sayfasını yeniden akışta oku",Icons.Rounded.TextFields,Modifier.fillMaxWidth()){stopSpeech();dialog="PDF metni / yeniden akış"};BookKey("Okunabilir kitap oluştur",Icons.Rounded.TextFields,Modifier.fillMaxWidth()){extractReadableBook()}}
                "Türkçeye çevir"->{
                    Text("Hazır Türkçe baskı bulunamazsa seçtiğin sayfalar cihazda çevrilir. Orijinal dosya korunur. Taranmış PDF için önce Metni çıkar.",color=BookInk,fontSize=12.sp)
                    Text("Kaynak dil: "+Locale.forLanguageTag(translationSource.ifBlank{language}).getDisplayLanguage(Locale("tr","TR"))+" • "+textPages.size+" metin sayfası",color=BookGold,fontSize=12.sp)
                    if(studyProfile==HayalProfile.MAIN&&loadedId==chosen&&textPages.getOrNull(speakPage)?.isNotBlank()==true){
                        BookKey("Çift dilli sayfa önizlemesi",Icons.Rounded.Translate,Modifier.fillMaxWidth(),contentId="bilingual_preview"){dialog="Çift dilli okuma"}
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        BookKey("Bu sayfa",Icons.Rounded.MenuBook,Modifier.weight(1f)){translateBook(speakPage,speakPage)}
                        BookKey("Sonraki 5 sayfa",Icons.Rounded.MenuBook,Modifier.weight(1f)){translateBook(speakPage,(speakPage+4).coerceAtMost((textPages.size-1).coerceAtLeast(0)))}
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        HayalGatedTextField(translateFirst,{translateFirst=it.filter(Char::isDigit).take(6)},label={Text("İlk sayfa")},modifier=Modifier.weight(1f),singleLine=true)
                        HayalGatedTextField(translateLast,{translateLast=it.filter(Char::isDigit).take(6)},label={Text("Son sayfa")},modifier=Modifier.weight(1f),singleLine=true)
                    }
                    BookKey("Sayfa aralığını Türkçeye çevir",Icons.Rounded.Translate,Modifier.fillMaxWidth()){
                        val first=translateFirst.toIntOrNull();val last=translateLast.toIntOrNull()
                        if(first==null||last==null||first<1||last<first||last>textPages.size)error="1 ile "+textPages.size+" arasında geçerli sayfa aralığı seç." else translateBook(first-1,last-1)
                    }
                    BookKey("Kitabın tamamını Türkçeye çevir",Icons.Rounded.Translate,Modifier.fillMaxWidth()){translateBook()}
                    BookKey("Kaynak dili seç",Icons.Rounded.Language,Modifier.fillMaxWidth()){if(translationReady())dialog="Çeviri dili"}
                    BookKey("Dil paketleri",Icons.Rounded.Download,Modifier.fillMaxWidth()){dialog="Dil paketleri"}
                }
                "Dil paketleri"->{
                    Text("Çeviri paketleri yaklaşık 30 MB/dil. Wi-Fi üzerinden cihaz içine indirilir, siteye yönlendirme yapılmaz. Tüm diller 1 GB üzerinde yer kaplayabilir.",color=BookInk,fontSize=12.sp)
                    BookKey("Türkçe ve yaygın dilleri indir",Icons.Rounded.Download,Modifier.fillMaxWidth()){prepareTranslationModels(false)}
                    BookKey("Desteklenen tüm dilleri indir",Icons.Rounded.Download,Modifier.fillMaxWidth()){prepareTranslationModels(true)}
                }
                "Çift dilli okuma"->{
                    HayBookDialogSection {
                    if(studyProfile!=HayalProfile.MAIN||showLibrary||loadedId!=chosen||textPages.isEmpty()){
                        Text("Geçerli metin sayfası bulunamadı.",color=BookMuted)
                    }else{
                        val selectedId=chosen
                        val anchor=speakPage
                        var previewPage by remember(selectedId,anchor,studyProfile,textPages.size){mutableIntStateOf(anchor)}
                        val target=previewPage
                        val original=textPages.getOrNull(target)
                        val scopeReady:()->Boolean={
                            AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN&&HayalSections.enabled(ctx,"book")&&
                                foreground&&!busy&&!showLibrary&&dialog=="Çift dilli okuma"&&
                                chosen==selectedId&&loadedId==selectedId&&speakPage==anchor&&previewPage==target&&
                                HayBookReaderNavigationPolicy.valid(target,textPages.size)&&textPages.getOrNull(target)==original
                        }
                        HayBookPreviewNavigator(target,textPages.size,foreground&&!busy,onNavigate={newPage->
                            if(scopeReady()&&HayBookReaderNavigationPolicy.valid(newPage,textPages.size))previewPage=newPage
                        },onResume={if(scopeReady())openSavedLocation(HayBookPosition(target))})
                        if(original.isNullOrBlank())Text("Önizleme sayfasında okunabilir metin yok.",color=BookMuted)
                        else key(selectedId,target,studyProfile){
                            HayBookBilingualPreview(
                                source=translationSource.ifBlank{language},original=original,pageNumber=target+1,active=foreground&&!busy,
                                isCurrent=scopeReady,
                                ready={if(busy)false else translationReady()},
                                onStart={stopSpeech()}
                            )
                        }
                    }
                    BookKey("Çeviri seçeneklerine dön",Icons.Rounded.ArrowBack,Modifier.fillMaxWidth()){dialog="Türkçeye çevir"}
                    }
                }
                "Çeviri dili"->{
                    var languages by remember { mutableStateOf(emptyList<String>()) }
                    LaunchedEffect(Unit) {
                        try { languages = HayBookTranslation.languages(ctx) }
                        catch (e: CancellationException) { throw e }
                        catch (e: Exception) { error = e.message.orEmpty(); dialog = "" }
                    }
                    languages.sortedBy{Locale.forLanguageTag(it).getDisplayLanguage(Locale("tr","TR"))}.forEach{code->BookKey(Locale.forLanguageTag(code).getDisplayLanguage(Locale("tr","TR")),Icons.Rounded.Language,Modifier.fillMaxWidth(),translationSource==code){translationSource=code;dialog="Türkçeye çevir"}}}
                "Kitap ara"->{BookKey("Yazar koleksiyonları",Icons.Rounded.Person,Modifier.fillMaxWidth()){dialog="Yazar koleksiyonları"};HayalGatedTextField(query,{query=it.take(100)},singleLine=true,label={Text("Kitap veya yazar")},modifier=Modifier.fillMaxWidth());BookKey("Ara",Icons.Rounded.Search,Modifier.fillMaxWidth()){dialog=""};BookKey("Aramayı temizle",Icons.Rounded.Close,Modifier.fillMaxWidth()){query="";dialog=""}}
                "Kitap filtreleri"->{if(studyProfile==HayalProfile.MAIN)BookKey("Kitaplık görünümü",Icons.Rounded.AutoStories,Modifier.fillMaxWidth()){dialog="Kitaplık görünümü"};BookKey("Akıllı koleksiyon",Icons.Rounded.MenuBook,Modifier.fillMaxWidth()){dialog="Akıllı koleksiyon"};BookKey("Yazar koleksiyonları",Icons.Rounded.Person,Modifier.fillMaxWidth()){dialog="Yazar koleksiyonları"};if(HayBookBibliographicStore.allowed(ctx))BookKey("Seri koleksiyonları",Icons.Rounded.AutoStories,Modifier.fillMaxWidth()){dialog="Seri koleksiyonları"};Text("Yaş grubu",color=BookGold);(listOf("Tümü")+hayBookAges).forEach{v->BookKey(v,Icons.Rounded.Person,Modifier.fillMaxWidth(),ageFilter==v){ageFilter=v}};Text("Dil",color=BookGold);(listOf("Tümü")+hayBookLanguages).forEach{v->BookKey(v,Icons.Rounded.Language,Modifier.fillMaxWidth(),languageFilter==v){languageFilter=v}};Text("Tür",color=BookGold);(listOf("Tümü")+hayBookGenres+catalog.map{it.category}+"Hikâye").distinct().forEach{v->BookKey(v,Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),genreFilter==v){genreFilter=v}}}
                "Akıllı koleksiyon"->{
                    HayBookDialogSection {
                    val entries=remember(books,openedRevision,tagRefresh,favorites,studyProfile){
                        books.map{record->HayBookSmartCollections.Entry(
                            record,HayBookLibrary.openCount(ctx,record.id)>0||HayBookLibrary.position(ctx,record.id)!=HayBookPosition(),
                            record.id in favorites,HayBookLibrary.tags(ctx,record),HayBookLibrary.openedAt(ctx,record.id),HayBookBibliographicStore.read(ctx,record)?:HayBookBibliographic())}
                    }
                    var format by remember(studyProfile){mutableStateOf<String?>(null)}
                    var status by remember(studyProfile){mutableStateOf(HayBookSmartCollections.Status.ALL)}
                    var genre by remember(studyProfile){mutableStateOf<String?>(null)}
                    var language by remember(studyProfile){mutableStateOf<String?>(null)}
                    var favoriteOnly by remember(studyProfile){mutableStateOf(false)}
                    var age by remember(studyProfile){mutableStateOf<String?>(null)}
                    var smartQuery by remember(studyProfile){mutableStateOf("")}
                    var label by remember(studyProfile){mutableStateOf<String?>(null)}
                    var sort by remember(studyProfile){mutableStateOf(HayBookSmartCollections.Sort.TITLE)}
                    val ownerCollections=HayBookSavedCollections.allowed(ctx)
                    var savedRules by remember(ownerCollections){mutableStateOf(HayBookSavedCollections.read(ctx))}
                    var ruleName by remember(ownerCollections){mutableStateOf("")}
                    var pendingDelete by remember(ownerCollections){mutableStateOf<String?>(null)}
                    var editingRule by remember(ownerCollections){mutableStateOf<HayBookSavedCollections.Rule?>(null)}
                    var ruleFeedback by remember(ownerCollections){mutableStateOf("")}
                    var facet by remember(studyProfile){mutableStateOf("")}
                    var facetPage by remember(facet){mutableIntStateOf(0)}
                    var resultPage by remember(format,status,genre,language,favoriteOnly,age,smartQuery,sort,label,studyProfile){mutableIntStateOf(0)}
                    val matching=remember(entries,format,status,genre,language,favoriteOnly,age,smartQuery,sort,label,ownerCollections){HayBookSmartCollections.filter(entries,format,status,genre,language,favoriteOnly,age,smartQuery,sort,label.takeIf{ownerCollections})}
                    BookPanel(Modifier.fillMaxWidth().testTag("haybook-smart-collections")){
                        Text("YEREL AKILLI KOLEKSİYON",color=BookGold,fontWeight=FontWeight.Bold)
                        Text("Seçimler birlikte uygulanır. Açılmış olmak kitabın tamamlandığı anlamına gelmez; filtreler bu pencereye özeldir; ana profil isterse kuralları yerel olarak kaydedebilir.",color=BookMuted,fontSize=11.sp)
                        Text("${matching.size}/${entries.size} kitap",color=BookInk)
                    }
                    HayalGatedTextField(smartQuery,{smartQuery=it.take(100)},singleLine=true,label={Text("Kitap, yazar, ISBN, yayınevi, seri, açıklama veya etiket")},modifier=Modifier.fillMaxWidth())
                    BookKey("Sıralama: "+when(sort){HayBookSmartCollections.Sort.TITLE->"Başlık";HayBookSmartCollections.Sort.AUTHOR->"Yazar";HayBookSmartCollections.Sort.RECENT->"Son açılan"},Icons.Rounded.MenuBook,Modifier.fillMaxWidth()){sort=HayBookSmartCollections.Sort.values()[(sort.ordinal+1)%HayBookSmartCollections.Sort.values().size]}
                    BookKey("Yaş: "+(age?:"Tümü"),Icons.Rounded.Person,Modifier.fillMaxWidth()){facet=if(facet=="age")"" else "age"}
                    BookKey("Dosya: "+(format?.uppercase(Locale.ROOT)?:"Tümü"),Icons.Rounded.MenuBook,Modifier.fillMaxWidth()){facet=if(facet=="format")"" else "format"}
                    BookKey("Tür: "+(genre?:"Tümü"),Icons.Rounded.MenuBook,Modifier.fillMaxWidth()){facet=if(facet=="genre")"" else "genre"}
                    BookKey("Dil: "+(language?:"Tümü"),Icons.Rounded.Language,Modifier.fillMaxWidth()){facet=if(facet=="language")"" else "language"}
                    if(ownerCollections&&HayBookSavedCollections.allowed(ctx))BookKey("Etiket: "+(label?:"Tümü"),Icons.Rounded.Star,Modifier.fillMaxWidth()){facet=if(facet=="label")"" else "label"}
                    if(facet.isNotEmpty()&&(facet!="label"||ownerCollections)){
                        val values=when(facet){
                            "format"->entries.map{it.record.format.lowercase(Locale.ROOT)}
                            "genre"->entries.map{it.tags.genre}
                            "age"->entries.map{it.tags.age}
                            "label"->entries.flatMap{it.bibliographic.labels}.distinctBy(HayBookBibliographicPolicy::labelKey)
                            else->entries.map{it.tags.language}
                        }.filter{it.isNotBlank()}.distinct().sorted()
                        fun choose(value:String?){when(facet){"format"->format=value;"genre"->genre=value;"age"->age=value;"language"->language=value;"label"->{if(ownerCollections&&HayBookSavedCollections.allowed(ctx))label=value}};facet=""}
                        BookKey("Tümü",Icons.Rounded.MenuBook,Modifier.fillMaxWidth()){choose(null)}
                        val options=HayBookBookmarkTimeline.slice(values,facetPage)
                        options.items.forEach{v->BookKey(v,Icons.Rounded.MenuBook,Modifier.fillMaxWidth()){choose(v)}}
                        if(options.pages>1)Row(Modifier.fillMaxWidth()){
                            if(options.index>0)BookKey("Önceki",Icons.Rounded.ChevronLeft,Modifier.weight(1f)){facetPage=options.index-1}
                            if(options.index+1<options.pages)BookKey("Sonraki",Icons.Rounded.ChevronRight,Modifier.weight(1f)){facetPage=options.index+1}
                        }
                    }
                    listOf(HayBookSmartCollections.Status.ALL to "Tüm okuma durumları",HayBookSmartCollections.Status.OPENED to "Daha önce açılan",HayBookSmartCollections.Status.UNOPENED to "Henüz açılmayan").forEach{(value,label)->
                        BookKey(label,Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),status==value){status=value}
                    }
                    BookKey("Yalnızca favoriler",Icons.Rounded.Star,Modifier.fillMaxWidth(),favoriteOnly){favoriteOnly=!favoriteOnly}
                    BookKey("Filtreleri sıfırla",Icons.Rounded.Close,Modifier.fillMaxWidth()){format=null;genre=null;language=null;status=HayBookSmartCollections.Status.ALL;favoriteOnly=false;age=null;smartQuery="";label=null;sort=HayBookSmartCollections.Sort.TITLE;facet=""}
                    if(ownerCollections && HayBookSavedCollections.allowed(ctx)){
                        BookPanel(Modifier.fillMaxWidth().testTag("haybook-saved-collections")){
                            Text("KAYITLI KOLEKSİYONLAR",color=BookGold,fontWeight=FontWeight.Bold)
                            Text("Yalnızca ana profil ve bu cihaz; kitap kimlikleri değil, seçilen filtre ve arama metni saklanır.",color=BookMuted,fontSize=11.sp)
                            val rules=savedRules
                            if(rules==null)Text("Kayıtlar okunamadı; mevcut veri değiştirilmez.",color=BookMuted)
                            else {
                                Text("${rules.size}/8 kayıt",color=BookInk)
                                editingRule?.let{Text("Düzenlenen: "+it.name+" • ${matching.size} eşleşen kitap",color=BookGold)}
                                HayalGatedTextField(ruleName,{ruleName=it.take(40)},singleLine=true,label={Text(if(editingRule==null)"Yeni koleksiyon adı" else "Koleksiyon adı")},modifier=Modifier.fillMaxWidth())
                                BookKey(if(editingRule==null)"Koleksiyonu kaydet" else "Değişiklikleri kaydet",Icons.Rounded.Star,Modifier.fillMaxWidth()){
                                    val rule=HayBookSavedCollections.Rule(ruleName.trim(),format,status,genre,language,favoriteOnly,age,smartQuery,sort,label)
                                    if(HayBookSavedCollections.allowed(ctx)){
                                        val before=editingRule
                                        val ok=if(before==null)HayBookSavedCollections.save(ctx,rule)
                                            else HayBookSavedCollections.replace(ctx,before,rule)
                                        ruleFeedback=if(ok)"Koleksiyon kaydedildi." else if(before==rule)"Değişiklik yok." else "Kaydedilemedi: kayıt, ad, sınır veya erişim durumunu kontrol edin."
                                        savedRules=HayBookSavedCollections.read(ctx)
                                        if(ok){ruleName="";editingRule=null}
                                    }
                                }
                                if(editingRule!=null)BookKey("Düzenlemeden vazgeç",Icons.Rounded.Close,Modifier.fillMaxWidth()){editingRule=null;ruleName=""}
                                rules.forEach{rule->
                                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                        BookKey(rule.name,Icons.Rounded.MenuBook,Modifier.weight(1f),contentId="smart_rule_"+rule.name){
                                            val fresh=HayBookSavedCollections.read(ctx)?.firstOrNull{it.name==rule.name}
                                            if(fresh==rule&&HayBookSavedCollections.allowed(ctx)){
                                                format=rule.format;status=rule.status;genre=rule.genre;language=rule.language
                                                favoriteOnly=rule.favoriteOnly;age=rule.age;smartQuery=rule.query;sort=rule.sort;label=rule.label;facet="";resultPage=0
                                                pendingDelete=null;editingRule=null;ruleName="";ruleFeedback="Koleksiyon yüklendi."
                                            } else {savedRules=HayBookSavedCollections.read(ctx);ruleFeedback="Kayıt artık kullanılamıyor."}
                                        }
                                        BookKey("Sil",Icons.Rounded.Delete,Modifier.weight(.45f)){pendingDelete=rule.name;editingRule=null;ruleName=""}
                                    }
                                    BookKey("Düzenle • "+rule.name,Icons.Rounded.Edit,Modifier.fillMaxWidth(),contentId="smart_edit_"+rule.name){
                                        val fresh=HayBookSavedCollections.read(ctx)?.singleOrNull{it.name==rule.name}
                                        if(fresh==rule&&HayBookSavedCollections.allowed(ctx)){
                                            format=rule.format;status=rule.status;genre=rule.genre;language=rule.language
                                            favoriteOnly=rule.favoriteOnly;age=rule.age;smartQuery=rule.query;sort=rule.sort;label=rule.label;facet="";resultPage=0
                                            ruleName=rule.name;editingRule=rule;pendingDelete=null;ruleFeedback="Filtreleri değiştirip kaydedebilirsin."
                                        }else{savedRules=HayBookSavedCollections.read(ctx);ruleFeedback="Kayıt değişti."}
                                    }
                                    if(pendingDelete==rule.name){
                                        Text("Silinecek: "+rule.name,color=BookMuted)
                                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                            BookKey("Vazgeç",Icons.Rounded.Close,Modifier.weight(1f)){pendingDelete=null}
                                            BookKey("Silme işlemini onayla",Icons.Rounded.Delete,Modifier.weight(1f)){
                                                ruleFeedback=if(HayBookSavedCollections.remove(ctx,rule))"Koleksiyon silindi." else "Koleksiyon silinemedi."
                                                pendingDelete=null;savedRules=HayBookSavedCollections.read(ctx)
                                            }
                                        }
                                    }
                                }
                            }
                            if(ruleFeedback.isNotBlank())Text(ruleFeedback,color=BookMuted,fontSize=11.sp)
                        }
                    }
                    var selectedBooks by remember(format,status,genre,language,favoriteOnly,age,smartQuery,sort,label,studyProfile,tagRefresh){mutableStateOf<Set<String>>(emptySet())}
                    val canBulk=HayBookBibliographicStore.allowed(ctx)
                    val selectedEntries=matching.filter{it.record.id in selectedBooks}
                    if(canBulk&&selectedEntries.isNotEmpty()){
                        BookKey("Seçimi temizle · ${selectedEntries.size}",Icons.Rounded.Close,Modifier.fillMaxWidth()){selectedBooks=emptySet()}
                        HayBookBibliographicBulkEditor(ctx,selectedEntries){selectedBooks=emptySet();tagRefresh++}
                    }
                    val result=HayBookBookmarkTimeline.slice(matching,resultPage)
                    if(matching.isEmpty())Text("Eşleşen yerel kitap yok.",color=BookMuted)
                    if(canBulk)Text("Toplu düzenleme: kitapları seç (en çok 20).",color=BookMuted,fontSize=11.sp)
                    result.items.forEach{entry->
                        val record=entry.record
                        if(ownerCollections&&HayBookSavedCollections.allowed(ctx)&&entry.bibliographic.labels.isNotEmpty())Text(entry.bibliographic.labels.joinToString(" · "),color=BookMuted,fontSize=11.sp)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                            BookKey(record.title+" • "+record.author.ifBlank{"Yazar bilinmiyor"}+" • "+record.format.uppercase(Locale.ROOT),Icons.Rounded.MenuBook,Modifier.weight(1f),contentId="smart_book_"+record.id){
                                if(books.any{it.id==record.id}){selectBook(record.id);dialog=""}
                            }
                            if(canBulk&&(record.id in selectedBooks||selectedBooks.size<HayBookBibliographicBulkPolicy.MAX_SELECTION)){
                                BookKey(if(record.id in selectedBooks)"Seçili" else "Seç",Icons.Rounded.CheckCircle,Modifier.width(90.dp),record.id in selectedBooks,contentId="smart_select_"+record.id){
                                    if(HayBookBibliographicStore.allowed(ctx))selectedBooks=if(record.id in selectedBooks)selectedBooks-record.id else selectedBooks+record.id
                                }
                            }
                        }
                    }
                    if(result.pages>1)Row(Modifier.fillMaxWidth()){
                        if(result.index>0)BookKey("Önceki",Icons.Rounded.ChevronLeft,Modifier.weight(1f)){resultPage=result.index-1}
                        if(result.index+1<result.pages)BookKey("Sonraki",Icons.Rounded.ChevronRight,Modifier.weight(1f)){resultPage=result.index+1}
                    }
                    }
                }
                "Yazar koleksiyonları"->{
                    HayBookDialogSection {
                    val groups=remember(books){HayBookCollectionIndex.authors(books)}
                    var authorQuery by remember{mutableStateOf("")}
                    var authorKey by remember{mutableStateOf<String?>(null)}
                    var authorGroupPage by remember(authorQuery){mutableIntStateOf(0)}
                    var authorBookPage by remember(authorKey){mutableIntStateOf(0)}
                    val activeGroup=groups.firstOrNull{it.key==authorKey}
                    BookPanel(Modifier.fillMaxWidth().testTag("haybook-author-collections")){
                        Text("KÜTÜPHANEMDEKİ YAZARLAR",color=BookGold,fontWeight=FontWeight.Bold,fontSize=16.sp)
                        Text("${groups.size} yazar etiketi • ${books.size} yerel kitap",color=BookMuted,fontSize=12.sp)
                        Text("Kitapların kayıtlı yazar bilgisine göre gruplanır; seri bilgisi bulunmayan dosyalarda seri uydurulmaz.",color=BookMuted,fontSize=11.sp)
                        if(HayBookBibliographicStore.allowed(ctx))BookKey("Seri koleksiyonları",Icons.Rounded.AutoStories,Modifier.fillMaxWidth(),contentId="series_collections"){dialog="Seri koleksiyonları"}
                    }
                    if(activeGroup!=null){
                        BookKey("Yazarlara dön",Icons.Rounded.ArrowBack,Modifier.fillMaxWidth()){authorKey=null}
                        Text(activeGroup.label+" • "+activeGroup.books.size+" kitap",color=BookGold,fontWeight=FontWeight.Bold)
                        val result=HayBookBookmarkTimeline.slice(activeGroup.books,authorBookPage)
                        result.items.forEach{record->
                            BookPanel(Modifier.fillMaxWidth()){
                                Text(record.title,color=BookInk,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis)
                                Text(record.format.uppercase(Locale.ROOT),color=BookMuted,fontSize=11.sp)
                                BookKey("Kitabı aç",Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),contentId="author_book_"+record.id){
                                    if(books.any{it.id==record.id}){selectBook(record.id);dialog=""}
                                }
                            }
                        }
                        if(result.pages>1){
                            Text("Kitaplar • ${result.index+1}/${result.pages}",color=BookMuted)
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                if(result.index>0)BookKey("Önceki",Icons.Rounded.ChevronLeft,Modifier.weight(1f)){authorBookPage=result.index-1}
                                if(result.index+1<result.pages)BookKey("Sonraki",Icons.Rounded.ChevronRight,Modifier.weight(1f)){authorBookPage=result.index+1}
                            }
                        }
                        if(HayBookBibliographicStore.allowed(ctx))HayBookRelatedCatalogPanel(activeGroup.label,catalog,books,busy){item->
                            if(HayBookBibliographicStore.allowed(ctx)&&dialog=="Yazar koleksiyonları"&&authorKey==activeGroup.key&&
                                item in HayBookRelatedCatalogPolicy.matches(activeGroup.label,catalog)&&
                                HayBookCollectionIndex.authors(HayBookLibrary.books(ctx)).any{it.key==activeGroup.key}){
                                val installed=HayBookLibrary.installed(ctx,item)
                                if(installed!=null){selectBook(installed.id);dialog=""}else download(item,false)
                            }
                        }
                    }else{
                        HayalGatedTextField(authorQuery,{authorQuery=it.take(100)},singleLine=true,modifier=Modifier.fillMaxWidth(),label={Text("Yazar veya kitap ara")})
                        val filtered=remember(groups,authorQuery){HayBookCollectionIndex.filterAuthors(groups,authorQuery)}
                        val result=HayBookBookmarkTimeline.slice(filtered,authorGroupPage)
                        Text("${filtered.size} yazar koleksiyonu",color=BookMuted)
                        if(filtered.isEmpty())Text("Eşleşen yerel kitap bulunamadı.",color=BookMuted)
                        result.items.forEachIndexed{index,group->
                            BookKey("${group.label} • ${group.books.size} kitap",Icons.Rounded.Person,Modifier.fillMaxWidth(),contentId="author_group_${result.index}_$index"){authorKey=group.key}
                        }
                        if(result.pages>1){
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                if(result.index>0)BookKey("Önceki",Icons.Rounded.ChevronLeft,Modifier.weight(1f)){authorGroupPage=result.index-1}
                                if(result.index+1<result.pages)BookKey("Sonraki",Icons.Rounded.ChevronRight,Modifier.weight(1f)){authorGroupPage=result.index+1}
                            }
                        }
                    }
                    }
                }
                "Seri koleksiyonları"->{
                    HayBookDialogSection {
                    if(!HayBookBibliographicStore.allowed(ctx)){
                        Text("Seri bilgileri yalnız kütüphane sahibine açıktır.",color=BookMuted)
                    }else{
                        val groups=remember(books,tagRefresh,studyProfile){HayBookCollectionIndex.series(books.mapNotNull{record->
                            if(!File(record.file).isFile)null else HayBookBibliographicStore.read(ctx,record)?.let{record to it}
                        })}
                        var seriesQuery by remember{mutableStateOf("")}
                        var seriesKey by remember{mutableStateOf<HayBookCollectionIndex.SeriesKey?>(null)}
                        var groupPage by remember(seriesQuery){mutableIntStateOf(0)}
                        var volumePage by remember(seriesKey){mutableIntStateOf(0)}
                        val selectedSeries=groups.firstOrNull{it.key==seriesKey}
                        BookPanel(Modifier.fillMaxWidth().testTag("haybook-series-collections")){
                            Text("YEREL SERİ KOLEKSİYONLARI",color=BookGold,fontWeight=FontWeight.Bold,fontSize=16.sp)
                            Text("Kayıtlı seri, yazar ve yayınevi etiketleri kullanılır. Cilt numarası olmayan kitaplar son sıradadır; eksik cilt iddiası yapılmaz.",color=BookMuted,fontSize=11.sp)
                        }
                        if(selectedSeries!=null){
                            BookKey("Serilere dön",Icons.Rounded.ArrowBack,Modifier.fillMaxWidth()){seriesKey=null}
                            Text(selectedSeries.label+" • "+selectedSeries.entries.size+" kitap",color=BookGold,fontWeight=FontWeight.Bold)
                            val result=HayBookBookmarkTimeline.slice(selectedSeries.entries,volumePage)
                            result.items.forEach{entry->
                                val record=entry.record
                                BookPanel(Modifier.fillMaxWidth()){
                                    Text(record.title,color=BookInk,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis)
                                    Text(entry.volume?.let{"Cilt $it"}?:"Cilt belirtilmemiş",color=BookMuted,fontSize=11.sp)
                                    BookKey("Kitabı aç",Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),contentId="series_book_"+record.id){
                                        val current=HayBookLibrary.books(ctx).singleOrNull{it.id==record.id}
                                        val meta=HayBookBibliographicStore.read(ctx,record)
                                        if(current==record&&meta!=null&&File(record.file).isFile&&HayBookBibliographicStore.allowed(ctx)&&
                                            HayBookCollectionIndex.series(listOf(record to meta)).singleOrNull()?.key==selectedSeries.key){
                                            selectBook(record.id);dialog=""
                                        }
                                    }
                                }
                            }
                            if(result.pages>1){
                                Text("Ciltler • ${result.index+1}/${result.pages}",color=BookMuted)
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                    if(result.index>0)BookKey("Önceki",Icons.Rounded.ChevronLeft,Modifier.weight(1f)){volumePage=result.index-1}
                                    if(result.index+1<result.pages)BookKey("Sonraki",Icons.Rounded.ChevronRight,Modifier.weight(1f)){volumePage=result.index+1}
                                }
                            }
                            if(HayBookBibliographicStore.allowed(ctx)&&selectedSeries.author.isNotBlank())HayBookRelatedCatalogPanel(selectedSeries.author,catalog,books,busy){item->
                                val currentBooks=HayBookLibrary.books(ctx)
                                if(HayBookBibliographicStore.allowed(ctx)&&dialog=="Seri koleksiyonları"&&seriesKey==selectedSeries.key&&
                                    item in HayBookRelatedCatalogPolicy.matches(selectedSeries.author,catalog)&&
                                    selectedSeries.entries.any{entry->
                                        val record=entry.record
                                        currentBooks.singleOrNull{it.id==record.id}==record&&
                                            HayBookBibliographicStore.read(ctx,record)?.let{meta->HayBookCollectionIndex.series(listOf(record to meta)).singleOrNull()?.key==selectedSeries.key}==true
                                    }){
                                    val installed=HayBookLibrary.installed(ctx,item)
                                    if(installed!=null){selectBook(installed.id);dialog=""}else download(item,false)
                                }
                            }
                        }else{
                            BookKey("Yazarlara dön",Icons.Rounded.ArrowBack,Modifier.fillMaxWidth()){dialog="Yazar koleksiyonları"}
                            HayalGatedTextField(seriesQuery,{seriesQuery=it.take(100)},singleLine=true,modifier=Modifier.fillMaxWidth(),label={Text("Seri, yazar, yayınevi veya kitap ara")})
                            val filtered=remember(groups,seriesQuery){HayBookCollectionIndex.filterSeries(groups,seriesQuery)}
                            val result=HayBookBookmarkTimeline.slice(filtered,groupPage)
                            Text("${filtered.size} seri etiketi",color=BookMuted)
                            if(filtered.isEmpty())Text("Kitap bilgileri bölümünde seri adı ve varsa cilt numarası ekleyebilirsin.",color=BookMuted)
                            result.items.forEachIndexed{index,group->
                                BookPanel(Modifier.fillMaxWidth()){
                                    Text(group.label,color=BookGold,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis)
                                    Text(listOf(group.author,group.publisher).filter{it.isNotBlank()}.joinToString(" • ").ifBlank{"Yazar ve yayınevi belirtilmemiş"},color=BookMuted,fontSize=11.sp)
                                    BookKey("${group.entries.size} kitap",Icons.Rounded.AutoStories,Modifier.fillMaxWidth(),contentId="series_group_${result.index}_$index"){seriesKey=group.key}
                                }
                            }
                            if(result.pages>1)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                if(result.index>0)BookKey("Önceki",Icons.Rounded.ChevronLeft,Modifier.weight(1f)){groupPage=result.index-1}
                                if(result.index+1<result.pages)BookKey("Sonraki",Icons.Rounded.ChevronRight,Modifier.weight(1f)){groupPage=result.index+1}
                            }
                        }
                    }
                    }
                }
                "Kitap bilgileri"->{
                    val entry=books.firstOrNull{it.id==bookInfoId}
                    if(entry==null)Text("Kitap artık kütüphanede bulunmuyor.",color=BookMuted)
                    else{
                        val t=remember(tagRefresh,entry.id){HayBookLibrary.tags(ctx,entry.id)}
                        fun updateTag(change:(HayBookTags)->HayBookTags){
                            if(HayBookLibrary.books(ctx).any{it.id==entry.id&&it.file==entry.file}){
                                HayBookLibrary.tags(ctx,entry.id,change(HayBookLibrary.tags(ctx,entry.id)));tagRefresh++
                            }
                        }
                        Text(entry.title,color=BookGold,fontWeight=FontWeight.Bold,fontSize=15.sp)
                        HayBookCatalogIdentityEditor(ctx,entry){books=HayBookLibrary.books(ctx);tagRefresh++}
                        HayBookBibliographicEditor(ctx,entry){tagRefresh++}
                        Text("Yaş grubu",color=BookGold)
                        hayBookAges.forEach{v->BookKey(v,Icons.Rounded.Person,Modifier.fillMaxWidth(),t.age==v){updateTag{it.copy(age=v)}}}
                        Text("Dil",color=BookGold)
                        hayBookLanguages.forEach{v->BookKey(v,Icons.Rounded.Language,Modifier.fillMaxWidth(),t.language==v){updateTag{it.copy(language=v)}}}
                        Text("Tür",color=BookGold)
                        hayBookGenres.forEach{v->BookKey(v,Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),t.genre==v){updateTag{it.copy(genre=v)}}}
                        BookKey("Kitap ayrıntısına dön",Icons.Rounded.Info,Modifier.fillMaxWidth()){showBookInfo(entry.id)}
                    }
                }
                "Kitap içinde ara"->{
                    var searchDraft by remember(book?.id){mutableStateOf("")}
                    var submitted by remember(book?.id){mutableStateOf("")}
                    var result by remember(book?.id){mutableStateOf<HayBookSearchResult?>(null)}
                    var running by remember(book?.id){mutableStateOf(false)}
                    Text("Yalnızca açık kitabın yerel metni taranır. Sayfa numarası okuyucudaki sayfadır; basılı baskının sayfası olmayabilir.",color=BookMuted,fontSize=11.sp)
                    if(textPages.isEmpty()||loadedId!=book?.id){
                        Text("Bu belgede aranabilir metin yok. Görsel PDF/CBZ için önce metin çıkarma aracını kullan.",color=BookMuted)
                    }else{
                        HayalGatedTextField(searchDraft,{searchDraft=it.take(100);submitted="";result=null},singleLine=true,label={Text("En az 2 karakter")},modifier=Modifier.fillMaxWidth())
                        BookKey(if(running)"Aranıyor…" else "Metni ara",Icons.Rounded.Search,Modifier.fillMaxWidth()){
                            if(searchDraft.trim().length>=2){submitted=searchDraft.trim()}
                        }
                        LaunchedEffect(submitted,loadedId){
                            result=null
                            if(submitted.length>=2){
                                running=true
                                try{
                                    result=withContext(Dispatchers.Default){
                                        val searchContext=coroutineContext
                                        HayBookTextSearch.find(textPages,submitted){searchContext.ensureActive()}
                                    }
                                }finally{running=false}
                            }else running=false
                        }
                        if(running)LinearProgressIndicator(Modifier.fillMaxWidth(),color=BookGold)
                        result?.let{found->
                            Text(if(found.partial)""+found.hits.size+" sonuç gösteriliyor · arama sınırına ulaşıldı." else ""+found.hits.size+" eşleşme",color=BookMuted)
                            found.hits.forEach{hit->
                                BookPanel(Modifier.fillMaxWidth()){
                                    Text(hit.preview,color=BookInk,fontSize=13.sp)
                                    BookKey("Okuma sayfası "+(hit.page+1)+" aç",Icons.Rounded.MenuBook,Modifier.fillMaxWidth()){
                                        if(loadedId==book?.id){jump(hit.page,hit.start);speakEnd=hit.end;searchFocus=hit;showLibrary=false;controls=true;dialog=""}
                                    }
                                }
                            }
                        }
                    }
                }
                "Sayfaya Git"->{Text("1 – "+total+" arası sayfa numarası",color=BookMuted);HayalGatedTextField(pageDraft,{pageDraft=it.filter(Char::isDigit).take(7)},singleLine=true,label={Text("Sayfa numarası")},modifier=Modifier.fillMaxWidth(),keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Number));BookKey("Sayfayı aç",Icons.Rounded.ArrowForward,Modifier.fillMaxWidth()){val n=pageDraft.toIntOrNull();if(n!=null&&n in 1..total){jump(n-1);dialog=""}}}
                "Yer İşaretleri"->{
                    HayBookDialogSection {
                    if(!currentBookLocationReady()){
                        Text("Kitap konumları hazırlanıyor; önce kitap yüklenmelidir.",color=BookMuted)
                    }else{
                        val ordered=remember(marks,audio,total){HayBookBookmarkTimeline.ordered(marks,audio,total)}
                        var bookmarkPage by remember(chosen,dialog){mutableIntStateOf(0)}
                        val timeline=HayBookBookmarkTimeline.slice(ordered,bookmarkPage)
                        BookPanel(Modifier.fillMaxWidth().testTag("haybook-bookmark-timeline")){
                            Text("OKUMA ZAMAN ÇİZELGESİ",color=BookGold,fontSize=17.sp,fontWeight=FontWeight.Bold)
                            Text("${book?.title.orEmpty()} • ${marks.size} yer işareti",color=BookInk,fontSize=13.sp)
                            Text(if(audio)"Şu an • "+HayBookBookmarkTimeline.audioLabel(audioMs) else "Şu an • Sayfa "+(speakPage+1)+"/"+total,color=BookMuted,fontSize=12.sp)
                            if(!audio&&total>0)LinearProgressIndicator(progress={HayBookBookmarkTimeline.progress(HayBookPosition(speakPage),total)},modifier=Modifier.fillMaxWidth(),color=BookGold)
                            BookKey("Burayı işaretle / kaldır",Icons.Rounded.BookmarkAdd,Modifier.fillMaxWidth()){mark()}
                        }
                        if(ordered.isEmpty())Text("Henüz yer işareti yok. Okuduğun konumu işaretleyerek başla.",color=BookMuted)
                        timeline.items.forEachIndexed{markerIndex,m->
                            val valid=HayBookBookmarkTimeline.valid(m,audio,total)
                            val markerId="${timeline.index}_${markerIndex}_${m.page}_${m.offset}_${m.audio}"
                            BookPanel(Modifier.fillMaxWidth()){
                                Text(if(valid){if(audio)HayBookBookmarkTimeline.audioLabel(m.audio)else "Sayfa ${m.page+1} / $total • Karakter ${m.offset}"}else "Yer işareti bu baskıda geçersiz",color=BookGold,fontWeight=FontWeight.Bold,fontSize=13.sp)
                                if(valid&&!audio){
                                    LinearProgressIndicator(progress={HayBookBookmarkTimeline.progress(m,total)},modifier=Modifier.fillMaxWidth().height(3.dp),color=BookGold)
                                    val excerpt=textPages.getOrNull(m.page)?.let{HayBookBookmarkTimeline.preview(it,m.offset)}.orEmpty()
                                    if(excerpt.isNotBlank())Text(excerpt,color=BookInk,maxLines=3,overflow=TextOverflow.Ellipsis,fontSize=12.sp)
                                    else Text("Metin önizlemesi yok; sayfanın kendisi açılır.",color=BookMuted,fontSize=11.sp)
                                }
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                                    if(valid)BookKey("Konuma git",Icons.Rounded.ArrowForward,Modifier.weight(1f),contentId="bookmark_open_"+markerId){openSavedLocation(m)}
                                    BookKey("Sil",Icons.Rounded.Delete,Modifier.weight(1f),contentId="bookmark_remove_"+markerId){if(currentBookLocationReady()){marks=marks-m;HayBookLibrary.marks(ctx,chosen,marks)}}
                                }
                            }
                        }
                        if(timeline.pages>1){
                            Text("Yer işaretleri • ${timeline.index+1}/${timeline.pages}",color=BookMuted)
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                                if(timeline.index>0)BookKey("Önceki",Icons.Rounded.ChevronLeft,Modifier.weight(1f)){bookmarkPage=timeline.index-1}
                                if(timeline.index+1<timeline.pages)BookKey("Sonraki",Icons.Rounded.ChevronRight,Modifier.weight(1f)){bookmarkPage=timeline.index+1}
                            }
                        }
                        if(!audio&&!showLibrary){
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                BookKey("Önceki cümle",Icons.Rounded.SkipPrevious,Modifier.weight(1f)){moveReadingOffset(-1)}
                                BookKey("Sonraki cümle",Icons.Rounded.SkipNext,Modifier.weight(1f)){moveReadingOffset(1)}
                            }
                        }
                    }
                    }
                }
                "Notlar"->{
                    HayBookDialogSection {
                    if(!currentBookLocationReady())Text("Kitap notları hazırlanıyor…",color=BookMuted)
                    else{
                        if(audio)Text("Sesli kitap için zaman konumunu Yer İşaretleri ile sakla.",color=BookMuted)
                        else{
                            HayalGatedTextField(draft,{draft=it.take(2000)},modifier=Modifier.fillMaxWidth(),label={Text("Okuma notu")})
                            BookKey("Notu kaydet",Icons.Rounded.Save,Modifier.fillMaxWidth()){
                                if(currentBookLocationReady()&&!audio&&draft.isNotBlank()&&speakPage in 0 until total&&AdvancedPrefs.get(ctx).profile==studyProfile){
                                    val fresh=HayBookLibrary.notes(ctx,chosen)
                                    if(fresh!=notes){notes=fresh;error="Not listesi değişti; taslak korunuyor. Yeniden kaydedin."}
                                    else {notes=notes+HayBookNote(speakPage,offset,draft.trim());HayBookLibrary.notes(ctx,chosen,notes);draft=""}
                                }
                            }
                        }
                        if(notes.isNotEmpty()||marks.isNotEmpty()){
                            BookPanel(Modifier.fillMaxWidth()){
                                Text("Not arşivini dışa aktar",color=BookGold,fontWeight=FontWeight.Bold)
                                Text("Sadece bu kitabın kişisel notları ve yer işaretleri seçtiğiniz dosyaya yazılır; kitap dosyası veya hesap bilgisi dahil edilmez.",color=BookMuted,fontSize=11.sp)
                                if(annotationExportStatus.isNotBlank())Text(annotationExportStatus,color=BookInk,fontSize=12.sp)
                                if(!busy){
                                    BookKey("Notları JSON kaydet",Icons.Rounded.Save,Modifier.fillMaxWidth()){beginAnnotationExport("json")}
                                    BookKey("Notları Markdown kaydet",Icons.Rounded.Description,Modifier.fillMaxWidth()){beginAnnotationExport("md")}
                                }
                            }
                        }
                        val notesRecord=book
                        if(notesRecord!=null)HayBookNoteStudio(
                            bookId=notesRecord.id,profile=studyProfile.name,notes=notes,audio=audio,total=total,currentPage=speakPage,
                            ownerEdit=studyProfile==HayalProfile.MAIN&&HayBookLibrary.progressTransferAllowed(ctx),
                            onJump={index,n->
                                if(currentBookLocationReady()&&chosen==notesRecord.id&&AdvancedPrefs.get(ctx).profile==studyProfile&&notes.getOrNull(index)==n)
                                    openSavedLocation(HayBookPosition(n.page,n.offset))
                            },
                            onChange={snapshot,index,n,text->
                                if(!currentBookLocationReady()||chosen!=notesRecord.id||AdvancedPrefs.get(ctx).profile!=studyProfile||notes!=snapshot)false
                                else{
                                    // New editing is owner-only. Keep legacy profile deletion semantics,
                                    // now with an explicit confirmation and exact snapshot recheck.
                                    val updated=if(studyProfile==HayalProfile.MAIN)
                                        HayBookLibrary.changePersonalNote(ctx,notesRecord,snapshot,index,n,text)
                                    else if(text==null&&HayBookLibrary.notes(ctx,notesRecord.id)==snapshot&&AdvancedPrefs.get(ctx).profile==studyProfile){
                                        HayBookNoteStudioPolicy.change(snapshot,index,n,null)?.let{next->
                                            HayBookLibrary.notes(ctx,notesRecord.id,next)
                                            next.takeIf{HayBookLibrary.notes(ctx,notesRecord.id)==it}
                                        }
                                    }else null
                                    if(updated!=null&&chosen==notesRecord.id&&AdvancedPrefs.get(ctx).profile==studyProfile){
                                        notes=updated;true
                                    }else false
                                }
                            }
                        )
                    }
                    }
                }
                "Sesli okuma alıştırması"->{
                    val text=textPages.getOrNull(speakPage)
                    if(studyProfile!=HayalProfile.MAIN||loadedId!=chosen||Locale.forLanguageTag(language).language!="tr"||text.isNullOrBlank()){
                        Text("Türkçe metin sayfası açın.",color=BookMuted)
                    }else{
                        val practiceBook=chosen;val practicePage=speakPage
                        key(practiceBook,practicePage,studyProfile){
                            HayBookReadAloudPractice(text,foreground&&!busy&&HayalSections.enabled(ctx,"book")){
                                AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN&&HayalSections.enabled(ctx,"book")&&
                                    foreground&&dialog=="Sesli okuma alıştırması"&&chosen==practiceBook&&loadedId==practiceBook&&
                                    speakPage==practicePage&&textPages.getOrNull(practicePage)==text
                            }
                        }
                    }
                    BookKey("Ses stüdyosuna dön",Icons.Rounded.ArrowBack,Modifier.fillMaxWidth()){dialog="Ses"}
                }
                "Ses"->{
                    HayBookDialogSection {
                    Text("HayBook • Ses Stüdyosu",color=BookGold,fontSize=17.sp,fontWeight=FontWeight.Bold)
                    if(studyProfile==HayalProfile.MAIN&&loadedId==chosen&&Locale.forLanguageTag(language).language=="tr"&&textPages.getOrNull(speakPage)?.isNotBlank()==true)
                        BookKey("Sesli okuma alıştırması",Icons.Rounded.Mic,Modifier.fillMaxWidth(),contentId="read_aloud_practice"){
                            stopSpeech();dialog="Sesli okuma alıştırması"
                        }
                    Text(speech.status,color=BookMuted)
                    Text("Ses motoru",color=BookGold,fontSize=13.sp)
                    BookKey("Android varsayılan motor",Icons.Rounded.Settings,Modifier.fillMaxWidth(),enginePackage.isBlank()){stopSpeech();enginePackage="";voice=""}
                    speech.engines().forEach{v->BookKey(v.label,Icons.Rounded.RecordVoiceOver,Modifier.fillMaxWidth(),enginePackage==v.name){stopSpeech();enginePackage=v.name;voice=""}}
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){BookKey("Türkçe",Icons.Rounded.Language,Modifier.weight(1f),language=="tr-TR"){stopSpeech();languageOverride="tr-TR";voice=""};BookKey("İngilizce",Icons.Rounded.Language,Modifier.weight(1f),language=="en-US"){stopSpeech();languageOverride="en-US";voice=""}}
                    BookKey(if(allowNetwork)"Çevrimiçi seslere izin verildi" else "Yalnızca çevrimdışı sesler",Icons.Rounded.Public,Modifier.fillMaxWidth(),allowNetwork){stopSpeech();allowNetwork=!allowNetwork;voice=""}
                    if(allowNetwork)Text("Çevrimiçi ses seçildiğinde kitap metni ses sağlayıcısına gönderilebilir.",color=BookMuted,fontSize=11.sp)
                    BookKey("En kaliteli uygun sesi otomatik seç",Icons.Rounded.AutoAwesome,Modifier.fillMaxWidth(),voice.isBlank()){stopSpeech();voice=""}
                    speech.voices(language,allowNetwork).take(35).forEachIndexed{i,v->
                        val quality=when{v.quality>=400->"Çok yüksek";v.quality>=300->"Yüksek";else->"Standart"}
                        BookKey("Ses "+(i+1)+" • "+quality+" • "+(if(v.isNetworkConnectionRequired)"Çevrimiçi" else "Çevrimdışı")+"\n"+v.name,Icons.Rounded.RecordVoiceOver,Modifier.fillMaxWidth(),voice==v.name){stopSpeech();voice=v.name}
                    }
                    Text("Anlatım profili • "+narration.label,color=BookGold,fontSize=12.sp)
                    BookKey("Kitap türüne göre otomatik anlatım",Icons.Rounded.AutoAwesome,Modifier.fillMaxWidth(),narrationMode<0){stopSpeech();narrationMode=-1}
                    bookNarrations.forEachIndexed{i,n->BookKey(n.label,Icons.Rounded.RecordVoiceOver,Modifier.fillMaxWidth(),narrationMode==i){stopSpeech();narrationMode=i}}
                    BookKey("Cümleye göre hız ve ton",Icons.Rounded.Tune,Modifier.fillMaxWidth(),expressive){stopSpeech();expressive=!expressive}
                    Text("Anlatım profilleri ses motorunun hız ve tonunu ayarlar; ayrı bir çocuk sesi veya gerçek duygu modeli değildir.",color=BookMuted,fontSize=11.sp)
                    listOf(Triple("Doğal anlatım",1f,1f),Triple("Sakin anlatım",.86f,.9f),Triple("Canlı anlatım",1.08f,1.08f),Triple("Derin anlatım",.90f,.78f)).forEach{v->BookKey(v.first,Icons.Rounded.Tune,Modifier.fillMaxWidth(),speed==v.second&&pitch==v.third){stopSpeech();narrationMode=bookNarrations.lastIndex;speed=v.second;pitch=v.third}}
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){BookKey("Ton −",Icons.Rounded.Remove,Modifier.weight(1f)){stopSpeech();pitch=(pitch-.1f).coerceAtLeast(.65f)};BookKey("Ton +",Icons.Rounded.Add,Modifier.weight(1f)){stopSpeech();pitch=(pitch+.1f).coerceAtMost(1.4f)}}
                    Text("Ton: "+"%.2f".format(pitch)+" • Hız: "+"%.2f".format(speed),color=BookMuted,fontSize=11.sp)
                    BookKey(if(previewing)"Örnek sesi durdur" else "Örnek sesi dinle",Icons.Rounded.PlayArrow,Modifier.fillMaxWidth()){if(previewing)stopSpeech()else{stopSpeech();previewing=true;val example=if(language.startsWith("en"))"Welcome to HayBook. Enjoy your reading journey." else narration.sample;if(!speech.speak(example,0,(speed*narration.rate).coerceIn(.6f,1.8f),language,voice,(pitch*narration.tone).coerceIn(.65f,1.4f),allowNetwork)){previewing=false;error=speech.status}}}
                    BookKey("Çeviri dil paketlerini indir",Icons.Rounded.Download,Modifier.fillMaxWidth()){dialog="Dil paketleri"}
                    BookKey("Cihaz ses verilerini yükle",Icons.Rounded.Download,Modifier.fillMaxWidth()){runCatching{ctx.startActivity(android.content.Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply{if(enginePackage.isNotBlank())setPackage(enginePackage)})}.onFailure{error="Bu ses motoru kurulum ekranı sunmuyor."}}
                    HayBookVoiceDownload.catalog.forEach{pack->
                        BookKey("${pack.displayName} • indir ve kur",Icons.Rounded.Download,Modifier.fillMaxWidth()){downloadTurkishVoice(pack)}
                        val packVerification=remember(busy,pack.id){HayBookVoiceDownload.lastVerificationSummary(ctx,pack.id)}
                        if(packVerification!=null)Text("Son doğrulama: "+packVerification,color=BookGold,fontSize=11.sp)
                    }
                    Text("Çevrimdışı Türkçe anlatıcı motorları resmî Sherpa paketlerinden HTTPS üzerinden indirilir; SHA-256 özeti ve APK imzası doğrulanır. Sabit yayıncı özeti/sertifika doğrulaması için resmî imzalı APK değerleri beklenmektedir. Android kurulum onayı gerekir.",color=BookMuted,fontSize=11.sp)
                    Text("Okuma konumu, yer işaretleri, notlar, etiketler ve favoriler HayalOS yedek dosyalarına (ve yapılandırıldığında bulut yedeğine) otomatik dahil edilir.",color=BookMuted,fontSize=11.sp)
                    BookKey("Sistem ses ayarları",Icons.Rounded.Settings,Modifier.fillMaxWidth()){runCatching{ctx.startActivity(android.content.Intent("com.android.settings.TTS_SETTINGS"))}.onFailure{error="Bu cihazda ses ayarları ekranı bulunamadı."}}
                    BookKey(if(autoRead)"Sonraki sayfaya otomatik geç" else "Otomatik geçiş kapalı",Icons.Rounded.PlayArrow,Modifier.fillMaxWidth(),autoRead){autoRead=!autoRead}
                    }
                }
                else->{BookKey("Okuma profilleri",Icons.Rounded.Palette,Modifier.fillMaxWidth(),contentId="book_reading_profiles"){dialog="Okuma profilleri"};if(canCropPdf&&!showLibrary)BookKey("PDF kenarları • %${pdfCrop.horizontal} / %${pdfCrop.vertical}",Icons.Rounded.Crop,Modifier.fillMaxWidth()){dialog="PDF kenarları"};Text("Kâğıt teması",color=BookGold);listOf("Eski kâğıt","Beyaz","Gece","Mavi gece").forEachIndexed{i,n->BookKey(n,Icons.Rounded.Palette,Modifier.fillMaxWidth(),theme==i){theme=i}};BookKey(if(serif)"Kitap yazı tipi" else "Modern yazı tipi",Icons.Rounded.TextFields,Modifier.fillMaxWidth()){serif=!serif};BookKey("Sayfa dokusu • "+(texture+1),Icons.Rounded.Layers,Modifier.fillMaxWidth()){texture=(texture+1)%3};BookKey("Parlaklık • "+(brightness*100).toInt()+"%",Icons.Rounded.Brightness6,Modifier.fillMaxWidth()){brightness=if(brightness<=.4f)1f else (brightness-.1f).coerceAtLeast(.4f)};BookKey(if(pageSound)"Sayfa çevirme sesi açık" else "Sayfa çevirme sesi kapalı",Icons.Rounded.VolumeUp,Modifier.fillMaxWidth(),pageSound){pageSound=!pageSound};BookKey(if(animate)"Yaprak animasyonu açık" else "Yaprak animasyonu kapalı",Icons.Rounded.AutoAwesome,Modifier.fillMaxWidth(),animate){animate=!animate};Text("Tam ekran: ↑ / ↓ satır takibi • ← / → sayfa değiştir • OK okuma menüsü • Geri menü/kütüphane",color=BookMuted,fontSize=11.sp);BookKey("Kumanda: L1/R1 veya sayfa tuşları",Icons.Rounded.SettingsRemote,Modifier.fillMaxWidth()){dialog=""}}
            }
        }
    },confirmButton={TextButton(onClick={if(previewing)stopSpeech();dialog="";textFocus=false}){Text("Kapat",color=BookGold)}})
    }
    }
}
// Keep large dialog branches in separate JVM methods; the Compose compiler must not
// emit one method exceeding the JVM Code attribute's 64 KiB limit.
@Composable private fun HayBookDialogSection(content: @Composable () -> Unit) {
    content()
}
@Composable private fun PaperLeaf(book:HayBookRecord,content:HayBookContent?,index:Int,font:Int,spacing:Int,theme:Int,texture:Int,brightness:Float,serif:Boolean,start:Int,end:Int,marked:Boolean,pdfCrop:HayBookPdfCropPolicy.Crop,comicView:HayBookComicPolicy.View,pdfZoom:Float,modifier:Modifier,right:Boolean,onLines:(List<Int>)->Unit,onMarkOffset:(Int)->Unit){
    val base=listOf(Color(0xFFF4E3C5),Color(0xFFFAF8F1),Color(0xFF282525),Color(0xFF172332))[theme]
    val shade=listOf(Color(0xFFD8BA88),Color(0xFFD9D3C8),Color(0xFF1B1919),Color(0xFF101923))[theme]
    val ink=if(theme<2)Color(0xFF332416)else Color(0xFFE9E1D3)
    val text=content?.pages?.getOrNull(index)
    var bitmap by remember(book.id,index){mutableStateOf<android.graphics.Bitmap?>(null)}
    var imageError by remember(book.id,index){mutableStateOf(false)}
    LaunchedEffect(book.id,index,content){if(content!=null&&text==null&&index in 0 until content.count){try{bitmap=withContext(Dispatchers.IO){HayBookLibrary.image(book,content,index)}}catch(c:CancellationException){throw c}catch(e:Exception){imageError=true}}}
    Box(modifier.clip(RoundedCornerShape(if(right)3.dp else 8.dp)).background(Brush.horizontalGradient(if(right)listOf(shade,base,base,shade.copy(.7f))else listOf(shade.copy(.7f),base,base,shade)))){
        Canvas(Modifier.fillMaxSize()){
            if(texture!=2){repeat(if(texture==0)160 else 300){i->val x=size.width*((i*.618034f)%1f);val y=size.height*((i*.414214f)%1f);drawCircle(shade.copy(.22f),if(i%5==0)1.5f else .6f,Offset(x,y))}}
            repeat(5){i->val x=if(right)size.width-i*1.5f else i*1.5f;drawLine(shade.copy(.7f),Offset(x,0f),Offset(x,size.height),.7f)}
            val fold=Path().apply{moveTo(size.width,size.height);lineTo(size.width-size.minDimension*.12f,size.height);quadraticBezierTo(size.width-4f,size.height-8f,size.width,size.height-size.minDimension*.12f);close()};if(right)drawPath(fold,Brush.linearGradient(listOf(shade,base,shade)))
        }
        Column(Modifier.fillMaxSize().padding(horizontal=12.dp,vertical=9.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text(book.title,color=ink.copy(.82f),fontFamily=FontFamily.Serif,fontSize=10.sp,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth(),maxLines=1,overflow=TextOverflow.Ellipsis)
            HorizontalDivider(color=shade.copy(.8f))
            if(text!=null){
                val annotated=buildAnnotatedString{append(text);if(start>=0&&end>start&&start<text.length)addStyle(SpanStyle(background=Color(0xFFF2C65A),color=Color(0xFF2D200F)),start,end.coerceAtMost(text.length))}
                val scroll=key(book.id,index){rememberScrollState()}
                val markOffset by rememberUpdatedState(onMarkOffset)
                var layout by remember(book.id,index){mutableStateOf<TextLayoutResult?>(null)}
                LaunchedEffect(start,layout){if(start>=0&&text.isNotEmpty()){layout?.let{val y=it.getCursorRect(start.coerceIn(0,text.length)).top.toInt();if(y<scroll.value||y+it.getCursorRect(start.coerceIn(0,text.length)).height>scroll.value+scroll.viewportSize)scroll.scrollTo((y-scroll.viewportSize/3).coerceIn(0,scroll.maxValue))}}}
                Text(annotated,color=ink,style=TextStyle(textDirection=if(book.origin.startsWith("Tanzil Quran Text"))androidx.compose.ui.text.style.TextDirection.ContentOrRtl else androidx.compose.ui.text.style.TextDirection.Content),fontFamily=if(serif)FontFamily.Serif else FontFamily.SansSerif,fontSize=font.sp,lineHeight=(font+spacing).sp,modifier=Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).pointerInput(text){detectTapGestures{pos->layout?.let{markOffset(it.getOffsetForPosition(pos).coerceIn(0,text.length))}}},onTextLayout={layout=it;onLines((0 until it.lineCount).map{line->it.getLineStart(line)})})
            }else if(bitmap!=null){
                val image=bitmap!!
                val imageModifier=Modifier.weight(1f).fillMaxWidth().clipToBounds().graphicsLayer{val scale=if(book.format=="pdf")pdfZoom.coerceIn(1f,4f)else 1f;scaleX=scale;scaleY=scale}
                val cropped=if(book.format=="pdf"&&(content?.pdfCount?:0)>0&&pdfCrop!=HayBookPdfCropPolicy.Crop())
                    HayBookPdfCropPolicy.geometry(image.width,image.height,pdfCrop) else null
                val comicCrop=if(book.format=="cbz"&&comicView.zoom>100)HayBookComicPolicy.geometry(image.width,image.height,comicView) else null
                if(comicCrop!=null){
                    val painter=remember(image,comicCrop){BitmapPainter(image.asImageBitmap(),srcOffset=IntOffset(comicCrop.x,comicCrop.y),srcSize=IntSize(comicCrop.width,comicCrop.height))}
                    Image(painter,"Çizgi roman sayfası • %${comicView.zoom}",imageModifier,contentScale=ContentScale.Fit)
                }else if(cropped!=null){
                    val painter=remember(image,cropped){BitmapPainter(image.asImageBitmap(),srcOffset=IntOffset(cropped.x,cropped.y),srcSize=IntSize(cropped.width,cropped.height))}
                    Image(painter,"Kitap sayfası • kenarlar kırpılmış",imageModifier,contentScale=ContentScale.Fit)
                }else Image(image.asImageBitmap(),"Kitap sayfası",imageModifier,contentScale=ContentScale.Fit)
            }
            else Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){Text(if(imageError)"Sayfa açılamadı" else if(content!=null&&index>=content.count)"" else "Sayfa yükleniyor…",color=ink,fontSize=12.sp)}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(if(marked)"◆ İşaretli" else "",color=ink,fontSize=9.sp);Text(if(index<(content?.count?:0))(index+1).toString()else "",color=ink,fontSize=10.sp)}
        }
        if(brightness<1f)Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=(1f-brightness)*.55f)))
    }
}
@Composable private fun HayBookAudio(book:HayBookRecord,resume:Long,foreground:Boolean,toggle:Int,pauseEpoch:Int,seek:Long,isCurrent:()->Boolean,onSeekHandled:()->Unit,onPosition:(Long)->Unit){
    val ctx=LocalContext.current
    val player=remember(book.id,book.file){ExoPlayer.Builder(ctx).build().apply{setMediaItem(MediaItem.fromUri(Uri.fromFile(File(book.file))));prepare();seekTo(resume)}}
    var playing by remember{mutableStateOf(false)}
    var pos by remember{mutableLongStateOf(resume)}
    var duration by remember{mutableLongStateOf(0)}
    var seekable by remember{mutableStateOf(false)}
    var actualSpeed by remember{mutableFloatStateOf(1f)}
    var audioNotice by remember{mutableStateOf("")}
    val current by rememberUpdatedState(isCurrent)
    val onSeekDone by rememberUpdatedState(onSeekHandled)
    val latestSeek by rememberUpdatedState(seek)
    var lastToggle by remember{mutableIntStateOf(toggle)}
    var lastPause by remember{mutableIntStateOf(pauseEpoch)}
    val updatePosition by rememberUpdatedState(onPosition)
    var audioError by remember(book.id){mutableStateOf("")}
    DisposableEffect(player){
        val listener=object:androidx.media3.common.Player.Listener{
            override fun onPlayerError(error:androidx.media3.common.PlaybackException){audioError=error.errorCodeName;playing=false;HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.HAYBOOK_AUDIO)}
            override fun onPlaybackParametersChanged(parameters:androidx.media3.common.PlaybackParameters){actualSpeed=parameters.speed}
            override fun onPlaybackStateChanged(state:Int){if(state==androidx.media3.common.Player.STATE_ENDED){playing=false;HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.HAYBOOK_AUDIO)}}
        }
        player.addListener(listener)
        onDispose{
            HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.HAYBOOK_AUDIO)
            player.removeListener(listener)
            if(current())updatePosition(player.currentPosition.coerceAtLeast(0))
            player.release()
        }
    }
    LaunchedEffect(foreground,playing){
        if(foreground&&playing&&current()){
            val mainHandler=android.os.Handler(android.os.Looper.getMainLooper())
            val granted=HayalAudioFocusCoordinator.request(
                context=ctx,
                owner=HayalAudioFocusCoordinator.Owner.HAYBOOK_AUDIO,
                onPause={mainHandler.post{player.playWhenReady=false;playing=false}},
                onDuck={vol->mainHandler.post{player.volume=vol.coerceIn(0f,1f)}}
            )
            if(granted){
                audioError=""
                player.volume=1f
                player.playWhenReady=true
            }else{
                audioError="Ses odağı alınamadı; diğer ses kaynağını durdurup tekrar dene."
                player.playWhenReady=false
                playing=false
            }
        }else{
            player.playWhenReady=false
            HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.HAYBOOK_AUDIO)
        }
    }
    LaunchedEffect(toggle){if(toggle!=lastToggle){lastToggle=toggle;if(current())playing=if(toggle<0)false else !playing}}
    LaunchedEffect(pauseEpoch){if(pauseEpoch!=lastPause){lastPause=pauseEpoch;player.playWhenReady=false;playing=false;if(current())updatePosition(player.currentPosition.coerceAtLeast(0))}}
    fun seekActual(target:Long){
        if(!foreground||!current()||!player.isCurrentMediaItemSeekable||!HayBookAudioTimelinePolicy.duration(player.duration))return
        runCatching{player.seekTo(target.coerceIn(0,player.duration));audioNotice=""}.onFailure{audioNotice="Ses konumu değiştirilemedi."}
    }
    LaunchedEffect(seek,duration,seekable,foreground){
        if(seek>=0&&foreground&&current()&&seekable&&HayBookAudioTimelinePolicy.duration(duration)){
            seekActual(seek);onSeekDone()
        }
    }
    LaunchedEffect(player){
        while(true){
            pos=player.currentPosition.coerceAtLeast(0)
            duration=player.duration.coerceAtLeast(0)
            seekable=player.isCurrentMediaItemSeekable
            if(current())updatePosition(pos)
            if(latestSeek>=0&&player.playbackState==androidx.media3.common.Player.STATE_READY&&(!seekable||!HayBookAudioTimelinePolicy.duration(duration))&&current()){
                audioNotice="Sesli dosyada güvenilir süre veya zaman atlama desteği bulunamadı.";onSeekDone()
            }
            delay(1000)
        }
    }
    if(audioError.isNotBlank()){Text("Sesli kitap oynatılamadı: "+audioError,color=BookMuted,fontSize=11.sp);BookKey("Tekrar dene",Icons.Rounded.Refresh,Modifier.fillMaxWidth()){if(current()&&foreground){audioError="";player.prepare();playing=true}}}
    if(audioNotice.isNotBlank())Text(audioNotice,color=BookMuted,fontSize=11.sp)
    if(HayBookAudioTimelinePolicy.duration(duration))LinearProgressIndicator(progress={(pos.toFloat()/duration).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth(),color=BookGold)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        BookKey("−15 sn",Icons.Rounded.SkipPrevious,Modifier.weight(1f)){HayBookAudioTimelinePolicy.relative(pos.coerceIn(0,duration),-15000L,duration)?.let{seekActual(it)}}
        BookKey(if(playing)"Duraklat" else "Oynat",if(playing)Icons.Rounded.Pause else Icons.Rounded.PlayArrow,Modifier.weight(1f)){if(foreground&&current())playing=!playing}
        BookKey("+15 sn",Icons.Rounded.SkipNext,Modifier.weight(1f)){HayBookAudioTimelinePolicy.relative(pos.coerceIn(0,duration),15000L,duration)?.let{seekActual(it)}}
    }
    HayBookAudioTimeline(pos,duration,seekable,actualSpeed,foreground&&current(),onSeek={seekActual(it)},onSpeed={next->
        if(foreground&&current()&&next in HayBookAudioTimelinePolicy.speeds){
            runCatching{player.playbackParameters=androidx.media3.common.PlaybackParameters(next);audioNotice=""}
                .onFailure{audioNotice="Oynatma hızı değiştirilemedi."}
        }
    })

    HayBookMetadataChapters(player,book,pos,duration,seekable,foreground&&current(),isCurrent={foreground&&current()},onSeek={seekActual(it)})
}

/** Responsive live local translation preview, cancelled with the owning dialog. */
@Composable
private fun HayBookBilingualPreview(source:String,original:String,pageNumber:Int,active:Boolean,isCurrent:()->Boolean,ready:()->Boolean,onStart:()->Unit){
    val ctx=LocalContext.current
    val request=remember(source,original){HayBookBilingualPagePolicy.request(source,original)}
    val current by rememberUpdatedState(isCurrent)
    var attempt by remember(request){mutableIntStateOf(0)}
    var busy by remember(request){mutableStateOf(false)}
    var translated by remember(request){mutableStateOf<String?>(null)}
    var notice by remember(request){mutableStateOf("")}
    LaunchedEffect(request,attempt,active){
        if(!active){attempt=0;busy=false;translated=null;return@LaunchedEffect}
        if(request==null||attempt==0||!current())return@LaunchedEffect
        busy=true;notice="";translated=null
        try{
            val result=HayBookTranslation.bilingualPage(ctx,request)
            if(current())translated=result
        }catch(cancel:CancellationException){throw cancel}
        catch(e:Exception){if(current())notice="Çeviri tamamlanamadı; kaynak sayfa korunuyor."}
        finally{busy=false}
    }
    var paneSize by remember(request){mutableIntStateOf(14)}
    var stacked by remember(request){mutableStateOf(false)}
    Text("Kaynak sayfa $pageNumber • iki dilli önizleme",color=BookGold,fontSize=14.sp,fontWeight=FontWeight.Bold)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
        BookKey("A−",Icons.Rounded.Remove,Modifier.weight(1f)){paneSize=(paneSize-2).coerceAtLeast(12)}
        BookKey("A+",Icons.Rounded.Add,Modifier.weight(1f)){paneSize=(paneSize+2).coerceAtMost(28)}
        BookKey(if(stacked)"Alt alta" else "Ekrana göre",Icons.Rounded.MenuBook,Modifier.weight(1.5f),stacked){stacked=!stacked}
    }
    Text("Yalnız bu sayfa çevrilir. Orijinal dosya ve okuma konumu değişmez. Gerektiğinde yerel dil modeli indirilebilir.",color=BookMuted,fontSize=11.sp)
    if(request==null)Text("Farklı, desteklenen bir kaynak dili seçin veya daha kısa bir metin sayfası açın.",color=BookMuted)
    else BookKey(if(busy)"Çevriliyor…" else if(translated!=null)"Yeniden çevir" else "Bu sayfayı çevir",Icons.Rounded.Translate,Modifier.fillMaxWidth()){
        if(active&&!busy&&current()&&ready()){onStart();attempt++}
    }
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(notice.isNotBlank())Text(notice,color=BookGold,fontSize=12.sp)
    @Composable fun pane(title:String,body:String,modifier:Modifier){
        BookPanel(modifier){
            Text(title,color=BookGold,fontWeight=FontWeight.Bold,fontSize=13.sp)
            Column(Modifier.fillMaxWidth().heightIn(min=120.dp,max=230.dp).verticalScroll(rememberScrollState())){
                Text(body,color=BookInk,fontSize=paneSize.sp,lineHeight=(paneSize+6).sp)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()){
        if(maxWidth>=480.dp&&!stacked)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            pane("Özgün metin",original,Modifier.weight(1f))
            pane("Türkçe",translated?:"Henüz çevrilmedi.",Modifier.weight(1f))
        }else Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
            pane("Özgün metin",original,Modifier.fillMaxWidth())
            pane("Türkçe",translated?:"Henüz çevrilmedi.",Modifier.fillMaxWidth())
        }
    }
}

/** A targeted local SAF transfer; never creates a second book or sends it automatically. */
@Composable
private fun HayBookProgressTransferPanel(record:HayBookRecord,isCurrent:()->Boolean,onBeginApply:()->Boolean,onFinishApply:()->Unit){
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    val current by rememberUpdatedState(isCurrent)
    val beginApply by rememberUpdatedState(onBeginApply)
    val finishApply by rememberUpdatedState(onFinishApply)
    var busy by remember(record.id){mutableStateOf(false)}
    var includeNotes by remember(record.id){mutableStateOf(false)}
    var takePosition by remember(record.id){mutableStateOf(false)}
    var pendingExport by remember(record.id){mutableStateOf<Pair<HayBookLibrary.ProgressTransferLocal,Boolean>?>(null)}
    var pendingImport by remember(record.id){mutableStateOf(false)}
    var preview by remember(record.id){mutableStateOf<HayBookLibrary.ProgressTransferPlan?>(null)}
    var status by remember(record.id){mutableStateOf("")}
    val exportPicker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        val request=pendingExport;pendingExport=null
        if(uri!=null&&request!=null&&current()&&!busy){
            busy=true
            scope.launch{
                try{
                    val ok=withContext(Dispatchers.IO){HayBookLibrary.exportProgressTransfer(ctx,request.first,request.second,uri)}
                    if(current())status=if(ok)"İlerleme dosyası doğrulanarak kaydedildi." else "Kayıt değişti veya dosya doğrulanamadı."
                }finally{busy=false}
            }
        }
    }
    val importPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        val requested=pendingImport;pendingImport=false
        if(uri!=null&&requested&&current()&&!busy){
            busy=true;preview=null;takePosition=false
            scope.launch{
                try{
                    val plan=withContext(Dispatchers.IO){
                        val incoming=HayBookLibrary.readProgressTransfer(ctx,uri)?:return@withContext null
                        val local=HayBookLibrary.prepareProgressTransfer(ctx,record)?:return@withContext null
                        HayBookLibrary.progressPlan(local,incoming,false)
                    }
                    if(current()){preview=plan;status=if(plan!=null)"Aynı kitabın dosya özeti doğrulandı." else "Farklı kitap, geçersiz paket veya değişmiş kayıt."}
                }finally{busy=false}
            }
        }
    }
    BookPanel(Modifier.fillMaxWidth()){
        Text(record.title,color=BookGold,fontWeight=FontWeight.Bold,fontSize=15.sp)
        Text("Kitabın dosyasını değil, aynı baskı için konum ve yer işaretlerini aktarır. İstersen notlarını da ekle. Dosyayı yalnız tanıdığın cihazla paylaş.",color=BookMuted,fontSize=11.sp)
        BookKey("Özel notlarımı dosyaya dahil et",Icons.Rounded.EditNote,Modifier.fillMaxWidth(),includeNotes){if(!busy)includeNotes=!includeNotes}
        BookKey("İlerleme dosyasını hazırla",Icons.Rounded.Save,Modifier.fillMaxWidth()){
            if(!busy&&current()){
                busy=true;val shareNotes=includeNotes
                scope.launch{
                    try{
                        val local=withContext(Dispatchers.IO){HayBookLibrary.prepareProgressTransfer(ctx,record)}
                        if(current()){
                            if(local==null)status="Kitap veya okuma verileri doğrulanamadı."
                            else{pendingExport=local to shareNotes;exportPicker.launch("HayBook-ilerleme.hayprogress")}
                        }
                    }finally{busy=false}
                }
            }
        }
        BookKey("İlerleme dosyasını incele",Icons.Rounded.FolderOpen,Modifier.fillMaxWidth()){
            if(!busy&&current()){pendingImport=true;preview=null;importPicker.launch(arrayOf("application/json","text/plain","application/octet-stream"))}
        }
        preview?.let{candidate->
            Text("Yerel sayfa: ${candidate.expected.snapshot.position.page+1} • Gelen sayfa: ${candidate.incoming.position.page+1}",color=BookInk,fontSize=12.sp)
            Text("+${candidate.merged.marks.size-candidate.expected.snapshot.marks.size} yer imi • +${candidate.merged.notes.size-candidate.expected.snapshot.notes.size} not",color=BookGold,fontSize=12.sp)
            Text("Mevcut notlar ve silinmiş işaret kayıtları korunur. Varsayılan olarak yerel okuma konumu değişmez.",color=BookMuted,fontSize=11.sp)
            BookKey("Gelen okuma konumunu kullan",Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),takePosition){
                if(!busy&&current()){
                    val next=HayBookLibrary.progressPlan(candidate.expected,candidate.incoming,!takePosition)
                    if(next!=null){takePosition=!takePosition;preview=next}
                }
            }
            BookKey("Birleştirmeyi onayla",Icons.Rounded.Check,Modifier.fillMaxWidth()){
                if(!busy&&current()&&beginApply()){
                    busy=true
                    scope.launch(start=kotlinx.coroutines.CoroutineStart.UNDISPATCHED){
                        try{
                            val ok=withContext(Dispatchers.IO){HayBookLibrary.applyProgressTransfer(ctx,candidate)}
                            if(current()){status=if(ok)"İlerleme birleştirildi; kitap çoğaltılmadı." else "Kayıt değişti; dosyayı tekrar incele.";preview=null}
                        }finally{busy=false;finishApply()}
                    }
                }
            }
            BookKey("İçe aktarmadan vazgeç",Icons.Rounded.Close,Modifier.fillMaxWidth()){if(!busy)preview=null}
        }
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(status.isNotBlank())Text(status,color=BookGold,fontSize=12.sp)
    }
}

/** Non-destructive local reflow of one explicitly chosen PDF page. */
@Composable
private fun HayBookPdfReflowPreview(book:HayBookRecord,index:Int,active:Boolean,isCurrent:()->Boolean){
    val ctx=LocalContext.current
    val current by rememberUpdatedState(isCurrent)
    var ticket by remember(book.id,index){mutableIntStateOf(0)}
    var allowOcr by remember(book.id,index){mutableStateOf(false)}
    var running by remember(book.id,index){mutableStateOf(false)}
    var result by remember(book.id,index){mutableStateOf<HayBookPdfReflowPolicy.Page?>(null)}
    var notice by remember(book.id,index){mutableStateOf("")}
    var fontSize by remember(book.id,index){mutableIntStateOf(18)}
    var part by remember(result){mutableIntStateOf(0)}
    LaunchedEffect(ticket,book,index,active){
        if(!active){ticket=0;running=false;result=null;return@LaunchedEffect}
        if(ticket==0||!current())return@LaunchedEffect
        running=true;result=null;notice=""
        try{
            val page=HayBookTextExtraction.reflowPage(ctx,book,index,allowOcr)
            if(current()){result=page;notice=if(page==null)"Bu sayfada okunabilir metin bulunmadı. İstersen Latin OCR dene."else ""}
        }catch(cancel:CancellationException){throw cancel}
        catch(_:Exception){if(current())notice="PDF/OCR bileşenini ve kaynak dosyayı kontrol edin; özgün PDF korunuyor."}
        finally{running=false}
    }
    Text("PDF • Sayfa ${index+1}",color=BookGold,fontWeight=FontWeight.Bold,fontSize=15.sp)
    Text("Orijinal belge, okuma konumu ve kırpma ayarı değişmez. Bu ekranda seçili sayfayı yazı boyutuna göre oku.",color=BookMuted,fontSize=11.sp)
    BookKey("Sayfa metnini çıkar",Icons.Rounded.TextFields,Modifier.fillMaxWidth()){
        if(active&&!running&&current()){allowOcr=false;ticket++}
    }
    BookKey("Latin OCR ile dene",Icons.Rounded.TextFields,Modifier.fillMaxWidth()){
        if(active&&!running&&current()){allowOcr=true;ticket++}
    }
    if(running)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(notice.isNotBlank())Text(notice,color=BookMuted,fontSize=12.sp)
    result?.let{page->
        Text(if(page.source==HayBookPdfReflowPolicy.Source.EMBEDDED)"PDF içindeki metin"else"Latin OCR • tanıma hatası olabilir",color=BookGold,fontSize=12.sp)
        val parts=remember(page.text){HayBookReaderNavigationPolicy.parts(page.text)}
        val selected=part.coerceIn(0,parts.lastIndex)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            BookKey("A−",Icons.Rounded.Remove,Modifier.weight(1f)){fontSize=(fontSize-2).coerceAtLeast(14)}
            Text("$fontSize sp",color=BookMuted,modifier=Modifier.align(Alignment.CenterVertically))
            BookKey("A+",Icons.Rounded.Add,Modifier.weight(1f)){fontSize=(fontSize+2).coerceAtMost(32)}
        }
        key(page.index,selected){
            Column(Modifier.fillMaxWidth().heightIn(max=300.dp).verticalScroll(rememberScrollState())){
                Text(parts[selected],color=BookInk,fontSize=fontSize.sp,lineHeight=(fontSize+7).sp)
            }
        }
        if(parts.size>1){
            Text("Metin bölümü ${selected+1}/${parts.size}",color=BookMuted,fontSize=11.sp)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                if(selected>0)BookKey("Önceki",Icons.Rounded.ChevronLeft,Modifier.weight(1f)){part=selected-1}
                if(selected<parts.lastIndex)BookKey("Sonraki",Icons.Rounded.ChevronRight,Modifier.weight(1f)){part=selected+1}
            }
        }
    }
}
