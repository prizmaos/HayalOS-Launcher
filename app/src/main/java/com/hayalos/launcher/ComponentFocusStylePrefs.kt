package com.hayalos.launcher

import android.content.Context
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal object ComponentFocusStylePrefs{
    private const val FILE="hayalos_component_focus_style_v1"
    var revision by mutableIntStateOf(0);private set
    fun read(c:Context,theme:String,group:ComponentFocusStylePolicy.Group):ComponentFocusStylePolicy.Settings?=runCatching{
        val raw=c.getSharedPreferences(FILE,Context.MODE_PRIVATE).getString("$theme::${group.name}",null)
        if(raw==null)ComponentFocusStylePolicy.Settings()else ComponentFocusStylePolicy.decode(raw)
    }.getOrNull()
    @Synchronized fun save(c:Context,theme:String,group:ComponentFocusStylePolicy.Group,expected:ComponentFocusStylePolicy.Settings,next:ComponentFocusStylePolicy.Settings):Boolean{
        val encoded=ComponentFocusStylePolicy.encode(next)?:return false
        if(AdvancedPrefs.get(c).profile!=HayalProfile.MAIN||ThemeAppearanceScope.currentId()!=theme||read(c,theme,group)!=expected)return false
        if(!c.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit().putString("$theme::${group.name}",encoded).commit()||read(c,theme,group)!=next)return false
        revision++;return true
    }
}
internal val LocalComponentFocusStyles=staticCompositionLocalOf<Map<ComponentFocusStylePolicy.Group,ComponentFocusStylePolicy.Settings>>{emptyMap()}
internal val LocalComponentFocusGroup=staticCompositionLocalOf<ComponentFocusStylePolicy.Group?>{null}
internal fun componentMotionSpec(settings:ComponentFocusStylePolicy.Settings):AnimationSpec<Float> =
    if(settings.curve==ComponentFocusStylePolicy.Curve.SPRING){
        val stiffness=when(settings.millis){90->600f;180->350f;else->180f}
        spring(dampingRatio=settings.damping/100f,stiffness=stiffness)
    }else tween(settings.millis)

@Composable
internal fun rememberComponentFocusStyles(theme:String):Map<ComponentFocusStylePolicy.Group,ComponentFocusStylePolicy.Settings>{
    val context=LocalContext.current
    return remember(theme,ComponentFocusStylePrefs.revision){ComponentFocusStylePolicy.Group.entries.associateWith{
        ComponentFocusStylePrefs.read(context,theme,it)?:ComponentFocusStylePolicy.Settings()
    }}
}
@Composable
internal fun ComponentFocusStyleEditor(theme:AppTheme,guest:Boolean){
    val context=LocalContext.current
    val enabled=!guest&&AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    var group by remember(theme.id){mutableStateOf(ComponentFocusStylePolicy.Group.HEADER)}
    var activeState by remember{mutableStateOf(ComponentFocusStylePolicy.State.FOCUS)}
    var status by remember{mutableStateOf("")}
    val current=remember(theme.id,group,ComponentFocusStylePrefs.revision){ComponentFocusStylePrefs.read(context,theme.id,group)}
    Text("Bileşen odak ve hareket zamanlaması",color=homeInk(theme))
    Text("Odak çerçevesi, seçili, basılı ve fare üstünde durumlarına farklı görsel vurgu ekle. TV kumanda odağı beklemez; sadece dekoratif etki seçili süre ve gecikmeye uyar. Yay modunda hız değeri fiziksel sertliği ayarlar, tam süre garantisi değildir.",color=homeMuted(theme))
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        ComponentFocusStylePolicy.Group.entries.forEach{g->GlassButton(g.label,Icons.Rounded.CheckCircle,selected=group==g){group=g}}
    }
    if(enabled&&current!=null){
        fun apply(next:ComponentFocusStylePolicy.Settings){status=if(ComponentFocusStylePrefs.save(context,theme.id,group,current,next))"Hareket / görünüm kaydedildi."else"Kayıt değişti."}
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            ComponentFocusStylePolicy.Curve.entries.forEach{curve->GlassButton(curve.label,Icons.Rounded.CheckCircle,selected=current.curve==curve){apply(current.copy(curve=curve))}}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            listOf(90,180,300).forEach{ms->GlassButton(if(current.curve==ComponentFocusStylePolicy.Curve.SPRING)"Hız $ms"else "$ms ms",Icons.Rounded.CheckCircle,selected=current.millis==ms){apply(current.copy(millis=ms))}}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            listOf(0,30,60).forEach{ms->GlassButton("Gecikme $ms",Icons.Rounded.CheckCircle,selected=current.delay==ms){apply(current.copy(delay=ms))}}
        }
        if(current.curve==ComponentFocusStylePolicy.Curve.SPRING)Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            listOf(75,90,100).forEach{v->GlassButton("Sönüm %$v",Icons.Rounded.CheckCircle,selected=current.damping==v){apply(current.copy(damping=v))}}
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            ComponentFocusStylePolicy.State.entries.forEach{state->GlassButton(state.label,Icons.Rounded.CheckCircle,selected=activeState==state){activeState=state}}
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            ComponentFocusStylePolicy.Mark.entries.forEach{mark->GlassButton(mark.label,Icons.Rounded.CheckCircle,selected=current.mark(activeState)==mark){apply(current.withMark(activeState,mark))}}
        }
        GlassButton("Bu bileşeni sıfırla",Icons.Rounded.Refresh){apply(ComponentFocusStylePolicy.Settings())}
    }else Text("Görünüm kaydı okunamadı veya düzenleme yetkisi yok.",color=homeMuted(theme))
    if(status.isNotBlank())Text(status,color=homeMuted(theme))
}
