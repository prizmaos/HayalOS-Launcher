package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The media poster has two optional decorative drawing layers; never reorder text, controls or focus. */
internal object MediaPosterLayerPolicy {
    enum class Perspective(val label:String,val x:Float,val y:Float) {
        FLAT("Düz",0f,0f), LEFT("Sola perspektif",0f,-6f), RIGHT("Sağa perspektif",0f,6f), TOP("Üste perspektif",4f,0f)
    }
    enum class Light(val label:String) {
        OFF("Kapalı"), BEHIND("Afişin arkasında"), FRONT("Afişin üzerinde")
    }
    data class State(val perspective:Perspective=Perspective.FLAT,val light:Light=Light.OFF)
    fun decode(raw:String?):State{
        val parts=raw?.split('|')?:return State()
        if(parts.size!=2)return State()
        val perspective=Perspective.values().firstOrNull{it.name==parts[0]}?:return State()
        val light=Light.values().firstOrNull{it.name==parts[1]}?:return State()
        return State(perspective,light)
    }
    fun encode(state:State)=state.perspective.name+"|"+state.light.name
    fun resolved(state:State,decorationEnabled:Boolean)=if(decorationEnabled)state else State()
}
internal object MediaPosterLayerPrefs {
    val revision=mutableIntStateOf(0)
    private fun prefs(context:Context)=context.getSharedPreferences("hayalos_media_poster_layers_v1",Context.MODE_PRIVATE)
    private fun owner(context:Context)=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    fun read(context:Context,theme:String):MediaPosterLayerPolicy.State=
        if(owner(context)&&Themes.any{it.id==theme})runCatching{MediaPosterLayerPolicy.decode(prefs(context).getString(theme,null))}.getOrDefault(MediaPosterLayerPolicy.State())
        else MediaPosterLayerPolicy.State()
    @Synchronized fun save(context:Context,theme:String,before:MediaPosterLayerPolicy.State,after:MediaPosterLayerPolicy.State,allowed:()->Boolean):Boolean{
        if(!owner(context)||!allowed()||Themes.none{it.id==theme}||read(context,theme)!=before)return false
        val editor=prefs(context).edit()
        if(after==MediaPosterLayerPolicy.State())editor.remove(theme) else editor.putString(theme,MediaPosterLayerPolicy.encode(after))
        if(!owner(context)||!allowed()||!editor.commit())return false
        revision.intValue++
        return read(context,theme)==after
    }
}
@Composable internal fun mediaPosterLayers():MediaPosterLayerPolicy.State{
    val context=LocalContext.current
    val theme=LocalTheme.current
    MediaPosterLayerPrefs.revision.intValue
    return MediaPosterLayerPolicy.resolved(MediaPosterLayerPrefs.read(context,theme.id),LocalDecorativeMotionEnabled.current)
}

/** Bounded static transforms rotate only the artwork pixels inside the existing clipped frame. */
@Composable internal fun MediaPosterLayerSurface(state:MediaPosterLayerPolicy.State,accent:Color,content:@Composable (Modifier)->Unit){
    if(state==MediaPosterLayerPolicy.State()){
        content(Modifier.fillMaxSize());return
    }
    Box(Modifier.fillMaxSize().clipToBounds()){
        val perspective=state.perspective
        val lightBrush=Brush.linearGradient(listOf(accent.copy(alpha=.24f),Color.Transparent,accent.copy(alpha=.15f)))
        if(state.light==MediaPosterLayerPolicy.Light.BEHIND)Box(Modifier.fillMaxSize().background(lightBrush))
        val imageModifier=Modifier.fillMaxSize().graphicsLayer{
            rotationX=perspective.x;rotationY=perspective.y
            cameraDistance=400.dp.toPx()
            // Leave decorative rim space with light behind the artwork, not a layout change.
            val scale=if(state.light==MediaPosterLayerPolicy.Light.BEHIND).94f else if(perspective==MediaPosterLayerPolicy.Perspective.FLAT)1f else .97f
            scaleX=scale;scaleY=scale
        }
        content(imageModifier)
        if(state.light==MediaPosterLayerPolicy.Light.FRONT)Box(Modifier.fillMaxSize().background(lightBrush))
    }
}

@Composable internal fun MediaPosterLayerStudio(themeId:String,allowed:()->Boolean,onDismiss:()->Unit){
    val context=LocalContext.current
    if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN||!allowed()){
        LaunchedEffect(Unit){onDismiss()};return
    }
    val latestAllowed by rememberUpdatedState(allowed)
    val revision=MediaPosterLayerPrefs.revision.intValue
    val current=remember(themeId,revision){MediaPosterLayerPrefs.read(context,themeId)}
    var draft by remember(themeId,revision){mutableStateOf(current)}
    var message by remember(themeId){mutableStateOf("")}
    val theme=LocalTheme.current
    val decorationEnabled=LocalDecorativeMotionEnabled.current
    HayalDialogFocusGuard("media_poster_layer_studio")
    AlertDialog(onDismissRequest=onDismiss,title={Text("Afiş • katman sırası ve 3B perspektif")},text={
        Column(Modifier.heightIn(max=390.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Film/dizi detayındaki afiş görseline uygulanır; kanal logosu, metin, kontrol, odak ve afiş ölçüleri sabit kalır.")
            if(!decorationEnabled)Text("Dekoratif efektler kapalı: önizleme ve gerçek afiş düz kalır.")
            Box(Modifier.height(140.dp).width(94.dp).align(Alignment.CenterHorizontally)
                .border(1.dp,theme.hues.a,RoundedCornerShape(8.dp)).background(Color(0xFF101B26)),contentAlignment=Alignment.Center){
                MediaPosterLayerSurface(MediaPosterLayerPolicy.resolved(draft,decorationEnabled),theme.hues.a){modifier->
                    Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF4B7086),Color(0xFF152536),Color(0xFF965B55)))),contentAlignment=Alignment.Center){
                        Text("AFİŞ\nÖRNEĞİ",fontSize=13.sp,color=Color.White)
                    }
                }
            }
            Text("Perspektif (statik)")
            MediaPosterLayerPolicy.Perspective.values().forEach{item->
                OutlinedButton(onClick={draft=draft.copy(perspective=item)},modifier=Modifier.fillMaxWidth()){
                    Text((if(draft.perspective==item)"✓ " else "")+item.label)
                }
            }
            Text("Işık katmanı sırası")
            MediaPosterLayerPolicy.Light.values().forEach{item->
                OutlinedButton(onClick={draft=draft.copy(light=item)},modifier=Modifier.fillMaxWidth()){
                    Text((if(draft.light==item)"✓ " else "")+item.label)
                }
            }
            Text("Öğe sırası: arka plan • isteğe bağlı arka ışık • afiş • isteğe bağlı ön ışık • sabit çerçeve. Diğer bileşenler rastgele taşınmaz.",style=MaterialTheme.typography.bodySmall)
            if(message.isNotBlank())Text(message)
        }
    },confirmButton={TextButton(enabled=draft!=current,onClick={
        val ok=MediaPosterLayerPrefs.save(context,themeId,current,draft,latestAllowed)
        message=if(ok)"Afiş görünümü kaydedildi."else "Ayar değişti; yeniden inceleyin."
    }){Text("Uygula")}},dismissButton={TextButton(onClick=onDismiss){Text("Kapat")}})
}
