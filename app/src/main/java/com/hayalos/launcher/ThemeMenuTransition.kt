package com.hayalos.launcher

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal object ThemeMenuTransitionPrefs{
    fun prefs(c:Context)=c.getSharedPreferences("hayal_theme_menu_transition_v1",Context.MODE_PRIVATE)
    fun allowed(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    private fun key(theme:String):String?=theme.takeIf{it.length in 1..100&&it.all{c->c.isLetterOrDigit()||c in "._-"}}?.let{"theme.$it"}
    fun read(c:Context,theme:String)=ThemeMenuTransitionPolicy.decode(key(theme)?.let{prefs(c).getString(it,null)})
    @Synchronized fun save(c:Context,theme:String,before:ThemeMenuTransitionPolicy.Config,next:ThemeMenuTransitionPolicy.Config):Boolean{
        val key=key(theme)?:return false
        if(!allowed(c)||next.duration !in ThemeMenuTransitionPolicy.durations||read(c,theme)!=before)return false
        return runCatching{allowed(c)&&prefs(c).edit().putString(key,ThemeMenuTransitionPolicy.encode(next)).commit()&&read(c,theme)==next}.getOrDefault(false)
    }
}

@Composable internal fun themeMenuTransitionModifier(context:Context,themeId:String,route:String,motion:Boolean):Modifier{
    val prefs=remember(context){ThemeMenuTransitionPrefs.prefs(context)}
    var revision by remember{mutableIntStateOf(0)}
    DisposableEffect(prefs){
        val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener{_,_->revision++}
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose{prefs.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    val config=remember(themeId,revision){ThemeMenuTransitionPrefs.read(context,themeId)}
    val reduce=remember(context,route,motion){shouldReduceSetupMotion(context)}
    val lastRoute=remember{arrayOf<String?>(null)}
    val routeEligible=remember(route){ThemeMenuTransitionPolicy.canAnimate(lastRoute[0],route)}
    SideEffect{lastRoute[0]=route}
    val foreground=homeMotionAllowed(adaptive=false)
    val eligible=motion&&!reduce&&ThemeMenuTransitionPrefs.allowed(context)&&foreground&&routeEligible&&config.mode!=ThemeMenuTransitionPolicy.Mode.OFF
    if(!eligible)return Modifier
    val progress=remember(route,themeId,config){Animatable(0f)}
    LaunchedEffect(progress){progress.animateTo(1f,tween(config.duration))}
    return Modifier.graphicsLayer{
        val t=ThemeMenuTransitionPolicy.transform(config,progress.value)
        alpha=t.alpha;translationX=t.dx.dp.toPx();translationY=t.dy.dp.toPx();scaleX=t.scale;scaleY=t.scale
        rotationX=t.rotationX;rotationY=t.rotationY
        cameraDistance=24.dp.toPx()
        clip=true
    }.drawWithContent {
        drawContent()
        val glow=ThemeMenuTransitionPolicy.transform(config,progress.value).glow
        if(glow>0f)drawRect(Color.White.copy(alpha=glow))
    }
}
