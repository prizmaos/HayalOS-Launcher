package com.hayalos.launcher

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.Display
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

internal object HayPlayerRefreshRatePolicy {
    data class Mode(val id:Int,val width:Int,val height:Int,val hz:Float)
    fun matches(fps:Float,hz:Float):Boolean {
        if(!fps.isFinite()||!hz.isFinite()||fps !in 20f..120f||hz<=0f)return false
        val ratio=hz/fps
        return ratio>=.995f && ratio<=6.01f && abs(ratio-ratio.roundToInt())<=.012f
    }
    /** Never change resolution. A compatible current mode wins. */
    fun select(fps:Float,current:Mode,available:List<Mode>):Mode? {
        if(!fps.isFinite()||fps !in 20f..120f)return null
        if(matches(fps,current.hz))return current
        return available.asSequence().filter{it.id>0&&it.width==current.width&&it.height==current.height&&matches(fps,it.hz)}
            .sortedWith(compareBy<Mode>{abs(it.hz-current.hz)}.thenByDescending{it.hz}.thenBy{it.id}).firstOrNull()
    }
}

private fun Activity.readPlayerDisplay():Display? = runCatching{
    if(Build.VERSION.SDK_INT>=30)display else @Suppress("DEPRECATION") windowManager.defaultDisplay
}.getOrNull()
private fun Display.Mode.asPolicyMode()=HayPlayerRefreshRatePolicy.Mode(modeId,physicalWidth,physicalHeight,refreshRate)

internal class HayPlayerRefreshRateSession(private val activity:Activity?) {
    var fps by mutableStateOf<Float?>(null);private set
    var actual by mutableStateOf<HayPlayerRefreshRatePolicy.Mode?>(null);private set
    var candidate by mutableStateOf<HayPlayerRefreshRatePolicy.Mode?>(null);private set
    var appliedMode by mutableStateOf<Int?>(null);private set
    var pendingUntil by mutableLongStateOf(0L);private set
    var secondsLeft by mutableIntStateOf(0);private set
    var status by mutableStateOf("Destekli ekran ve video bekleniyor.");private set
    var autoEnabled by mutableStateOf(false);private set
    var approvedModes by mutableStateOf<Set<Int>>(emptySet());private set
    private var baseline:Int?=null
    var automaticRequest by mutableStateOf(false);private set

    fun restore(message:String="Önceki ekran tercihi geri istendi.") {
        val a=activity
        val own=appliedMode
        val previous=baseline
        if(a!=null && own!=null && previous!=null)runCatching {
            val attrs=a.window.attributes
            // Respect other components' changes after our request.
            if(attrs.preferredDisplayModeId==own){attrs.preferredDisplayModeId=previous;a.window.attributes=attrs}
        }
        appliedMode=null;baseline=null;pendingUntil=0;secondsLeft=0;automaticRequest=false
        if(own!=null || message!="Önceki ekran tercihi geri istendi.")status=message
    }

    private fun request(mode:HayPlayerRefreshRatePolicy.Mode, automatic:Boolean):Boolean {
        val a=activity?:return false
        if(appliedMode!=null)return false
        val screen=a.readPlayerDisplay()?:return false
        val current=screen.mode.asPolicyMode()
        if(current.id==mode.id || current.width!=mode.width || current.height!=mode.height ||
            screen.supportedModes.none{it.asPolicyMode()==mode})return false
        return runCatching{
            val attrs=a.window.attributes
            baseline=attrs.preferredDisplayModeId
            attrs.preferredDisplayModeId=mode.id
            a.window.attributes=attrs
            appliedMode=mode.id
            automaticRequest=automatic
            // Even auto requests must be observed. A failed mode switch gets rolled back.
            pendingUntil=SystemClock.elapsedRealtime()+(if(automatic)4_000L else 12_000L)
            status="Android'e ${mode.hz} Hz isteği gönderildi; ekran doğrulanıyor."
            true
        }.getOrElse{restore("Ekran modu istenemedi.");false}
    }

