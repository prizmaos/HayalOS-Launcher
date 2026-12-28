package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.sin

internal object SceneAtmospherePrefs{
    private const val FILE="hayalos_scene_atmosphere"
    var revision by mutableIntStateOf(0);private set
    private fun owner(context:Context)=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    private fun key(theme:String)=SectionWallpaperPolicy.key(theme,"home")
    fun read(context:Context,theme:String):SceneAtmospherePolicy.Settings?{
        if(!owner(context))return null
        val key=key(theme)?:return null
        val prefs=context.getSharedPreferences(FILE,Context.MODE_PRIVATE)
        return runCatching{if(!prefs.contains(key))SceneAtmospherePolicy.Settings()else prefs.getString(key,null)?.let(SceneAtmospherePolicy::decode)}.getOrNull()
    }
    @Synchronized fun save(context:Context,theme:String,expected:SceneAtmospherePolicy.Settings,next:SceneAtmospherePolicy.Settings):Boolean{
        if(!owner(context)||theme!=ThemeAppearanceScope.currentId()||!next.valid()||read(context,theme)!=expected)return false
        val key=key(theme)?:return false
        if(!context.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().putString(key,SceneAtmospherePolicy.encode(next)).commit()||read(context,theme)!=next)return false
        revision++;return true
    }
}

private fun localMinute()=Calendar.getInstance().let{it.get(Calendar.HOUR_OF_DAY)*60+it.get(Calendar.MINUTE)}

@Composable
internal fun SceneAtmosphereLayer(route:String){
    val context=LocalContext.current
    val theme=LocalTheme.current
    val owner=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    val section=SectionWallpaperPolicy.section(route)?:return
    val settings=remember(owner,theme.id,SceneAtmospherePrefs.revision){if(owner)SceneAtmospherePrefs.read(context,theme.id)else null}?:return
    if(settings.effect==SceneAtmospherePolicy.Effect.OFF&&!settings.nightEnabled)return
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var resumed by remember(lifecycle){mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    DisposableEffect(lifecycle){
        val observer=LifecycleEventObserver{_,_->resumed=lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)}
        lifecycle.addObserver(observer);onDispose{lifecycle.removeObserver(observer)}
    }
    if(section=="home"&&settings.effect!=SceneAtmospherePolicy.Effect.OFF){
        val animate=SceneAtmospherePolicy.animate(settings.effect,LocalDecorativeMotionEnabled.current,resumed)
        AtmosphereCanvas(settings.effect,settings.intensity,animate,Modifier.fillMaxSize())
    }
    if(settings.nightEnabled){
        var minute by remember(settings){mutableIntStateOf(localMinute())}
        LaunchedEffect(lifecycle,settings){
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED){
                while(true){minute=localMinute();delay(60_000L-System.currentTimeMillis()%60_000L)}
            }
        }
        val alpha=SceneAtmospherePolicy.nightAlpha(settings,minute).let{if(theme.light)it.coerceAtMost(.12f)else it}
        if(alpha>0f)Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=alpha)))
    }
}

@Composable
internal fun AtmosphereCanvas(effect:SceneAtmospherePolicy.Effect,intensity:Int,animate:Boolean,modifier:Modifier=Modifier){
    if(effect==SceneAtmospherePolicy.Effect.OFF)return
    val motion=SceneAtmospherePolicy.animate(effect,animate&&LocalDecorativeMotionEnabled.current,true)
    val phase=decorativeFloat("home-atmosphere-${effect.name}",0f,1f,18_000,.23f,active=motion,easing=androidx.compose.animation.core.LinearEasing)
    val count=SceneAtmospherePolicy.particleCount(effect,motion)
    val strength=(intensity.coerceIn(10,30)/100f)
    Canvas(modifier){
        when(effect){
            SceneAtmospherePolicy.Effect.SUNSET->drawRect(Brush.verticalGradient(listOf(Color.Transparent,Color(0xFFFFA16A).copy(alpha=strength*.7f),Color(0xFFB25C6C).copy(alpha=strength))))
            SceneAtmospherePolicy.Effect.WAVES->repeat(3){band->
                val path=Path()
                for(step in 0..24){
                    val x=size.width*step/24f
                    val y=size.height*(.64f+band*.09f)+sin((step/24.0+phase+band*.17)*PI*2).toFloat()*size.height*.035f
                    if(step==0)path.moveTo(x,y)else path.lineTo(x,y)
                }
                drawPath(path,Color(0xFFBCE8FF).copy(alpha=strength*.55f),style=Stroke(width=1.3.dp.toPx()))
            }
            SceneAtmospherePolicy.Effect.RAIN,SceneAtmospherePolicy.Effect.SNOW,SceneAtmospherePolicy.Effect.STARS->repeat(count){i->
                val x0=((i*37+13)%101)/101f
                val y0=((i*59+7)%97)/97f
                val x=(x0+if(effect==SceneAtmospherePolicy.Effect.SNOW)phase*.2f else 0f)%1f*size.width
                val y=(y0+if(effect==SceneAtmospherePolicy.Effect.STARS)0f else phase)%1f*size.height
                when(effect){
                    SceneAtmospherePolicy.Effect.RAIN->drawLine(Color(0xFFC9E7FF).copy(alpha=strength),Offset(x,y),Offset(x+4.dp.toPx(),y+13.dp.toPx()),strokeWidth=.8.dp.toPx())
                    SceneAtmospherePolicy.Effect.SNOW->drawCircle(Color.White.copy(alpha=strength),radius=(1.3f+i%3*.3f).dp.toPx(),center=Offset(x,y))
                    else->{
                        val twinkle=(.55f+.45f*sin((phase+i*.17)*PI*2).toFloat()).coerceIn(.1f,1f)
                        drawCircle(Color.White.copy(alpha=strength*twinkle),radius=(1f+i%2*.5f).dp.toPx(),center=Offset(x,y))
                    }
                }
            }
            SceneAtmospherePolicy.Effect.OFF->Unit
        }
    }
}
