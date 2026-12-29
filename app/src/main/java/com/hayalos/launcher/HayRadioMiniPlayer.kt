@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package com.hayalos.launcher

import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.*
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.common.Metadata
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

/** In-process session: plays across HayalOS sections, never outside the visible launcher.
 * Source credentials stay in memory and are never sent to a remote status or MediaSession. */
internal object HayRadioMini {
    private const val FILE = "haytv_radio_mini"
    private var ctx: Context? = null
    private var player: ExoPlayer? = null
    private var session: MediaSession? = null
    private var playlist = emptyList<IptvEntry>()
    private var sessionCatalog = emptyList<IptvEntry>()
    private data class SavedQueue(val name:String,val keys:List<String>)
    private const val SAVED_QUEUES="saved_queues_v1"
    private const val MAX_SAVED_QUEUES=8
    private const val MAX_QUEUE_ITEMS=256
    private var sources = emptyMap<String,IptvSource>()
    var entry by mutableStateOf<IptvEntry?>(null)
        private set
    var nowPlaying by mutableStateOf("")
        private set
    var status by mutableStateOf("")
        private set
    var playing by mutableStateOf(false)
        private set
    var requested by mutableStateOf(false)
        private set
    var volume by mutableFloatStateOf(1f)
        private set
    var muted by mutableStateOf(false)
        private set
    var night by mutableStateOf(false)
        private set
    var placement by mutableStateOf("bottom")
        private set
    var collapsed by mutableStateOf(false)
        private set
    var autoCollapse by mutableStateOf(false)
        private set
    var favorite by mutableStateOf(false)
        private set
    var sleepRemainingSeconds by mutableLongStateOf(0L)
        private set
    private var gain = 1f
    private var placementThemeId = "midnight"
    var audioSessionId by mutableIntStateOf(0)
        private set
    var audioChannels by mutableIntStateOf(0)
        private set
    var trackArtist by mutableStateOf("")
        private set
    var trackAlbum by mutableStateOf("")
        private set
    var trackTitle by mutableStateOf("")
        private set
    var sleepUntil by mutableLongStateOf(0L)
        private set

