@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.hayalos.launcher

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.extractor.metadata.Chapter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

private fun hayBookOutlineOwner(ctx:Context)=HayalSections.enabled(ctx,"book")&&AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN
private fun hayBookOutlineLocalFile(ctx:Context,book:HayBookRecord,max:Long):File?=runCatching{
    if(!hayBookOutlineOwner(ctx)||HayBookLibrary.books(ctx).singleOrNull{it.id==book.id}!=book)return@runCatching null
    val base=File(ctx.filesDir,"haybook")
    if(Files.isSymbolicLink(base.toPath()))return@runCatching null
    val root=base.canonicalFile
    if(root.parentFile!=ctx.filesDir.canonicalFile)return@runCatching null
    val selected=File(book.file)
    val file=selected.canonicalFile
    if(Files.isSymbolicLink(selected.toPath())||!file.toPath().startsWith(root.toPath())||file==root||
        !file.isFile||file.length() !in 1L..max)return@runCatching null
    file
}.getOrNull()

internal object HayBookPdfOutline {
    enum class State { READY, NEEDS_COMPONENT, UNAVAILABLE, INVALID_DOCUMENT, DENIED }
    data class Result(val state:State,val outline:HayBookPdfOutlinePolicy.Outline?=null,val fileLength:Long=0,val modifiedAt:Long=0)
    fun stillCurrent(ctx:Context,book:HayBookRecord,result:Result):Boolean {
        val file=hayBookOutlineLocalFile(ctx,book,120L*1024*1024)?:return false
        return result.state==State.READY&&file.length()==result.fileLength&&file.lastModified()==result.modifiedAt
    }
    suspend fun read(ctx:Context,book:HayBookRecord,current:()->Boolean):Result=withContext(Dispatchers.IO){
        if(book.format!="pdf"||!hayBookOutlineOwner(ctx)||!current())return@withContext Result(State.DENIED)
        if(!HayalComponents.pdfOutlineAvailable(ctx))return@withContext Result(State.NEEDS_COMPONENT)
        val file=hayBookOutlineLocalFile(ctx,book,120L*1024*1024)?:return@withContext Result(State.INVALID_DOCUMENT)
        val size=file.length();val modified=file.lastModified()
        try{
            val actual=HayBookLibrary.load(book).pdfCount
            if(actual !in 1..100_000)return@withContext Result(State.INVALID_DOCUMENT)
            coroutineContext.ensureActive()
            if(!hayBookOutlineOwner(ctx)||!current())return@withContext Result(State.DENIED)
            val raw=HayalBinding.pdfText(ctx).use{binding->
                val session=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY).use{binding.api.openDocument(it)}
                try{
                    if(binding.api.pageCount(session)!=actual)error("Page count mismatch")
                    coroutineContext.ensureActive()
                    binding.api.outlineDocument(session)
                }finally{runCatching{binding.api.closeDocument(session)}}
            }
            coroutineContext.ensureActive()
            if(!current()||!hayBookOutlineOwner(ctx)||file.length()!=size||file.lastModified()!=modified||
                hayBookOutlineLocalFile(ctx,book,120L*1024*1024)!=file)return@withContext Result(State.DENIED)
            val outline=HayBookPdfOutlinePolicy.decode(raw,actual)?:return@withContext Result(State.UNAVAILABLE)
            Result(State.READY,outline,size,modified)
        }catch(cancel:CancellationException){throw cancel}
        catch(_:android.os.RemoteException){Result(if(HayalComponents.pdfOutlineAvailable(ctx))State.UNAVAILABLE else State.NEEDS_COMPONENT)}
        catch(_:Exception){Result(State.UNAVAILABLE)}
    }
}

