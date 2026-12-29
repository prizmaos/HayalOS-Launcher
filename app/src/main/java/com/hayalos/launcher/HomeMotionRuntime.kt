package com.hayalos.launcher

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

internal object HomeMotionPrefs{
    private const val FILE="hayalos_home_motion"
    var revision by mutableIntStateOf(0);private set
    private fun owner(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    private fun key(theme:String)=theme.takeIf{Themes.any{t->t.id==theme}}
    fun read(c:Context,theme:String):HomeMotionPolicy.Settings?{
        if(!owner(c))return null
        val id=key(theme)?:return null
        val prefs=c.getSharedPreferences(FILE,Context.MODE_PRIVATE)
        return runCatching{
            if(!prefs.contains(id))HomeMotionPolicy.Settings()
            else prefs.getString(id,null)?.let(HomeMotionPolicy::decode)
        }.getOrNull()
    }
    @Synchronized fun save(c:Context,theme:String,previous:HomeMotionPolicy.Settings,next:HomeMotionPolicy.Settings):Boolean{
        if(!owner(c)||ThemeAppearanceScope.currentId()!=theme||!next.valid()||read(c,theme)!=previous)return false
        val id=key(theme)?:return false
        if(!c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().putString(id,HomeMotionPolicy.encode(next)).commit()||read(c,theme)!=next)return false
        revision++;return true
    }
}

internal val LocalHomeMotionSettings=staticCompositionLocalOf{HomeMotionPolicy.Settings()}
internal val LocalHomeMotionActive=staticCompositionLocalOf{false}
internal val LocalHomeFocusTracker=staticCompositionLocalOf<HomeFocusTracker?>{null}
internal val LocalHomeFocusRegion=staticCompositionLocalOf{"body"}
internal val LocalHomeShelfItemCount=staticCompositionLocalOf{0}
internal class HomeMotionFocusLease{var bounds:Rect?=null}

/** Only actual FocusBox geometry and confirmed focus events may influence a background. */
internal class HomeFocusTracker{
    var point by mutableStateOf(HomeMotionPolicy.Point(0f,0f));private set
    var region by mutableStateOf<String?>(null);private set
    private var viewport:Rect?=null
    private var token:Any?=null
    private var focusedBounds:Rect?=null
    fun viewport(rect:Rect){viewport=rect;update()}
    fun gain(owner:Any,newRegion:String,bounds:Rect?){
        token=owner;region=newRegion;focusedBounds=bounds;update()
    }
    fun move(owner:Any,bounds:Rect){
        if(token===owner){focusedBounds=bounds;update()}
    }
    fun release(owner:Any){
        if(token===owner){token=null;region=null;focusedBounds=null;point=HomeMotionPolicy.Point(0f,0f)}
    }
    private fun update(){
        val v=viewport?:return
        val b=focusedBounds?:return
        point=HomeMotionPolicy.focusPoint(b.center.x,b.center.y,v.left,v.top,v.width,v.height)
    }
}

@Composable
internal fun rememberHomeMotionSettings(theme:String):HomeMotionPolicy.Settings{
    val context=LocalContext.current
    val owner=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    return remember(owner,theme,HomeMotionPrefs.revision){if(owner)HomeMotionPrefs.read(context,theme)?:HomeMotionPolicy.Settings()else HomeMotionPolicy.Settings()}
}
@Composable
internal fun homeMotionAllowed(adaptive:Boolean=true):Boolean{
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var foreground by remember(lifecycle){mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    DisposableEffect(lifecycle){
        val observer=LifecycleEventObserver{_,_->foreground=lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)}
        lifecycle.addObserver(observer);onDispose{lifecycle.removeObserver(observer)}
    }
    val context=LocalContext.current
    val active=foreground&&LocalWindowInfo.current.isWindowFocused&&LocalDecorativeMotionEnabled.current
    var budget by remember{mutableStateOf(HomeMotionPolicy.Budget())}
    LaunchedEffect(active,adaptive,context){
        if(!active||!adaptive){budget=HomeMotionPolicy.Budget();return@LaunchedEffect}
        val manager=context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager ?:return@LaunchedEffect
        val displayManager=context.getSystemService(Context.DISPLAY_SERVICE) as? android.hardware.display.DisplayManager
        while(true){
            val info=android.app.ActivityManager.MemoryInfo()
            val low=runCatching{manager.getMemoryInfo(info);info.lowMemory}.getOrDefault(false)
            val refresh=displayManager?.getDisplay(android.view.Display.DEFAULT_DISPLAY)?.refreshRate?:60f
            val intervals=mutableListOf<Long>()
            if(!low){
                var previous=withFrameNanos{it}
                repeat(12){val now=withFrameNanos{it};if(now>previous)intervals+=(now-previous)/1_000_000;previous=now}
            }
            budget=HomeMotionPolicy.budget(budget,low,intervals,refresh)
            kotlinx.coroutines.delay(4_000L)
        }
    }
    return active&&(!adaptive||!budget.throttled)
}

@Composable
internal fun HomeParallaxLayer(tracker:HomeFocusTracker?,strength:Int,duration:Int,depth:Float,content:@Composable ()->Unit){
    if(tracker==null||strength==0){content();return}
    val px=with(LocalDensity.current){strength.dp.toPx()}
    val x by animateFloatAsState(tracker.point.x,tween(duration),label="home-parallax-x")
    val y by animateFloatAsState(tracker.point.y,tween(duration),label="home-parallax-y")
    Box(Modifier.fillMaxSize().clipToBounds()){
        Box(Modifier.fillMaxSize().graphicsLayer{
            scaleX=1.04f;scaleY=1.04f
            translationX=HomeMotionPolicy.translation(x,size.width,px,depth)
            translationY=HomeMotionPolicy.translation(y,size.height,px,depth)
        }){content()}
    }
}

/** Quiet local accent layer; no images, no video, no pointer or focus target. */
@Composable
internal fun HomeParallaxAccent(color:Color){
    Canvas(Modifier.fillMaxSize()){
        drawRect(Brush.radialGradient(listOf(color.copy(alpha=.10f),Color.Transparent),Offset(size.width*.72f,size.height*.30f),size.minDimension*.54f))
    }
}

@Composable
internal fun homeShelfWaveModifier(focusIndex:Int,itemIndex:Int,count:Int):Modifier{
    val options=LocalHomeMotionSettings.current
    if(!LocalHomeMotionActive.current||!options.wave)return Modifier
    val distance=HomeMotionPolicy.neighborDistance(focusIndex,itemIndex,count)
    val scale by animateFloatAsState(HomeMotionPolicy.waveScale(distance),
        tween(options.duration,delayMillis=(distance?:0)*options.neighborDelay),label="home-neighbor-wave")
    return Modifier.graphicsLayer{scaleX=scale;scaleY=scale}
}

@Composable
internal fun HomeCategoryTravelMarker(state:LazyListState,key:String,color:Color,duration:Int,animated:Boolean=true,delay:Int=0,thickness:Int=2,top:Boolean=false){
    val target=remember(state,key){derivedStateOf{
        val layout=state.layoutInfo
        val item=layout.visibleItemsInfo.firstOrNull{it.key==key}
        if(item==null)null else HomeMotionPolicy.indicatorSpan(
            (item.offset-layout.viewportStartOffset).toFloat(),item.size.toFloat(),
            (layout.viewportEndOffset-layout.viewportStartOffset).toFloat()
        )
    }}.value?:return
    val spec:androidx.compose.animation.core.AnimationSpec<Float> = if(state.isScrollInProgress||!animated)snap()else tween(duration,delayMillis=delay)
    val left by animateFloatAsState(target.left,spec,label="home-category-position")
    val width by animateFloatAsState(target.width,spec,label="home-category-width")
    Canvas(Modifier.fillMaxSize().clipToBounds()){
        val l=left.coerceIn(0f,size.width)
        val w=width.coerceIn(0f,(size.width-l).coerceAtLeast(0f))
        val stroke=thickness.coerceIn(1,4).dp.toPx()
        val y=if(top)stroke/2f else (size.height-stroke).coerceAtLeast(0f)
        if(w>0f)drawLine(color.copy(alpha=.86f),Offset(l,y),Offset(l+w,y),strokeWidth=stroke)
    }
}

/** Reveal only opacity from an already visible (85%) surface: no delayed focus or geometry changes. */
@Composable
internal fun homeHeaderRevealModifier(enabled:Boolean,duration:Int):Modifier{
    if(!enabled||!LocalHomeMotionActive.current)return Modifier
    var entered by remember{mutableStateOf(false)}
    LaunchedEffect(Unit){entered=true}
    val opacity by animateFloatAsState(if(entered)1f else .85f,tween(duration),label="home-header-reveal")
    return Modifier.graphicsLayer{alpha=opacity}
}

/** Single finite pulse on a real badge change; no animation clock when reduced or disabled. */
@Composable internal fun homeStatusReactionModifier(status:String):Modifier{
    val options=LocalHomeMotionSettings.current
    if(!LocalHomeMotionActive.current||!options.wave)return Modifier
    val pulse=remember{androidx.compose.animation.core.Animatable(1f)}
    var previous by remember{mutableStateOf(status)}
    LaunchedEffect(status){
        if(previous!=status){previous=status;pulse.snapTo(.88f);pulse.animateTo(1f,tween(options.duration))}
    }
    return Modifier.graphicsLayer{scaleX=pulse.value;scaleY=pulse.value}
}