    private fun prefs(context:Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private fun permitted(context: Context, item: IptvEntry, source: IptvSource?, savedSources:List<IptvSource> = IptvVault.load(context)): Boolean {
        if (!HayalSections.enabled(context,"player") || AdvancedPrefs.get(context).profile != HayalProfile.MAIN) return false
        if (!hayRadioKind(item.kind,item.group,item.sourceId,url=item.streamUrl) || source == null) return false
        if (source.type in setOf("stalker","stremio") || !item.sourceCommand.isBlank()) return false
        if (item.sourceId + "|" + item.id in context.getSharedPreferences("haytv_player", Context.MODE_PRIVATE)
                .getStringSet("locked_channels", emptySet()).orEmpty()) return false
        val builtIn = HAYALOS_BUILTIN_IPTV_SOURCES.firstOrNull { it.id == source.id }
        if (builtIn != null) { if (!HayTvSourceConsent.builtInAllowed(context,builtIn)) return false }
        else if (savedSources.none { it == source }) return false
        val uri = runCatching { java.net.URI(item.streamUrl) }.getOrNull() ?: return false
        return uri.scheme?.lowercase() in setOf("http","https") && !uri.host.isNullOrBlank()
    }

    fun eligible(context: Context, item: IptvEntry, source: IptvSource?) = permitted(context,item,source)

    /** The full Player is paused and audio focus released BEFORE starting this session. */
    fun open(context: Context, selected: IptvEntry, entries: List<IptvEntry>, sourceList: List<IptvSource>, level: Float, isMuted:Boolean): Boolean {
        val mapping=sourceList.associateBy { it.id }
        if (!permitted(context,selected,mapping[selected.sourceId])) return false
        close()
        ctx=context.applicationContext
        sources=mapping
        val saved=IptvVault.load(context)
        playlist=(entries+selected).distinctBy { it.sourceId+"|"+it.id }.filter { permitted(context,it,mapping[it.sourceId],saved) }
        sessionCatalog=playlist
        placement=HayRadioMiniPolicy.position(prefs(context).getString("placement","bottom"))
        night=prefs(context).getBoolean("night",false)
        autoCollapse=prefs(context).getBoolean("auto_collapse",false)
        collapsed=false
        volume=level.coerceIn(0f,1f);muted=isMuted
        select(selected,true)
        return entry != null
    }

    private fun activeAllowed(): Boolean {
        val context=ctx ?: return false
        val item=entry ?: return false
        return permitted(context,item,sources[item.sourceId])
    }

    private fun select(item: IptvEntry, autoPlay:Boolean) {
        val context=ctx ?: return
        val source=sources[item.sourceId] ?: return
        if (!permitted(context,item,source)) { close(); return }
        releasePlayer()
        entry=item; nowPlaying="";trackArtist="";trackAlbum="";trackTitle="";audioChannels=0; status="Bağlanıyor"; playing=false;requested=autoPlay
        favorite=IptvVault.isFavorite(IptvVault.favorites(context),item.id,item.sourceId)
        val timeout=source.timeoutSeconds.coerceIn(5,60)*1000
        val http=DefaultHttpDataSource.Factory()
            .setUserAgent(source.userAgent.ifBlank{"HayalOS/4.4.0 (Android TV)"})
            .setConnectTimeoutMs(timeout).setReadTimeoutMs(timeout)
            .setDefaultRequestProperties(IptvRepository.requestHeaders(source))
        val exo=runCatching {
            ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context,http)))
                .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),false)
                .setHandleAudioBecomingNoisy(true).build()
        }.getOrElse { status="Radyo oluşturulamadı"; requested=false;publish();return }
        player=exo
        audioSessionId=exo.audioSessionId
        exo.addListener(object:Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId:Int){if(player===exo)HayRadioMini.audioSessionId=audioSessionId}
            override fun onTracksChanged(tracks:Tracks){
                if(player!==exo)return
                audioChannels=tracks.groups.asSequence().filter{it.type==C.TRACK_TYPE_AUDIO}
                    .flatMap{group->(0 until group.length).asSequence().filter{group.isTrackSelected(it)}.map{group.getTrackFormat(it).channelCount}}
                    .firstOrNull{it in 1..8}?:0
            }
            override fun onMediaMetadataChanged(metadata:androidx.media3.common.MediaMetadata){
                if(player!==exo)return
                trackArtist=metadata.artist?.toString()?.trim()?.take(120).orEmpty()
                trackAlbum=metadata.albumTitle?.toString()?.trim()?.take(120).orEmpty()
                trackTitle=metadata.title?.toString()?.trim()?.take(160).orEmpty()
                if(nowPlaying.isBlank())nowPlaying=listOf(trackArtist,trackTitle).filter{it.isNotBlank()}.joinToString(" • ")
                publish()
            }
            override fun onIsPlayingChanged(isPlaying:Boolean) { if(player===exo){playing=isPlaying;publish()} }
            override fun onPlaybackStateChanged(playbackState:Int) {
                if(player!==exo)return
                status=when(playbackState){Player.STATE_BUFFERING->"Bağlanıyor";Player.STATE_READY->"";Player.STATE_ENDED->"Yayın bitti";else->status}
                if(playbackState==Player.STATE_ENDED) { requested=false;pause() }
                publish()
            }
            override fun onPlayerError(error:PlaybackException){if(player===exo){pause();status="Radyo oynatılamadı • yeniden dene";publish()}}
            override fun onPlayWhenReadyChanged(playWhenReady:Boolean, reason:Int){if(player===exo){requested=playWhenReady;publish()}}
            override fun onMetadata(metadata:Metadata) {
                if(player!==exo)return
                for(i in 0 until metadata.length()) {
                    val title=(metadata.get(i) as? IcyInfo)?.title?.trim()?.take(160).orEmpty()
                    if(title.isNotBlank()){
                        if(nowPlaying!=title&&trackTitle.isNotBlank()&&title!=trackTitle&&title!=listOf(trackArtist,trackTitle).filter{it.isNotBlank()}.joinToString(" • ")){
                            trackArtist="";trackAlbum="";trackTitle=""
                        }
                        nowPlaying=title;publish();break
                    }
                }
            }
        })
        val path=item.streamUrl.substringBefore('?').lowercase()
        val media=MediaItem.Builder().setUri(item.streamUrl).setMediaId(item.sourceId+"|"+item.id).apply {
            if(path.endsWith(".m3u8")||source.type=="hls")setMimeType(MimeTypes.APPLICATION_M3U8)
            else if(path.endsWith(".mpd")||source.type=="dash")setMimeType(MimeTypes.APPLICATION_MPD)
        }.build()
        val prepared=runCatching { exo.setMediaItem(media);exo.prepare();applyVolume() }.isSuccess
        if(!prepared){releasePlayer();requested=false;status="Radyo hazırlanamadı";publish();return}
        if(autoPlay)play() else publish()
    }

    fun play() {
        val context=ctx ?: return
        if(!activeAllowed()){close();return}
        val selected=entry ?: return
        val exo=player ?: run { select(selected,true);return }
        gain=1f
        val granted=HayalAudioFocusCoordinator.request(context,HayalAudioFocusCoordinator.Owner.RADIO_MINI,
            onPause={requested=false;player?.pause();publish()},onDuck={gain=it;applyVolume();publish()})
        if(!granted){status="Ses odağı alınamadı";requested=false;publish();return}
        requested=true
        if(exo.playbackState==Player.STATE_IDLE||exo.playbackState==Player.STATE_ENDED)exo.prepare()
        applyVolume();exo.play();publish()
    }
    fun pause(){requested=false;player?.pause();HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.RADIO_MINI);publish()}
    fun toggle(){if(requested)pause() else play()}
    private fun queueKey(item:IptvEntry)=item.sourceId+"|"+item.id
    /** Only entries still permitted are visible or selectable; queue is session-local. */
    fun allowedQueue():List<IptvEntry>{
        val context=ctx?:return emptyList()
        if(!activeAllowed())return emptyList()
        val saved=IptvVault.load(context)
        return playlist.filter{permitted(context,it,sources[it.sourceId],saved)}
    }
    fun chooseStation(key:String):Boolean{
        if(!activeAllowed()){close();return false}
        val target=allowedQueue().firstOrNull{queueKey(it)==key}?:return false
        if(entry?.let(::queueKey)!=key)select(target,true)
        return true
    }
    fun moveQueuedStation(key:String,delta:Int){
        if(!activeAllowed()){close();return}
        val allowed=allowedQueue()
        val index=allowed.indexOfFirst{queueKey(it)==key}
        playlist = HayRadioMiniPolicy.moveQueue(allowed,index,delta)
    }
    fun removeQueuedStation(key:String){
        if(!activeAllowed()){close();return}
        if(entry?.let(::queueKey)==key)return
        playlist=allowedQueue().filterNot{queueKey(it)==key}
    }
    private fun loadSavedQueues(context:Context):List<SavedQueue>{
        val raw=prefs(context).getString(SAVED_QUEUES,null)?:return emptyList()
        if(raw.length>150_000)return emptyList()
        return runCatching{
            val array=org.json.JSONArray(raw)
            (0 until minOf(array.length(),MAX_SAVED_QUEUES)).mapNotNull{position->
                val row=array.optJSONObject(position)?:return@mapNotNull null
                val name=row.optString("name").takeIf{it.isNotBlank()&&it.length<=40&&it.none(Char::isISOControl)}?:return@mapNotNull null
                val items=row.optJSONArray("keys")?:return@mapNotNull null
                if(items.length() !in 1..MAX_QUEUE_ITEMS)return@mapNotNull null
                val keys=(0 until items.length()).map{items.optString(it)}.filter{it.matches(Regex("[0-9a-f]{64}"))}.distinct()
                if(keys.isEmpty())null else SavedQueue(name,keys)
            }.distinctBy{it.name.lowercase(java.util.Locale.ROOT)}
        }.getOrDefault(emptyList())
    }
    private fun writeSavedQueues(context:Context,queues:List<SavedQueue>):Boolean {
        val array=org.json.JSONArray()
        queues.forEach{queue->array.put(org.json.JSONObject().put("name",queue.name).put("keys",org.json.JSONArray(queue.keys)))}
        return prefs(context).edit().putString(SAVED_QUEUES,array.toString()).commit()
    }
    fun savedQueueNames():List<String>{
        val context=ctx?:return emptyList()
        if(!activeAllowed())return emptyList()
        return loadSavedQueues(context).map{it.name}
    }
    fun saveQueue(rawName:String):String {
        if(!activeAllowed()){close();return "Radyo oturumu kapalı."}
        val context=ctx?:return "Radyo oturumu kapalı."
        val name=rawName.trim()
        if(name.isBlank()||name.length>40||name.any(Char::isISOControl))return "1–40 karakterlik bir ad girin."
        val queues=loadSavedQueues(context)
        if(queues.any{it.name.equals(name,true)})return "Bu ad zaten var; başka ad girin."
        if(queues.size>=MAX_SAVED_QUEUES)return "8 kayıt sınırına ulaşıldı."
        val items=allowedQueue()
        if(items.size !in 1..MAX_QUEUE_ITEMS)return "1–256 istasyonluk sıra kaydedilebilir."
        val keys=items.map{HayRadioMiniPolicy.savedStationKey(it.sourceId,it.id)}
        return if(writeSavedQueues(context,queues+SavedQueue(name,keys)))"Sıra kaydedildi • ${keys.size} istasyon" else "Sıra kaydedilemedi."
    }
    fun restoreSavedQueue(name:String):String {
        if(!activeAllowed()){close();return "Radyo oturumu kapalı."}
        val context=ctx?:return "Radyo oturumu kapalı."
        val queue=loadSavedQueues(context).firstOrNull{it.name==name}?:return "Kayıt bulunamadı."
        val active=entry?:return "Radyo oturumu kapalı."
        val saved=IptvVault.load(context)
        val allowed=sessionCatalog.filter{permitted(context,it,sources[it.sourceId],saved)}
        val key:(IptvEntry)->String={HayRadioMiniPolicy.savedStationKey(it.sourceId,it.id)}
        val restored=HayRadioMiniPolicy.restoreQueue(queue.keys,allowed,key(active),key)
        if(restored.isEmpty())return "Bu kaynakta kayıtlı istasyon bulunamadı. Sıra değişmedi."
        val matched=restored.count{key(it) in queue.keys}
        playlist=restored
        return "Sıra yüklendi • $matched eşleşme, ${queue.keys.size-matched} erişilemeyen; mevcut yayın korunur."
    }
    fun deleteSavedQueue(name:String):String {
        if(!activeAllowed()){close();return "Radyo oturumu kapalı."}
        val context=ctx?:return "Radyo oturumu kapalı."
        val queues=loadSavedQueues(context)
        if(queues.none{it.name==name})return "Kayıt bulunamadı."
        return if(writeSavedQueues(context,queues.filterNot{it.name==name}))"Kayıt kaldırıldı." else "Kayıt kaldırılamadı."
    }
    fun availableToAdd():List<IptvEntry>{
        val context=ctx?:return emptyList()
        if(!activeAllowed())return emptyList()
        val saved=IptvVault.load(context)
        val existing=allowedQueue().map(::queueKey).toSet()
        return sessionCatalog.filter{queueKey(it) !in existing && permitted(context,it,sources[it.sourceId],saved)}
    }
    fun addQueuedStation(key:String):Boolean {
        if(!activeAllowed()){close();return false}
        val target=availableToAdd().firstOrNull{queueKey(it)==key}?:return false
        playlist=allowedQueue()+target
        return true
    }
    fun resetSessionQueue(){
        if(!activeAllowed()){close();return}
        val context=ctx?:return
        val saved=IptvVault.load(context)
        playlist=sessionCatalog.filter{permitted(context,it,sources[it.sourceId],saved)}
    }
    fun step(delta:Int){
        if(!activeAllowed()){close();return}
        val context=ctx ?: return
        val current=entry ?: return
        val saved=IptvVault.load(context)
        val allowed=playlist.filter { permitted(context,it,sources[it.sourceId],saved) }
        val index=allowed.indexOfFirst{it.id==current.id&&it.sourceId==current.sourceId}
        val next=HayRadioMiniPolicy.step(index,delta,allowed.size)
        if(next>=0)select(allowed[next],true) else close()
    }
    fun changeVolume(value:Float){volume=value.coerceIn(0f,1f);muted=false;applyVolume();publish()}
    fun adjust(delta:Float)=changeVolume(volume+delta)
    fun changeCollapsed(value:Boolean){collapsed=value}
    fun changeAutoCollapse(value:Boolean){autoCollapse=value;ctx?.let{prefs(it).edit().putBoolean("auto_collapse",value).apply()}}
    fun toggleMute(){muted=!muted;applyVolume();publish()}
    fun changeNightMode(value:Boolean){night=value;ctx?.let{prefs(it).edit().putBoolean("night",value).apply()};applyVolume();publish()}
    private fun applyVolume(){player?.volume=HayRadioMiniPolicy.effectiveVolume(volume,muted,night,gain)}
    fun move(value:String){placement=HayRadioMiniPolicy.position(value);ctx?.let{prefs(it).edit().putString("placement.$placementThemeId",placement).apply()}}
    fun applyThemePlacement(themeId:String){
        val context=ctx?:return
        placementThemeId=themeId
        val p=prefs(context)
        val key="placement.$themeId"
        val migrated="$key.migrated"
        if(!p.getBoolean(migrated,false)){
            val editor=p.edit().putBoolean(migrated,true)
            if(themeId !in setOf("skin-web-aurora-experience","skin-web-signature-studio") && !p.contains(key))
                p.getString("placement",null)?.let{editor.putString(key,it)}
            editor.apply()
        }
        placement=HayRadioMiniPolicy.preferredPosition(p.getString(key,null),themeId)
    }
    fun resetPlacement(themeId:String){ctx?.let{prefs(it).edit().remove("placement.$themeId").putBoolean("placement.$themeId.migrated",true).apply()};applyThemePlacement(themeId)}
    fun toggleFavorite(){val context=ctx?:return;val item=entry?:return;if(!activeAllowed()){close();return};favorite=IptvVault.isFavorite(IptvVault.toggleFavorite(context,item.id,item.sourceId),item.id,item.sourceId)}
    fun timer(minutes:Int){
        if(!activeAllowed()){close();return}
        val now=android.os.SystemClock.elapsedRealtime()
        sleepUntil=if(minutes in 1..180)now+minutes*60_000L else 0L
        sleepRemainingSeconds=HayRadioMiniPolicy.remainingSleepSeconds(sleepUntil,now)
    }
    fun tick(){
        if(entry!=null&&!activeAllowed()){close();return}
        sleepRemainingSeconds=HayRadioMiniPolicy.remainingSleepSeconds(sleepUntil,android.os.SystemClock.elapsedRealtime())
        if(sleepUntil>0&&sleepRemainingSeconds==0L)close()
    }
    fun returnToPlayer(context:Context):Boolean {
        val selected=entry?:return false
        if(!activeAllowed()){close();return false}
        IptvHomeContentRepository.requestOpen(context,selected.sourceId,selected.id)
        close();return true
    }
    fun command(action:String):Boolean = HayRadioMiniPolicy.command(action)?.let(::execute) ?: false
    fun execute(action:String):Boolean {
        if(entry==null||!activeAllowed())return false
        when(action){"play"->play();"pause"->pause();"toggle"->toggle();"stop"->close();"previous"->step(-1);"next"->step(1);"volume_up"->adjust(.05f);"volume_down"->adjust(-.05f);"mute"->toggleMute();"favorite"->toggleFavorite();else->return false}
        return true
    }
    private fun releasePlayer(){val previous=player;player=null;audioSessionId=0;audioChannels=0;runCatching{previous?.release()};HayalAudioFocusCoordinator.release(HayalAudioFocusCoordinator.Owner.RADIO_MINI)}
    fun close(){
        releasePlayer();session?.release();session=null
        if(entry!=null)HayTvPhoneRemote.updatePlayerStatus("","","",false)
        entry=null;playlist=emptyList();sessionCatalog=emptyList();sources=emptyMap();nowPlaying="";trackArtist="";trackAlbum="";trackTitle="";playing=false;requested=false;sleepUntil=0;sleepRemainingSeconds=0;collapsed=false;ctx=null
    }
    private fun publish(){
        val context=ctx ?: return
        val item=entry ?: return
        val media=session ?: runCatching { MediaSession(context,"HayRadioMini").apply {
            setCallback(object:MediaSession.Callback(){
                override fun onPlay(){play()};override fun onPause(){pause()};override fun onStop(){close()}
                override fun onSkipToNext(){step(1)};override fun onSkipToPrevious(){step(-1)}
            })
            setPlaybackToLocal(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build())
            isActive=true
        }}.getOrNull()?.also{session=it}
        if(media!=null)runCatching{
            media.setMetadata(MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE,trackTitle.ifBlank{item.name}.take(160))
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE,item.name.take(120))
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE,nowPlaying.take(160))
                .apply{
                    if(trackArtist.isNotBlank())putString(MediaMetadata.METADATA_KEY_ARTIST,trackArtist)
                    if(trackAlbum.isNotBlank())putString(MediaMetadata.METADATA_KEY_ALBUM,trackAlbum)
                }.build())
            media.setPlaybackState(PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                .setState(if(playing)PlaybackState.STATE_PLAYING else if(requested)PlaybackState.STATE_BUFFERING else PlaybackState.STATE_PAUSED,PlaybackState.PLAYBACK_POSITION_UNKNOWN,if(playing)1f else 0f).build())
        }
        HayTvPhoneRemote.updatePlayerStatus(item.name,"radio",nowPlaying,playing,(volume*100).toInt(),muted,false,
            effectiveVolumePercent=(HayRadioMiniPolicy.effectiveVolume(volume,muted,night,gain)*100).toInt(),
            nightVolumeLimitPercent=if(night)25 else null)
    }
}

