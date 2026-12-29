package com.hayalos.launcher

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.util.UUID

internal object LocalVideoWallpaperStore {
    private const val KEY="selected_video"
    private const val CLIP="playback_clip"
    private const val PREF="hayalos_local_video_wallpaper"
    var revision by mutableIntStateOf(0); private set
    private fun dir(c:Context)=File(c.filesDir,"local_video_wallpapers")
    private fun owner(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    private fun prefs(c:Context)=c.getSharedPreferences(PREF,Context.MODE_PRIVATE)
    fun file(c:Context,theme:String):File? {
        if(!owner(c)||Themes.none{it.id==theme})return null
        val id=runCatching{prefs(c).getString("$KEY:$theme",null)}.getOrNull()
        return id?.takeIf(VideoWallpaperPolicy::allowedName)?.let{File(dir(c),it)}?.takeIf{it.isFile&&it.length() in 1..VideoWallpaperPolicy.MAX_BYTES}
    }
    data class EditorState(val fileName:String,val duration:Long,val clip:VideoWallpaperPolicy.Clip,val expectedRaw:String?)
    private fun clipRaw(c:Context,theme:String)=prefs(c).getString("$CLIP:$theme",null)
    fun playback(c:Context,theme:String,file:File):VideoWallpaperPolicy.Clip?=runCatching{
        val raw=clipRaw(c,theme)?:return@runCatching null
        VideoWallpaperPolicy.decode(raw)?.takeIf{it.filename==file.name}?.clip
    }.getOrNull()
    private fun inspect(file:File):Long?=runCatching{
        val metadata=MediaMetadataRetriever()
        try{
            metadata.setDataSource(file.absolutePath)
            fun field(key:Int)=metadata.extractMetadata(key)?.toLongOrNull()?:0
            val duration=field(MediaMetadataRetriever.METADATA_KEY_DURATION)
            duration.takeIf{metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)=="yes"&&
                VideoWallpaperPolicy.acceptable(file.length(),duration,field(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).coerceIn(0,Int.MAX_VALUE.toLong()).toInt(),field(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).coerceIn(0,Int.MAX_VALUE.toLong()).toInt())}
        }finally{metadata.release()}
    }.getOrNull()
    suspend fun editor(c:Context,theme:String):EditorState?{
        if(!owner(c)||ThemeAppearanceScope.currentId()!=theme)return null
        val selectedFile=file(c,theme)?:return null
        val raw=runCatching{clipRaw(c,theme)}.getOrElse{return null}
        val stored=raw?.let(VideoWallpaperPolicy::decode)
        if(raw!=null&&(stored==null||stored.filename!=selectedFile.name))return null
        val duration=withContext(Dispatchers.IO){inspect(selectedFile)}?:return null
        if(!owner(c)||ThemeAppearanceScope.currentId()!=theme||file(c,theme)!=selectedFile||runCatching{clipRaw(c,theme)}.getOrElse{return null}!=raw)return null
        if(stored!=null&&stored.durationMs!=duration)return null
        return EditorState(selectedFile.name,duration,stored?.clip?:VideoWallpaperPolicy.full(duration),raw)
    }
    @Synchronized fun saveClip(c:Context,theme:String,expected:EditorState,next:VideoWallpaperPolicy.Clip):Boolean{
        if(!owner(c)||ThemeAppearanceScope.currentId()!=theme||file(c,theme)?.name!=expected.fileName||
            runCatching{clipRaw(c,theme)}.getOrElse{return false}!=expected.expectedRaw||!next.valid(expected.duration))return false
        val encoded=VideoWallpaperPolicy.encode(VideoWallpaperPolicy.Record(expected.fileName,expected.duration,next))?:return false
        if(!prefs(c).edit().putString("$CLIP:$theme",encoded).commit()||clipRaw(c,theme)!=encoded){
            val rollback=prefs(c).edit()
            if(expected.expectedRaw==null)rollback.remove("$CLIP:$theme")else rollback.putString("$CLIP:$theme",expected.expectedRaw)
            runCatching{rollback.commit()};revision++;return false
        }
        revision++;return true
    }
    suspend fun choose(c:Context,theme:String,uri:Uri):Boolean {
        if(!owner(c)||ThemeAppearanceScope.currentId()!=theme||uri.scheme!="content"||
            runCatching{c.contentResolver.getType(uri)?.startsWith("video/")==true}.getOrDefault(false)==false)return false
        val app=c.applicationContext
        val old=file(app,theme)
        val oldName=runCatching{prefs(app).getString("$KEY:$theme",null)}.getOrElse{return false}
        val oldClip=runCatching{clipRaw(app,theme)}.getOrElse{return false}
        val candidate=File(dir(app),UUID.randomUUID().toString().replace("-","")+".video")
        try {
            val duration=withContext(Dispatchers.IO){
                runCatching {
                    if(!dir(app).mkdirs()&&!dir(app).isDirectory)return@runCatching null
                    app.contentResolver.openInputStream(uri)?.use{input->
                        candidate.outputStream().use{out->
                            val buffer=ByteArray(32*1024);var sum=0L
                            while(true){currentCoroutineContext().ensureActive();val n=input.read(buffer);if(n<0)break;sum+=n;if(sum>VideoWallpaperPolicy.MAX_BYTES)return@runCatching null;out.write(buffer,0,n)}
                        }
                    }?:return@runCatching null
                    inspect(candidate)
                }.getOrNull()
            }
            if(duration==null||!owner(app)||ThemeAppearanceScope.currentId()!=theme||file(app,theme)!=old||
                runCatching{clipRaw(app,theme)}.getOrElse{return false}!=oldClip||prefs(app).getString("$KEY:$theme",null)!=oldName)return false
            val encoded=VideoWallpaperPolicy.encode(VideoWallpaperPolicy.Record(candidate.name,duration,VideoWallpaperPolicy.full(duration)))?:return false
            if(!prefs(app).edit().putString("$KEY:$theme",candidate.name).putString("$CLIP:$theme",encoded).commit()||file(app,theme)!=candidate||clipRaw(app,theme)!=encoded){
                val rollback=prefs(app).edit()
                if(oldName==null)rollback.remove("$KEY:$theme")else rollback.putString("$KEY:$theme",oldName)
                if(oldClip==null)rollback.remove("$CLIP:$theme")else rollback.putString("$CLIP:$theme",oldClip)
                runCatching{rollback.commit()};revision++;return false
            }
            old?.delete();revision++;return true
        }finally{if(file(app,theme)!=candidate)candidate.delete()}
    }
    fun clear(c:Context,theme:String):Boolean{
        if(!owner(c)||ThemeAppearanceScope.currentId()!=theme)return false
        val old=file(c,theme)
        val oldName=runCatching{prefs(c).getString("$KEY:$theme",null)}.getOrElse{return false}
        val oldClip=runCatching{clipRaw(c,theme)}.getOrElse{return false}
        if(!prefs(c).edit().remove("$KEY:$theme").remove("$CLIP:$theme").commit()){
            val rollback=prefs(c).edit()
            if(oldName==null)rollback.remove("$KEY:$theme")else rollback.putString("$KEY:$theme",oldName)
            if(oldClip==null)rollback.remove("$CLIP:$theme")else rollback.putString("$CLIP:$theme",oldClip)
            runCatching{rollback.commit()};revision++;return false
        }
        old?.delete();revision++;return true
    }
}