    fun preview():Boolean {
        val next=candidate?:return false
        val value=fps?:return false
        val now=activity?.readPlayerDisplay()?.mode?.asPolicyMode()?:return false
        if(!HayPlayerRefreshRatePolicy.matches(value,next.hz)||next.id==now.id)return false
        return request(next,false)
    }

    fun confirm():Boolean {
        val own=appliedMode?:return false
        if(automaticRequest||pendingUntil<=SystemClock.elapsedRealtime() || activity?.readPlayerDisplay()?.mode?.modeId!=own)return false
        approvedModes=approvedModes+own
        pendingUntil=0;secondsLeft=0
        status="Görüntü modu kullanıcı tarafından doğrulandı; bu oynatma oturumu için geçerli."
        return true
    }

    fun toggleAuto(enabled:Boolean) {
        autoEnabled=enabled && approvedModes.isNotEmpty()
        if(!autoEnabled&&appliedMode!=null)restore()
    }

    fun tick(frame:Float?, eligible:Boolean) {
        val a=activity
        val display=a?.readPlayerDisplay()
        if(!eligible||frame==null||display==null||!frame.isFinite()||frame !in 20f..120f){
            if(appliedMode!=null)restore()
            fps=null;actual=null;candidate=null
            return
        }
        val current=display.mode.asPolicyMode()
        fps=frame;actual=current
        candidate=HayPlayerRefreshRatePolicy.select(frame,current,display.supportedModes.map{it.asPolicyMode()})
        if(appliedMode!=null){
            val target=appliedMode
            if(a?.window?.attributes?.preferredDisplayModeId!=target){restore("Ekran tercihi başka bir bileşen tarafından değişti.");return}
            if(pendingUntil>0){
                val left=pendingUntil-SystemClock.elapsedRealtime()
                secondsLeft=((left.coerceAtLeast(0)+999)/1000).toInt()
                if(automaticRequest && current.id==target){pendingUntil=0;secondsLeft=0;status="Onaylı mod etkin."}
                else if(left<=0){autoEnabled=false;restore("Süre doldu; önceki ekran tercihi geri istendi.")}
            }else if(current.id!=target || !HayPlayerRefreshRatePolicy.matches(frame,current.hz)){
                autoEnabled=false;restore("Ekran veya FPS değişti; önceki tercih geri istendi.")
            }
            return
        }
        val next=candidate
        if(autoEnabled&&next!=null&&next.id!=current.id&&next.id in approvedModes)request(next,true)
    }
}

@androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
@Composable
internal fun rememberHayPlayerRefreshRate(context:Context,player:ExoPlayer,mediaKey:String,url:String,eligible:Boolean):HayPlayerRefreshRateSession {
    val activity=context as? Activity
    val owner=LocalLifecycleOwner.current
    val controller=remember(activity){HayPlayerRefreshRateSession(activity)}
    val latestEligibility=rememberUpdatedState(eligible)
    DisposableEffect(controller,owner) {
        val observer=LifecycleEventObserver{_,event->
            if(event==Lifecycle.Event.ON_PAUSE||event==Lifecycle.Event.ON_STOP)controller.restore()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {owner.lifecycle.removeObserver(observer);controller.restore()}
    }
    LaunchedEffect(controller,player,mediaKey,url,eligible) {
        controller.restore()
        if(!eligible){controller.tick(null,false);return@LaunchedEffect}
        try{
            while(true){
                val current=player.currentMediaItem
                val allowed=latestEligibility.value && AdvancedPrefs.get(context).profile==HayalProfile.MAIN &&
                    owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                    current?.mediaId==mediaKey && current?.localConfiguration?.uri?.toString()==url &&
                    player.playbackState==Player.STATE_READY && !player.isCurrentMediaItemLive
                controller.tick(if(allowed)player.videoFormat?.frameRate else null,allowed)
                delay(500)
            }
        }finally{controller.restore()}
    }
    return controller
}