@Composable internal fun HayRadioMiniLifecycle(allowed:Boolean,playerPage:Boolean) {
    val owner=LocalLifecycleOwner.current
    LaunchedEffect(allowed,playerPage){if(!allowed||playerPage)HayRadioMini.close()}
    DisposableEffect(owner){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)HayRadioMini.close()}
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer);HayRadioMini.close()}
    }
    LaunchedEffect(Unit){while(true){delay(1000L);HayRadioMini.tick()}}
}

@Composable internal fun HayRadioMiniBar(onExpand:()->Unit, modifier:Modifier=Modifier,
    viewportWidthDp:Int?=null, viewportHeightDp:Int?=null, forceHorizontal:Boolean=false){
    val item=HayRadioMini.entry?:return
    val context=LocalContext.current
    val theme=LocalTheme.current
    val accent=theme.hues.a
    val ink=if(theme.light)Color(0xFF18222C) else Color.White
    val mutedInk=ink.copy(alpha=.78f)
    val screen=LocalConfiguration.current
    val presentationPlacement=if(forceHorizontal)"top" else HayRadioMini.placement
    val side=presentationPlacement in setOf("left","right")
    val layout=HayRadioMiniPolicy.layout(presentationPlacement,viewportWidthDp?:screen.screenWidthDp,viewportHeightDp?:screen.screenHeightDp)
    val collapsed=HayRadioMini.collapsed
    val collapseFocus=remember{FocusRequester()}
    var focused by remember{mutableStateOf(false)}
    var restoreToggleFocus by remember{mutableStateOf(false)}
    fun toggleCollapsed(){
        restoreToggleFocus=true
        HayRadioMini.changeCollapsed(!HayRadioMini.collapsed)
    }
    LaunchedEffect(collapsed,restoreToggleFocus){
        if(restoreToggleFocus){
            // Focus only after explicit user activation; auto-collapse never steals focus.
            withFrameNanos{}
            runCatching{collapseFocus.requestFocus()}
            restoreToggleFocus=false
        }
    }
    var settings by remember{mutableStateOf(false)}
    var queueOpen by remember{mutableStateOf(false)}
    var queueSearch by remember{mutableStateOf("")}
    var queuePage by remember{mutableIntStateOf(0)}
    var queueItems by remember{mutableStateOf(emptyList<IptvEntry>())}
    var addQueuePage by remember{mutableIntStateOf(0)}
    var addQueueOpen by remember{mutableStateOf(false)}
    var queueName by remember{mutableStateOf("")}
    var queueFeedback by remember{mutableStateOf("")}
    var savedQueueNames by remember{mutableStateOf(emptyList<String>())}
    var deleteQueueName by remember{mutableStateOf<String?>(null)}
    LaunchedEffect(settings,item.id,item.sourceId){
        if(settings){queueItems=HayRadioMini.allowedQueue();savedQueueNames=HayRadioMini.savedQueueNames()}
        else {queueOpen=false;queueSearch="";queuePage=0;queueItems=emptyList();addQueueOpen=false;addQueuePage=0;queueName="";queueFeedback="";savedQueueNames=emptyList();deleteQueueName=null}
    }
    var alarmStatus by remember { mutableStateOf(HayRadioAlarm.description(context)) }
    var alarmPicker by remember { mutableStateOf(false) }
    var showMeter by remember(item.sourceId,item.id) { mutableStateOf(false) }
    var limiterOptIn by remember(item.sourceId,item.id) { mutableStateOf(false) }
    val meterPermission=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()){
        showMeter=it&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    }
    val spectrum=rememberHaySessionSpectrum(HayRadioMini.audioSessionId,showMeter,HayRadioMini.playing,!collapsed&&!HayRadioMini.night)
    val limiter=rememberHaySessionLimiter(HayRadioMini.audioSessionId,HayRadioMini.audioChannels,limiterOptIn&&HayRadioMini.night,HayRadioMini.playing)
    val alarmPermission=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()){ granted ->
        if(granted)alarmPicker=true else alarmStatus="Bildirim izni gerekli"
    }
    if(alarmPicker){
        DisposableEffect(Unit){
            val current=java.util.Calendar.getInstance()
            val dialog=android.app.TimePickerDialog(context,{_,hour,minute->
                alarmStatus=HayRadioAlarm.set(context,item,hour,minute);alarmPicker=false
            },current.get(java.util.Calendar.HOUR_OF_DAY),current.get(java.util.Calendar.MINUTE),true)
            dialog.setOnDismissListener{alarmPicker=false};dialog.show()
            onDispose{dialog.dismiss()}
        }
    }
    val (voice,toggleVoice)=rememberHayVoice(allowed=settings,paused=false){options ->
        options.firstNotNullOfOrNull(HayRadioMiniPolicy::turkishCommand)?.let(HayRadioMini::execute)?:false
    }
    // The radio mic is enabled only while its settings sheet is open, after explicit opt-in.
    LaunchedEffect(settings){if(!settings&&voice.enabled)toggleVoice()}
    val canAutoCollapse=HayRadioMiniPolicy.canAutoCollapse(HayRadioMini.autoCollapse,HayRadioMini.playing,
        focused,settings,voice.enabled,collapsed)
    LaunchedEffect(canAutoCollapse){
        if(canAutoCollapse){
            delay(12_000L)
            if(HayRadioMiniPolicy.canAutoCollapse(HayRadioMini.autoCollapse,HayRadioMini.playing,
                focused,settings,voice.enabled,HayRadioMini.collapsed))HayRadioMini.changeCollapsed(true)
        }
    }
    val micAction:()->Unit={settings=true;if(!voice.enabled)toggleVoice()}
    val expandAction:()->Unit={if(HayRadioMini.returnToPlayer(context))onExpand()}
    val shape=theme.shape(if(side)14.dp else 11.dp)
    val base=theme.panelFill.copy(alpha=.96f)
    val panelModifier=modifier.onFocusChanged{focused=it.hasFocus}.focusGroup()
    val panelWidth=when{
        collapsed&&side->Modifier.width(58.dp)
        collapsed->Modifier.widthIn(max=340.dp).fillMaxWidth(.84f)
        layout==HayRadioMiniLayout.SIDE_PANEL->Modifier.width(HayRadioMiniPolicy.sideWidth(viewportWidthDp?:screen.screenWidthDp).dp)
        layout==HayRadioMiniLayout.HORIZONTAL_WIDE->Modifier.widthIn(max=1140.dp).fillMaxWidth(.91f)
        else->Modifier.widthIn(max=620.dp).fillMaxWidth(.96f)
    }
    Surface(panelModifier.then(panelWidth),shape=shape,color=base,tonalElevation=3.dp,shadowElevation=6.dp,
        border=androidx.compose.foundation.BorderStroke(1.dp,theme.border1.copy(alpha=.86f))){
        Box(Modifier.background(Brush.verticalGradient(listOf(accent.copy(alpha=.10f),Color.Transparent)))){
            if(collapsed){
                if(side)Column(Modifier.padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    RadioStationLogo(item,accent,32.dp)
                    RadioIcon(if(HayRadioMini.requested)Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if(HayRadioMini.requested)"Duraklat" else "Oynat",ink,accent,selected=true,onClick=HayRadioMini::toggle)
                    RadioIcon(if(HayRadioMini.placement=="right")Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
                        "Radyo çubuğunu aç",ink,accent,modifier=Modifier.focusRequester(collapseFocus),onClick=::toggleCollapsed)
                }else Row(Modifier.padding(horizontal=10.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                    RadioStationLogo(item,accent,34.dp)
                    RadioStationText(item,ink,mutedInk,accent,Modifier.weight(1f).padding(start=8.dp),metadata=false)
                    RadioIcon(if(HayRadioMini.requested)Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if(HayRadioMini.requested)"Duraklat" else "Oynat",ink,accent,selected=true,onClick=HayRadioMini::toggle)
                    RadioIcon(Icons.Rounded.ExpandMore,"Radyo çubuğunu aç",ink,accent,
                        modifier=Modifier.focusRequester(collapseFocus),onClick=::toggleCollapsed)
                }
            }else when(layout){
                HayRadioMiniLayout.HORIZONTAL_WIDE -> Row(Modifier.padding(horizontal=12.dp,vertical=8.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
                    RadioStationLogo(item,accent,44.dp)
                    RadioStationText(item,ink,mutedInk,accent,Modifier.weight(1.4f).padding(horizontal=6.dp))
                    RadioDivider(theme.border1)
                    RadioActivityIndicator(HayRadioMini.playing&&!HayRadioMini.night,spectrum.frame,accent,Modifier.width(64.dp).height(32.dp))
                    RadioDivider(theme.border1)
                    RadioTransport(ink,accent,small=true)
                    RadioIcon(if(HayRadioMini.favorite)Icons.Rounded.Star else Icons.Rounded.StarBorder,"Favori",ink,accent,
                        selected=HayRadioMini.favorite,small=true,onClick=HayRadioMini::toggleFavorite)
                    RadioDivider(theme.border1)
                    RadioVolume(ink,accent,Modifier.weight(1f),small=true)
                    RadioIcon(Icons.Rounded.Mic,"Sesli komut",ink,accent,small=true,onClick=micAction)
                    RadioIcon(Icons.Rounded.Settings,"Radyo ayarları",ink,accent,small=true,onClick={settings=true})
                    RadioIcon(Icons.Rounded.OpenInFull,"Player'ı aç",ink,accent,small=true,onClick=expandAction)
                    RadioIcon(if(HayRadioMini.placement=="top")Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        "Radyo çubuğunu küçült",ink,accent,small=true,modifier=Modifier.focusRequester(collapseFocus),onClick=::toggleCollapsed)
                }
                HayRadioMiniLayout.SIDE_PANEL -> Column(Modifier.verticalScroll(rememberScrollState()).padding(13.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        RadioStationLogo(item,accent,56.dp)
                        RadioStationText(item,ink,mutedInk,accent,Modifier.weight(1f).padding(start=10.dp),metadata=false)
                        RadioIcon(Icons.Rounded.Settings,"Radyo ayarları",ink,accent,onClick={settings=true},small=true)
                    }
                    RadioActivityIndicator(HayRadioMini.playing&&!HayRadioMini.night,spectrum.frame,accent,
                        Modifier.fillMaxWidth().height(57.dp))
                    if(HayRadioMini.nowPlaying.isNotBlank()){
                        Text(HayRadioMini.nowPlaying,color=ink,maxLines=2,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.SemiBold,fontSize=13.sp)
                    }else Text("Yayın bilgisi bulunmuyor",color=mutedInk,fontSize=12.sp)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically){
                        RadioIcon(Icons.Rounded.SkipPrevious,"Önceki istasyon",ink,accent,onClick={HayRadioMini.step(-1)})
                        RadioIcon(if(HayRadioMini.requested)Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            if(HayRadioMini.requested)"Duraklat" else "Oynat",ink,accent,selected=true,large=true,onClick=HayRadioMini::toggle)
                        RadioIcon(Icons.Rounded.SkipNext,"Sonraki istasyon",ink,accent,onClick={HayRadioMini.step(1)})
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                        RadioIcon(Icons.Rounded.Stop,"Durdur",ink,accent,small=true,onClick=HayRadioMini::close)
                        RadioIcon(if(HayRadioMini.favorite)Icons.Rounded.Star else Icons.Rounded.StarBorder,"Favori",ink,accent,
                            selected=HayRadioMini.favorite,small=true,onClick=HayRadioMini::toggleFavorite)
                        RadioIcon(Icons.Rounded.Mic,"Sesli komut",ink,accent,small=true,onClick=micAction)
                        RadioIcon(Icons.Rounded.OpenInFull,"Player'ı aç",ink,accent,small=true,onClick=expandAction)
                        RadioIcon(if(HayRadioMini.placement=="right")Icons.Rounded.ChevronRight else Icons.Rounded.ChevronLeft,
                            "Radyo çubuğunu küçült",ink,accent,small=true,modifier=Modifier.focusRequester(collapseFocus),onClick=::toggleCollapsed)
                    }
                    RadioVolume(ink,accent,Modifier.fillMaxWidth())
                    if(HayRadioMini.night)Text("Gece modu • en fazla %25",color=mutedInk,fontSize=11.sp)
                }
                HayRadioMiniLayout.HORIZONTAL_COMPACT -> Column(Modifier.padding(8.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        RadioStationLogo(item,accent,40.dp)
                        RadioStationText(item,ink,mutedInk,accent,Modifier.weight(1f).padding(horizontal=6.dp))
                        RadioIcon(Icons.Rounded.Settings,"Radyo ayarları",ink,accent,small=true,onClick={settings=true})
                        RadioIcon(Icons.Rounded.ExpandLess,"Radyo çubuğunu küçült",ink,accent,small=true,
                            modifier=Modifier.focusRequester(collapseFocus),onClick=::toggleCollapsed)
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically){
                        RadioTransport(ink,accent,small=true)
                        RadioIcon(if(HayRadioMini.favorite)Icons.Rounded.Star else Icons.Rounded.StarBorder,"Favori",ink,accent,
                            selected=HayRadioMini.favorite,small=true,onClick=HayRadioMini::toggleFavorite)
                    }
                    Row(verticalAlignment=Alignment.CenterVertically){
                        RadioVolume(ink,accent,Modifier.weight(1f),small=true)
                        RadioIcon(Icons.Rounded.Mic,"Sesli komut",ink,accent,small=true,onClick=micAction)
                        RadioIcon(Icons.Rounded.OpenInFull,"Player'ı aç",ink,accent,small=true,onClick=expandAction)
                    }
                }
            }
        }
    }
    if(settings) HayTvAlertDialog(onDismissRequest={settings=false},title={Text("HayRadio • mini oynatıcı")},
        dialogId="hayradio_mini_settings",text={Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Yerleşim")
            HayTvTextButton(onClick={HayRadioMini.resetPlacement(theme.id)}){Text("Tema varsayılanını kullan")}
            Row{listOf("top" to "Üst","bottom" to "Alt","left" to "Sol","right" to "Sağ").forEach{(key,label)->HayTvTextButton(onClick={HayRadioMini.move(key)},modifier=Modifier.weight(1f)){Text(if(HayRadioMini.placement==key)"✓ $label" else label)}}}
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){Text("Otomatik küçült");Text("12 sn odak dışında ve yayın oynarken",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                Switch(checked=HayRadioMini.autoCollapse,onCheckedChange=HayRadioMini::changeAutoCollapse,modifier=Modifier.hayTvFocusOutline())
            }
            Text("Ses • %${(HayRadioMini.volume*100).toInt()}")
            Row{HayTvTextButton(onClick={HayRadioMini.adjust(-.05f)}){Text("Azalt")};HayTvTextButton(onClick={HayRadioMini.adjust(.05f)}){Text("Artır")}}
            Row(verticalAlignment=Alignment.CenterVertically){Text("Gece modu",Modifier.weight(1f));Switch(checked=HayRadioMini.night,onCheckedChange=HayRadioMini::changeNightMode,modifier=Modifier.hayTvFocusOutline())}
            Row(verticalAlignment=Alignment.CenterVertically){
                Text(spectrum.status,Modifier.weight(1f),fontSize=12.sp)
                Switch(checked=showMeter,onCheckedChange={enabled->
                    if(!enabled)showMeter=false
                    else if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN)showMeter=false
                    else if(context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==android.content.pm.PackageManager.PERMISSION_GRANTED)showMeter=true
                    else meterPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                },modifier=Modifier.hayTvFocusOutline())
            }
            if(showMeter)RadioActivityIndicator(HayRadioMini.playing&&!HayRadioMini.night,spectrum.frame,accent,Modifier.fillMaxWidth().height(50.dp))
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){Text("Gece tepe sınırlayıcı");Text(limiter,fontSize=11.sp)}
                Switch(checked=limiterOptIn,enabled=HayRadioMini.night,onCheckedChange={limiterOptIn=it&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN},modifier=Modifier.hayTvFocusOutline())
            }
            Text("Cihaz desteklerse yalnız bu radyo oturumundaki yüksek tepeleri azaltır; codec DRC veya mutlak ses güvenliği değildir. %25 gece ses sınırı ayrıca korunur.",fontSize=11.sp)
            if(HayRadioMini.trackArtist.isNotBlank())Text("Sanatçı: ${HayRadioMini.trackArtist}",fontSize=12.sp)
            if(HayRadioMini.trackAlbum.isNotBlank())Text("Albüm: ${HayRadioMini.trackAlbum}",fontSize=12.sp)
            HaySessionOutputPanel(music=true)
            HayTvTextButton(onClick={
                queueOpen=!queueOpen;queueItems=HayRadioMini.allowedQueue();queuePage=0
            }){Text(if(queueOpen)"İstasyon sırasını gizle" else "İstasyon sırası • ${queueItems.size}")}
            if(queueOpen){
                OutlinedTextField(value=queueSearch,onValueChange={queueSearch=it;queuePage=0;addQueuePage=0},
                    label={Text("İstasyon / kategori ara")},singleLine=true,modifier=Modifier.fillMaxWidth())
                val filtered=queueItems.filter{HayRadioMiniPolicy.matchesStation(queueSearch,it.name,it.group)}
                val maxPage=((filtered.size-1).coerceAtLeast(0))/5
                val page=queuePage.coerceIn(0,maxPage)
                Text("${filtered.size} istasyon • ${page+1}/${maxPage+1}",fontSize=12.sp)
                if(filtered.isEmpty())Text("Uygun istasyon bulunamadı",fontSize=12.sp)
                filtered.drop(page*5).take(5).forEach{station->
                    val key=station.sourceId+"|"+station.id
                    val current=station.sourceId==item.sourceId && station.id==item.id
                    Column(Modifier.fillMaxWidth()){
                        Text(if(current)"▶ ${station.name}" else station.name,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                            HayTvTextButton(onClick={if(HayRadioMini.chooseStation(key))settings=false else queueItems=HayRadioMini.allowedQueue()}){Text("Aç")}
                            HayTvTextButton(onClick={HayRadioMini.moveQueuedStation(key,-1);queueItems=HayRadioMini.allowedQueue()}){Text("↑")}
                            HayTvTextButton(onClick={HayRadioMini.moveQueuedStation(key,1);queueItems=HayRadioMini.allowedQueue()}){Text("↓")}
                            if(!current)HayTvTextButton(onClick={key.let(HayRadioMini::removeQueuedStation);queueItems=HayRadioMini.allowedQueue()}){Text("Çıkar")}
                        }
                    }
                }
                Row{
                    if(page>0)HayTvTextButton(onClick={queuePage=page-1}){Text("Önceki sayfa")}
                    if(page<maxPage)HayTvTextButton(onClick={queuePage=page+1}){Text("Sonraki sayfa")}
                }
                HayTvTextButton(onClick={addQueueOpen=!addQueueOpen;addQueuePage=0}){Text(if(addQueueOpen)"Ekleme listesini gizle" else "İstasyon ekle")}
                if(addQueueOpen){
                    // Re-evaluate eligibility each time the queue changes or a control is used.
                    val available=HayRadioMini.availableToAdd().filter{HayRadioMiniPolicy.matchesStation(queueSearch,it.name,it.group)}
                    val addMax=((available.size-1).coerceAtLeast(0))/5
                    val addPage=addQueuePage.coerceIn(0,addMax)
                    if(available.isEmpty())Text("Eklenecek izinli istasyon yok.",fontSize=12.sp)
                    available.drop(addPage*5).take(5).forEach{station->
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Text(station.name,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                            HayTvTextButton(onClick={
                                queueFeedback=if(HayRadioMini.addQueuedStation(station.sourceId+"|"+station.id))"İstasyon eklendi." else "İstasyon eklenemedi."
                                queueItems=HayRadioMini.allowedQueue()
                            }){Text("Ekle")}
                        }
                    }
                    Row{
                        if(addPage>0)HayTvTextButton(onClick={addQueuePage=addPage-1}){Text("Önceki")}
                        if(addPage<addMax)HayTvTextButton(onClick={addQueuePage=addPage+1}){Text("Sonraki")}
                    }
                }
                HayTvTextButton(onClick={HayRadioMini.resetSessionQueue();queueItems=HayRadioMini.allowedQueue();queuePage=0}){Text("İlk sıraya dön")}
                Text("Kayıtlı sıralar • ${savedQueueNames.size}/8",fontWeight=FontWeight.SemiBold)
                OutlinedTextField(value=queueName,onValueChange={queueName=it.take(40)},label={Text("Sıra adı")},singleLine=true,modifier=Modifier.fillMaxWidth())
                HayTvTextButton(onClick={queueFeedback=HayRadioMini.saveQueue(queueName);savedQueueNames=HayRadioMini.savedQueueNames()},enabled=queueName.isNotBlank()) {Text("Sırayı kaydet")}
                savedQueueNames.forEach{name->
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text(name,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                        HayTvTextButton(onClick={queueFeedback=HayRadioMini.restoreSavedQueue(name);queueItems=HayRadioMini.allowedQueue();queuePage=0}){Text("Yükle")}
                        HayTvTextButton(onClick={deleteQueueName=name}){Text("Sil")}
                    }
                }
                deleteQueueName?.let{name->
                    Text("‘$name’ kaydını silmek istiyor musunuz?",fontSize=12.sp)
                    Row{
                        HayTvTextButton(onClick={queueFeedback=HayRadioMini.deleteSavedQueue(name);savedQueueNames=HayRadioMini.savedQueueNames();deleteQueueName=null}){Text("Evet, sil")}
                        HayTvTextButton(onClick={deleteQueueName=null}){Text("Vazgeç")}
                    }
                }
                if(queueFeedback.isNotBlank())Text(queueFeedback,fontSize=12.sp)
                Text("Kaydedilmemiş değişiklikler yalnız bu oturumda kalır. Kayıtlar yalnız bu cihazdaki ana kullanıcıya aittir; mevcut kaynak kapsamındaki izinli istasyonlarla yüklenir.",fontSize=11.sp)
            }
            Text("Uyku zamanlayıcısı • radyo otomatik kapanır")
            Row{listOf(0,15,30,60).forEach{mins->HayTvTextButton(onClick={HayRadioMini.timer(mins)}){Text(if(mins==0)"Kapalı" else "$mins dk")}}}
            val remaining=HayRadioMini.sleepRemainingSeconds
            Text(if(remaining>0)"Kalan: ${remaining/60} dk ${remaining%60} sn" else "Zamanlayıcı kapalı")
            Text(alarmStatus,fontSize=12.sp)
            Row {
                HayTvTextButton(onClick={
                    if(android.os.Build.VERSION.SDK_INT>=33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                        alarmPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    else alarmPicker=true
                }){Text("Günlük radyo alarmı")}
                HayTvTextButton(onClick={HayRadioAlarm.cancel(context);alarmStatus=HayRadioAlarm.description(context)}){Text("Alarmı kaldır")}
            }
            HayTvTextButton(onClick=toggleVoice){Text(if(voice.enabled)"Mikrofonu kapat" else "Türkçe sesli komutları aç")}
            Text(voice.status+" • Örn. Sonraki istasyon / radyoyu duraklat",fontSize=12.sp)
        }},
        confirmButton={HayTvTextButton(onClick={settings=false}){Text("Tamam")}})
}