/** Explicit local PDF outline request; not a page-number guess or an action/URL launcher. */
@Composable
internal fun HayBookPdfOutlinePanel(book:HayBookRecord,active:Boolean,isCurrent:()->Boolean,onPage:(Int)->Unit) {
    val context=LocalContext.current
    val palette=LocalHayBookPalette.current
    val current by rememberUpdatedState(isCurrent)
    val latestOpen by rememberUpdatedState(onPage)
    fun allowed()=active&&current()&&hayBookOutlineOwner(context)
    var ticket by remember(book.id,book.file){mutableIntStateOf(0)}
    var running by remember(book.id,book.file){mutableStateOf(false)}
    var result by remember(book.id,book.file){mutableStateOf<HayBookPdfOutline.Result?>(null)}
    var pageGroup by remember(book.id,book.file,result){mutableIntStateOf(0)}
    var componentReady by remember(book.id,book.file){mutableStateOf(HayalComponents.pdfOutlineAvailable(context))}
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycle,book.id,book.file){
        val listener=androidx.lifecycle.LifecycleEventObserver{_,event->
            if(event==androidx.lifecycle.Lifecycle.Event.ON_RESUME)componentReady=HayalComponents.pdfOutlineAvailable(context)
        }
        lifecycle.lifecycle.addObserver(listener)
        onDispose{lifecycle.lifecycle.removeObserver(listener)}
    }
    LaunchedEffect(ticket,book,active,componentReady){
        if(!allowed()){running=false;result=null;ticket=0;return@LaunchedEffect}
        if(ticket==0||!componentReady)return@LaunchedEffect
        running=true;result=null
        try{
            val next=HayBookPdfOutline.read(context,book){current()&&active}
            if(allowed())result=next
        }finally{running=false}
    }
    Text("PDF • Belgenin içindekileri",color=palette.accent,fontWeight=FontWeight.Bold)
    Text("Yalnız PDF içine gerçekten eklenmiş başlık ve yerel sayfa bağlantıları. Belge değişmez; internet veya harici PDF eylemi açılmaz.",
        color=palette.muted,fontSize=11.sp)
    if(!allowed()) {Text("Ana kullanıcı ve açık PDF gerekli.",color=palette.muted,fontSize=11.sp);return}
    if(!componentReady||result?.state==HayBookPdfOutline.State.NEEDS_COMPONENT){
        Text("İçindekiler için imzalı PDF bileşeni v3 gerekir. v2 metin çıkarma için kullanılmaya devam edebilir.",
            color=palette.muted,fontSize=12.sp)
        BookKey("PDF v3 bileşenini kur / güncelle",Icons.Rounded.Download,Modifier.fillMaxWidth(),contentId="book_pdf_outline_component"){
            if(allowed())HayalComponents.openInstaller(context,HayalComponent.PDF)
        }
        BookKey("Bileşeni yeniden denetle",Icons.Rounded.Refresh,Modifier.fillMaxWidth(),contentId="book_pdf_outline_recheck"){
            if(allowed()){componentReady=HayalComponents.pdfOutlineAvailable(context);if(componentReady){result=null;ticket=0}}
        }
        return
    }
    BookKey(if(running)"İçindekiler okunuyor…" else "Belgenin içindekilerini oku",Icons.Rounded.MenuBook,Modifier.fillMaxWidth(),contentId="book_pdf_outline_read"){
        if(allowed()&&!running){ticket++;pageGroup=0}
    }
    val report=result
    if(report!=null&&report.state!=HayBookPdfOutline.State.READY){
        Text(when(report.state){
            HayBookPdfOutline.State.INVALID_DOCUMENT->"Bu PDF okunamadı veya güvenli sınırların dışında."
            HayBookPdfOutline.State.DENIED->"Belge veya erişim değişti; işlem iptal edildi."
            else->"PDF içindekileri alınamadı. Belgenin yapısı veya bileşen sürümü desteklenmiyor."
        },color=palette.muted,fontSize=11.sp)
    }
    val selectedReport=report?:return
    val outline=selectedReport.outline?:return
    if(outline.entries.isEmpty())Text(if(outline.partial||outline.skipped>0)"Geçerli yerel başlık hedefi alınamadı; bazı girdiler çözülemedi veya sınırlandırıldı."
        else "Bu PDF belgesine içindekiler eklenmemiş.",color=palette.muted,fontSize=12.sp)
    else {
        Text("${outline.entries.size} gerçek başlık • ${outline.pageCount} sayfa" +
            if(outline.partial||outline.skipped>0)" • Kısmi; geçersiz/harici girdiler atlandı (${outline.skipped})." else "",
            color=palette.muted,fontSize=11.sp)
        val groups=outline.entries.chunked(10)
        val selected=pageGroup.coerceIn(0,groups.lastIndex)
        groups[selected].forEachIndexed{index,entry->
            Row(Modifier.fillMaxWidth().padding(start=(entry.depth.coerceAtMost(6)*4).dp)){
                BookKey(entry.title+" • "+(entry.page+1),Icons.Rounded.ArrowForward,Modifier.weight(1f),
                    contentId="book_pdf_outline_${selected}_$index"){
                    if(allowed()&&entry.page in 0 until outline.pageCount&&HayBookPdfOutline.stillCurrent(context,book,selectedReport))latestOpen(entry.page)
                    else result=HayBookPdfOutline.Result(HayBookPdfOutline.State.DENIED)
                }
            }
        }
        if(groups.size>1)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            BookKey("Önceki",Icons.Rounded.ChevronLeft,Modifier.weight(1f),contentId="book_pdf_outline_prev"){pageGroup=(selected-1).coerceAtLeast(0)}
            Text("${selected+1}/${groups.size}",color=palette.muted,fontSize=11.sp)
            BookKey("Sonraki",Icons.Rounded.ChevronRight,Modifier.weight(1f),contentId="book_pdf_outline_next"){pageGroup=(selected+1).coerceAtMost(groups.lastIndex)}
        }
    }
}

