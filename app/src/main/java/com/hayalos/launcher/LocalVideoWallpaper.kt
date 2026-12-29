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
    private const val PREF="hayalos_local_video_wallpaper"
    var revision by mutableIntStateOf(0); private set
    private fun dir(c:Context)=File(c.filesDir,"local_video_wallpapers")
    private fun owner(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    private fun prefs(c:Context)=c.getSharedPreferences(PREF,Context.MODE_PRIVATE)
    fun file(c:Context,theme:String):File? {
        if(!owner(c)||Themes.none{it.id==theme})return null
        val id=prefs(c).getString("$KEY:$theme",null)
        return id?.takeIf(VideoWallpaperPolicy::allowedName)?.let{File(dir(c),it)}?.takeIf{it.isFile&&it.length() in 1..VideoWallpaperPolicy.MAX_BYTES}
    }
    suspend fun choose(c:Context,theme:String,uri:Uri):Boolean {
        if(!owner(c)||ThemeAppearanceScope.currentId()!=theme||uri.scheme!="content"||
            runCatching{c.contentResolver.getType(uri)?.startsWith("video/")==true}.getOrDefault(false)==false)return false
        val app=c.applicationContext
        val old=file(app,theme)
        val candidate=File(dir(app),UUID.randomUUID().toString().replace("-","")+".video")
        try {
            val valid=withContext(Dispatchers.IO){
                runCatching {
                    if(!dir(app).mkdirs()&&!dir(app).isDirectory)return@runCatching false
                    app.contentResolver.openInputStream(uri)?.use{input->
                        candidate.outputStream().use{out->
                            val buffer=ByteArray(32*1024);var sum=0L
                            while(true){currentCoroutineContext().ensureActive();val n=input.read(buffer);if(n<0)break;sum+=n;if(sum>VideoWallpaperPolicy.MAX_BYTES)return@runCatching false;out.write(buffer,0,n)}
                        }
                    }?:return@runCatching false
                    val metadata=MediaMetadataRetriever()
                    try {
                        metadata.setDataSource(candidate.absolutePath)
                        fun field(key:Int)=metadata.extractMetadata(key)?.toLongOrNull()?:0
                        metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)=="yes"&&
                            VideoWallpaperPolicy.acceptable(candidate.length(),field(MediaMetadataRetriever.METADATA_KEY_DURATION),
                                field(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toInt(),field(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toInt())
                    } finally {metadata.release()}
                }.getOrDefault(false)
            }
            if(!valid||!owner(app)||ThemeAppearanceScope.currentId()!=theme||file(app,theme)!=old)return false
            if(!prefs(app).edit().putString("$KEY:$theme",candidate.name).commit()||file(app,theme)!=candidate)return false
            old?.delete();revision++;return true
        }finally{if(file(app,theme)!=candidate)candidate.delete()}
    }
    fun clear(c:Context,theme:String):Boolean{
        if(!owner(c)||ThemeAppearanceScope.currentId()!=theme)return false
        val old=file(c,theme)
        if(!prefs(c).edit().remove("$KEY:$theme").commit())return false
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
    key(file.absolutePath){
        var failed by remember{mutableStateOf(false)}
        var visible by remember{mutableStateOf(false)}
        if(!failed){
            val player=remember{
                runCatching{ExoPlayer.Builder(context).build()}.getOrNull()
            }
            if(player!=null){
                DisposableEffect(player){
                    val listener=object:Player.Listener{
                        override fun onPlayerError(error:androidx.media3.common.PlaybackException){failed=true}
                        override fun onRenderedFirstFrame(){visible=true}
                    }
                    player.addListener(listener)
                    runCatching{
                        player.volume=0f
                        player.repeatMode=Player.REPEAT_MODE_ONE
                        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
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
                                val target=width.toFloat()/height
                                val sx=if(ratio>target)ratio/target else 1f
                                val sy=if(ratio<target)target/ratio else 1f
                                setTransform(Matrix().apply{setScale(sx,sy,width/2f,height/2f)})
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