@Composable private fun RadioStationLogo(item:IptvEntry,accent:Color,size:Dp){
    val shape=RoundedCornerShape(10.dp)
    Box(Modifier.size(size).clip(shape).background(accent.copy(alpha=.17f)).border(1.dp,accent.copy(alpha=.32f),shape),
        contentAlignment=Alignment.Center){
        Icon(Icons.Rounded.Radio,null,tint=accent,modifier=Modifier.size(size*.56f))
        val logo=hayChannelLogoUrl(item)
        if(logo.isNotBlank())AsyncImage(model=logo,contentDescription=null,modifier=Modifier.fillMaxSize().padding(3.dp),
            contentScale=ContentScale.Fit)
    }
}

@Composable private fun RadioStationText(item:IptvEntry,ink:Color,mutedInk:Color,accent:Color,
                                          modifier:Modifier=Modifier,metadata:Boolean=true){
    Column(modifier){
        Text(item.name,maxLines=1,overflow=TextOverflow.Ellipsis,color=ink,fontWeight=FontWeight.Bold,fontSize=15.sp)
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
            Box(Modifier.size(7.dp).background(if(HayRadioMini.playing)accent else mutedInk,RoundedCornerShape(50)))
            Text(HayRadioMiniPolicy.statusLabel(HayRadioMini.playing,HayRadioMini.requested,HayRadioMini.status),
                maxLines=1,overflow=TextOverflow.Ellipsis,color=mutedInk,fontSize=11.sp)
        }
        if(metadata&&HayRadioMini.nowPlaying.isNotBlank())Text(HayRadioMini.nowPlaying,maxLines=1,
            overflow=TextOverflow.Ellipsis,color=mutedInk,fontSize=11.sp)
    }
}

