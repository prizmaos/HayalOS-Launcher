package com.hayalos.launcher

import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Foreground-only session for full Player. Callbacks must use existing Player audio-focus/PIN guards. */
@Composable internal fun HayPlayerSystemMediaSession(
    enabled:Boolean,scope:String,title:String,playing:Boolean,buffering:Boolean,position:Long,duration:Long,
    speed:Float,seekable:Boolean,onPlay:()->Unit,onPause:()->Unit,onSeek:(Long)->Unit
){
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var foreground by remember(lifecycle){mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    DisposableEffect(lifecycle){
        val observer=LifecycleEventObserver{_,_->foreground=lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)}
        lifecycle.addObserver(observer);onDispose{lifecycle.removeObserver(observer)}
    }
    val allowed by rememberUpdatedState(enabled&&foreground)
    val activeScope by rememberUpdatedState(scope)
    val currentDuration by rememberUpdatedState(duration)
    val currentSeekable by rememberUpdatedState(seekable)
    val play by rememberUpdatedState(onPlay);val pause by rememberUpdatedState(onPause);val seek by rememberUpdatedState(onSeek)
    var media by remember{mutableStateOf<MediaSession?>(null)}
    DisposableEffect(context,enabled,foreground,scope){
        var owned:MediaSession?=null
        if(enabled&&foreground&&scope.isNotBlank()&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN){
            owned=runCatching{MediaSession(context,"HayPlayer").apply{
                setPlaybackToLocal(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_MOVIE).build())
                fun permitted()=allowed&&activeScope==scope&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN&&
                    lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)&&HayalSections.enabled(context,"player")&&HayRadioMini.entry==null
                setCallback(object:MediaSession.Callback(){
                    override fun onPlay(){if(permitted())play()}
                    override fun onPause(){if(permitted())pause()}
                    override fun onStop(){if(permitted())pause()}
                    override fun onSeekTo(pos:Long){
                        if(permitted()&&currentSeekable&&currentDuration>0&&pos in 0..currentDuration)seek(pos)
                    }
                })
                isActive=true
            }}.getOrNull()
            media=owned
        }
        onDispose{
            if(media===owned)media=null
            owned?.let{runCatching{it.isActive=false;it.release()}}
        }
    }
    LaunchedEffect(media,title,playing,buffering,position,duration,speed,seekable){
        val current=media?:return@LaunchedEffect
        if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN||!allowed)return@LaunchedEffect
        runCatching{
            current.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,title.take(160)).apply{
                if(duration>0&&seekable)putLong(MediaMetadata.METADATA_KEY_DURATION,duration)
            }.build())
            val actions=PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP or
                (if(seekable&&duration>0)PlaybackState.ACTION_SEEK_TO else 0L)
            val status=if(buffering)PlaybackState.STATE_BUFFERING else if(playing)PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
            current.setPlaybackState(PlaybackState.Builder().setActions(actions).setState(status,
                if(seekable&&duration>0)position.coerceIn(0,duration)else PlaybackState.PLAYBACK_POSITION_UNKNOWN,
                if(playing&&speed.isFinite())speed.coerceIn(.25f,4f)else 0f).build())
        }
    }
}