@Composable
internal fun LocalVideoWallpaperLayer(theme:String,allowed:Boolean,guest:Boolean){
    val context=LocalContext.current
    val app=context.applicationContext
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var blocked by remember{mutableStateOf(false)}
    DisposableEffect(app,lifecycle){
        val callback=object:ComponentCallbacks2 {
            override fun onConfigurationChanged(newConfig:Configuration){}
            override fun onLowMemory(){blocked=true}
            override fun onTrimMemory(level:Int){if(level>=ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)blocked=true}
        }
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME)blocked=false}
        app.registerComponentCallbacks(callback);lifecycle.addObserver(observer)
        onDispose{lifecycle.removeObserver(observer);app.unregisterComponentCallbacks(callback)}
    }
    val owner=!guest&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    val file=remember(theme,owner,LocalVideoWallpaperStore.revision){if(owner)LocalVideoWallpaperStore.file(context,theme)else null}
    if(file==null||!VideoWallpaperPolicy.eligible(allowed,allowed,owner,blocked))return
    val clip=remember(theme,file,LocalVideoWallpaperStore.revision){LocalVideoWallpaperStore.playback(context,theme,file)}
    key(file.absolutePath,clip){
        var failed by remember{mutableStateOf(false)}
        var visible by remember{mutableStateOf(false)}
        var ended by remember{mutableStateOf(false)}
        if(!failed&&!ended){
            val player=remember{
                runCatching{ExoPlayer.Builder(context).build()}.getOrNull()
            }
            if(player!=null){
                DisposableEffect(player){
                    val listener=object:Player.Listener{
                        override fun onPlayerError(error:androidx.media3.common.PlaybackException){failed=true}
                        override fun onRenderedFirstFrame(){visible=true}
                        override fun onPlaybackStateChanged(state:Int){if(state==Player.STATE_ENDED&&clip?.loop==false){visible=false;ended=true}}
                    }
                    player.addListener(listener)
                    runCatching{
                        player.volume=0f
                        player.setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT,false)
                        player.trackSelectionParameters=player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO,true).build()
                        player.repeatMode=if(clip?.loop==false)Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
                        val media=MediaItem.Builder().setUri(Uri.fromFile(file))
                        if(clip!=null)media.setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(clip.startMs).setEndPositionMs(clip.endMs).build())
                        player.setMediaItem(media.build())
                        player.prepare()
                        player.playWhenReady=true
                    }.onFailure{failed=true}
                    onDispose{player.removeListener(listener);player.playWhenReady=false;player.clearVideoSurface();player.release()}
                }
                AndroidView(
                    factory={ctx->
                        TextureView(ctx).apply{
                            isFocusable=false;isFocusableInTouchMode=false;isClickable=false
                            alpha=0f;isOpaque=false
                            fun transform(v:VideoSize){
                                if(width<=0||height<=0||v.width<=0||v.height<=0)return
                                val ratio=v.width.toFloat()*v.pixelWidthHeightRatio/v.height
                                val transform=VideoWallpaperPolicy.transform(ratio,width.toFloat(),height.toFloat(),clip?.rotation?:0,clip?.fit?:VideoWallpaperPolicy.Fit.CROP)?:return
                                setTransform(Matrix().apply{
                                    setScale(transform.scaleX,transform.scaleY,width/2f,height/2f)
                                    postRotate(transform.rotation.toFloat(),width/2f,height/2f)
                                })
                            }
                            val listener=object:Player.Listener{
                                override fun onVideoSizeChanged(videoSize:VideoSize){transform(videoSize)}
                            }
                            player.addListener(listener)
                            addOnLayoutChangeListener{_,_,_,_,_,_,_,_,_->transform(player.videoSize)}
                            player.setVideoTextureView(this)
                        }
                    },
                    modifier=Modifier.fillMaxSize(),
                    update={view->view.alpha=if(visible)WallpaperState.opacity/100f else 0f}
                )
            }
        }
    }
}