@Composable private fun RadioIcon(icon:ImageVector,label:String,ink:Color,accent:Color,selected:Boolean=false,
                                   small:Boolean=false,large:Boolean=false,modifier:Modifier=Modifier,onClick:()->Unit){
    var focused by remember{mutableStateOf(false)}
    val shape=RoundedCornerShape(if(large||selected)50 else 30)
    val size=if(large)60.dp else if(small)44.dp else 48.dp
    val border=when{focused->accent;selected->accent.copy(alpha=.95f);else->ink.copy(alpha=.10f)}
    IconButton(onClick=onClick,modifier=modifier.size(size)
        .onFocusChanged{focused=it.isFocused}
        .padding(2.dp).clip(shape).background(if(focused||selected)accent.copy(alpha=.18f)else ink.copy(alpha=.045f))
        .border(if(focused||selected)2.dp else 1.dp,border,shape)){
        Icon(icon,label,tint=if(selected||focused)accent else ink,modifier=Modifier.size(if(large)32.dp else if(small)20.dp else 23.dp))
    }
}

@Composable private fun RadioDivider(ink:Color){
    Box(Modifier.padding(horizontal=2.dp).width(1.dp).height(30.dp).background(ink.copy(alpha=.45f)))
}

@Composable private fun RadioTransport(ink:Color,accent:Color,small:Boolean=false){
    RadioIcon(Icons.Rounded.SkipPrevious,"Önceki istasyon",ink,accent,small=small,onClick={HayRadioMini.step(-1)})
    RadioIcon(if(HayRadioMini.requested)Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        if(HayRadioMini.requested)"Duraklat" else "Oynat",ink,accent,selected=true,small=small,onClick=HayRadioMini::toggle)
    RadioIcon(Icons.Rounded.Stop,"Durdur",ink,accent,small=small,onClick=HayRadioMini::close)
    RadioIcon(Icons.Rounded.SkipNext,"Sonraki istasyon",ink,accent,small=small,onClick={HayRadioMini.step(1)})
}