/** Chapter entries are taken from actual Media3 selected audio track metadata. No second player,
 * content scan, network call, fabricated chapter or change to playback request. */
private fun metadataChapters(player:Player,book:HayBookRecord):HayBookMetadataChapterPolicy.Result {
    val none=HayBookMetadataChapterPolicy.Result(emptyList(),false)
    return runCatching{
        if(player.applicationLooper!=android.os.Looper.myLooper()||
            player.currentMediaItem?.localConfiguration?.uri!=Uri.fromFile(File(book.file))||
            !HayBookAudioTimelinePolicy.duration(player.duration))return@runCatching none
        val timeline=player.currentTimeline
        val index=player.currentMediaItemIndex
        if(timeline.isEmpty||index !in 0 until timeline.windowCount)return@runCatching none
        val window=timeline.getWindow(index,Timeline.Window())
        if(window.firstPeriodIndex!=window.lastPeriodIndex||window.positionInFirstPeriodUs<0)return@runCatching none
        val offset=window.positionInFirstPeriodUs/1000L
        val rows=ArrayList<HayBookMetadataChapterPolicy.Raw>()
        var traversed=0;var partial=false
        outer@ for(group in player.currentTracks.groups){
            if(++traversed>2048){partial=true;break}
            if(group.type!=C.TRACK_TYPE_AUDIO||!group.isSelected)continue
            for(track in 0 until group.length){
                if(++traversed>2048){partial=true;break@outer}
                if(!group.isTrackSelected(track))continue
                val metadata=group.getTrackFormat(track).metadata?:continue
                for(n in 0 until metadata.length()){
                    if(++traversed>2048||rows.size>=HayBookMetadataChapterPolicy.MAX_ENTRIES){partial=true;break@outer}
                    val item=metadata.get(n) as? Chapter?:continue
                    rows.add(HayBookMetadataChapterPolicy.Raw(item.startTimeMs,item.endTimeMs.takeIf{it!=C.TIME_UNSET},
                        item.title?.value,item.isHidden))
                }
            }
        }
        val verified=HayBookMetadataChapterPolicy.normalize(rows,player.duration,offset)
        verified.copy(partial=verified.partial||partial)
    }.getOrDefault(none)
}