@Composable private fun RadioVolume(ink:Color,accent:Color,modifier:Modifier=Modifier,small:Boolean=false){
    Column(modifier){
        Row(verticalAlignment=Alignment.CenterVertically){
            RadioIcon(if(HayRadioMini.muted)Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                if(HayRadioMini.muted)"Sesi aç" else "Sessize al",ink,accent,selected=HayRadioMini.muted,
                small=small,onClick=HayRadioMini::toggleMute)
            val output=HayRadioMiniPolicy.effectiveVolume(HayRadioMini.volume,HayRadioMini.muted,HayRadioMini.night,1f)
            HayTvSlider(value=HayRadioMini.volume,onValueChange={HayRadioMini.changeVolume(it)},modifier=Modifier.weight(1f).semantics{contentDescription="Radyo ses düzeyi"},
                colors=SliderDefaults.colors(thumbColor=accent,activeTrackColor=accent,inactiveTrackColor=ink.copy(alpha=.20f)))
            if(!small)Text("%${(output*100).toInt()}",color=ink,fontSize=11.sp)
        }
        if(small&&HayRadioMini.night)Text("Gece • ≤ %25",color=ink,fontSize=10.sp,maxLines=1)
    }
}

/** FFT bars are measured; otherwise show an explicitly static playback symbol, not a fake spectrum. */
@Composable private fun RadioActivityIndicator(active:Boolean,frame:HaySessionSpectrum?,accent:Color,modifier:Modifier=Modifier){
    val measured=active&&frame!=null
    Column(modifier,horizontalAlignment=Alignment.CenterHorizontally){
        Canvas(Modifier.weight(1f).fillMaxWidth()){
            if(measured&&frame!=null){
                val count=frame.bands.size
                val spacing=size.width/count
                frame.bands.forEachIndexed{i,amount->
                    val h=(size.height*amount.coerceIn(0f,1f)).coerceAtLeast(2.dp.toPx())
                    val w=(spacing*.64f).coerceAtLeast(1f)
                    drawRoundRect(accent,topLeft=Offset(spacing*i+(spacing-w)/2f,size.height-h),size=Size(w,h),cornerRadius=CornerRadius(w/2f,w/2f))
                }
            }else{
                val w=(size.width*.42f).coerceAtLeast(1f)
                val h=(size.height*.16f).coerceAtLeast(2.dp.toPx())
                drawRoundRect(accent.copy(alpha=if(active).8f else .3f),topLeft=Offset((size.width-w)/2,(size.height-h)/2),size=Size(w,h),cornerRadius=CornerRadius(h/2,h/2))
            }
        }
        Text(if(measured)"Spektrum" else if(active)"Yayın açık" else "Beklemede",color=accent,fontSize=9.sp,maxLines=1)
    }
}