@Composable
internal fun HayBookMetadataChapters(player:Player,book:HayBookRecord,position:Long,duration:Long,seekable:Boolean,
    active:Boolean,isCurrent:()->Boolean,onSeek:(Long)->Unit) {
    val context=LocalContext.current
    val palette=LocalHayBookPalette.current
    val current by rememberUpdatedState(isCurrent)
    val latestSeek by rememberUpdatedState(onSeek)
    val owner=hayBookOutlineOwner(context)
    val ready=remember(book.id,book.file,active,owner){active&&owner&&hayBookOutlineLocalFile(context,book,150L*1024*1024)!=null&&HayBookLibrary.isAudio(book)}
    fun allowed()=active&&current()&&hayBookOutlineOwner(context)&&ready
    val empty=HayBookMetadataChapterPolicy.Result(emptyList(),false)
    var result by remember(player,book.id,book.file,active){mutableStateOf(empty)}
    var listPage by remember(player,book.id,result){mutableIntStateOf(0)}
    DisposableEffect(player,book.id,book.file,active,ready){
        if(!allowed()){result=empty;onDispose{}}
        else{
            fun refresh(){result=if(allowed())metadataChapters(player,book)else empty}
            val listener=object:Player.Listener{
                override fun onEvents(player:Player,events:Player.Events){
                    if(events.containsAny(Player.EVENT_TRACKS_CHANGED,Player.EVENT_TIMELINE_CHANGED,
                        Player.EVENT_MEDIA_ITEM_TRANSITION,Player.EVENT_PLAYBACK_STATE_CHANGED))refresh()
                }
            }
            player.addListener(listener);refresh()
            onDispose{player.removeListener(listener)}
        }
    }
    LaunchedEffect(player,book.id,duration,active,ready){
        result=if(allowed())metadataChapters(player,book)else empty
    }
    if(!allowed())return
    Text("Dosyadaki gerçek bölümler",color=palette.accent,fontWeight=FontWeight.Bold)
    val entries=result.entries
    if(entries.isEmpty()){
        Text(if(result.partial)"Bölüm metadata'sı sınırlandırıldı veya çakışıyor."else
            "Bu sesli kitapta doğrulanmış bölüm metadata'sı bulunamadı. Zaman çizelgesini kullanabilirsin.",color=palette.muted,fontSize=11.sp)
        return
    }
    val canSeek=allowed()&&seekable&&HayBookAudioTimelinePolicy.duration(duration)
    fun go(row:HayBookMetadataChapterPolicy.Chapter){
        if(canSeek&&allowed()&&player.isCurrentMediaItemSeekable&&row in metadataChapters(player,book).entries)latestSeek(row.start)
    }
    HayBookMetadataChapterPolicy.current(entries,position)?.let{row->
        Text("Şu an: "+(row.title?:"Başlık yok"),color=palette.ink,fontSize=12.sp)
    }
    Text("${entries.size} gerçek bölüm işareti"+if(result.partial)" • Kısmi metadata"else"",color=palette.muted,fontSize=11.sp)
    if(!canSeek)Text("Bölümlere atlama, gerçek seek desteği doğrulandığında açılır.",color=palette.muted,fontSize=11.sp)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        HayBookMetadataChapterPolicy.previous(entries,position)?.let{row->
            BookKey("Önceki / başa",Icons.Rounded.SkipPrevious,Modifier.weight(1f),contentId="book_chapter_previous"){go(row)}
        }
        HayBookMetadataChapterPolicy.next(entries,position)?.let{row->
            BookKey("Sonraki bölüm",Icons.Rounded.SkipNext,Modifier.weight(1f),contentId="book_chapter_next"){go(row)}
        }
    }
    val groups=entries.chunked(8)
    val selected=listPage.coerceIn(0,groups.lastIndex)
    groups[selected].forEach{row->
        BookKey((row.title?:"Başlık yok")+" • "+HayBookAudioTimelinePolicy.clock(row.start),Icons.Rounded.PlayArrow,Modifier.fillMaxWidth(),
            contentId="book_chapter_${row.start}"){go(row)}
    }
    if(groups.size>1)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        BookKey("Önceki liste",Icons.Rounded.ChevronLeft,Modifier.weight(1f),contentId="book_chapter_list_prev"){listPage=(selected-1).coerceAtLeast(0)}
        Text("${selected+1}/${groups.size}",color=palette.muted,fontSize=11.sp)
        BookKey("Sonraki liste",Icons.Rounded.ChevronRight,Modifier.weight(1f),contentId="book_chapter_list_next"){listPage=(selected+1).coerceAtMost(groups.lastIndex)}
    }
}
