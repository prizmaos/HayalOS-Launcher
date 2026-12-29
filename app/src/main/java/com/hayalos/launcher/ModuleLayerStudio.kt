package com.hayalos.launcher

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Decorative panel light only. No control reordering, no text transform, no focus geometry changes. */
internal object ModuleLayerPolicy {
    enum class Scope(val label:String){
        PLAYER_INFO("HayPlayer • bilgi paneli"),
        PLAYER_CONTROL("HayPlayer • kontrol düğmeleri"),
        CAST_PANEL("HayCast • bağlantı panelleri"),
        CAST_CONTROL("HayCast • işlem kartları"),
        BOOK_PANEL("HayBook • kitaplık panelleri"),
        BOOK_CONTROL("HayBook • kontrol düğmeleri")
    }
    enum class Placement(val label:String){OFF("Tema varsayılanı"),BEHIND("Arka ışık"),FRONT("Ön ışık")}
    enum class DrawStep {CONTENT,LIGHT}
    fun key(theme:String,scope:Scope)="${theme}::${scope.name}"
    fun parse(raw:String?)=Placement.values().firstOrNull{it.name==raw}?:Placement.OFF
    fun effective(placement:Placement,decorationsAllowed:Boolean,focused:Boolean)=
        if(decorationsAllowed&&!focused)placement else Placement.OFF
    fun drawOrder(placement:Placement)=when(placement){
        Placement.OFF->listOf(DrawStep.CONTENT)
        Placement.BEHIND->listOf(DrawStep.LIGHT,DrawStep.CONTENT)
        Placement.FRONT->listOf(DrawStep.CONTENT,DrawStep.LIGHT)
    }
}
internal object ModuleLayerPrefs {
    const val PREF_FILE="hayalos_module_panel_layers_v1"
    val revision=mutableIntStateOf(0)
    private fun prefs(ctx:Context)=ctx.getSharedPreferences(PREF_FILE,Context.MODE_PRIVATE)
    private fun owner(ctx:Context)=AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN
    fun read(ctx:Context,theme:String,scope:ModuleLayerPolicy.Scope):ModuleLayerPolicy.Placement=
        if(owner(ctx)&&Themes.any{it.id==theme})runCatching{
            ModuleLayerPolicy.parse(prefs(ctx).getString(ModuleLayerPolicy.key(theme,scope),null))
        }.getOrDefault(ModuleLayerPolicy.Placement.OFF) else ModuleLayerPolicy.Placement.OFF
    @Synchronized fun set(ctx:Context,theme:String,scope:ModuleLayerPolicy.Scope,
        before:ModuleLayerPolicy.Placement,after:ModuleLayerPolicy.Placement,allowed:()->Boolean):Boolean{
        if(!owner(ctx)||!allowed()||Themes.none{it.id==theme}||read(ctx,theme,scope)!=before)return false
        val key=ModuleLayerPolicy.key(theme,scope)
        val editor=prefs(ctx).edit()
        if(after==ModuleLayerPolicy.Placement.OFF)editor.remove(key) else editor.putString(key,after.name)
        if(!owner(ctx)||!allowed()||!editor.commit())return false
        revision.intValue++
        return read(ctx,theme,scope)==after
    }
}

/** Apply after the normal background, before the unchanged foreground border. */
internal fun moduleLayerDrawing(placement:ModuleLayerPolicy.Placement,accent:Color,shape:Shape):Modifier{
    if(placement==ModuleLayerPolicy.Placement.OFF)return Modifier
    // A foreground wash is deliberately weaker than the backlight.
    val alpha=if(placement==ModuleLayerPolicy.Placement.BEHIND).14f else .045f
    val brush=Brush.linearGradient(listOf(accent.copy(alpha=alpha),Color.Transparent,accent.copy(alpha=alpha*.5f)))
    return Modifier.clip(shape).drawWithContent{
        ModuleLayerPolicy.drawOrder(placement).forEach{step->
            when(step){
                ModuleLayerPolicy.DrawStep.CONTENT->drawContent()
                ModuleLayerPolicy.DrawStep.LIGHT->drawRect(brush)
            }
        }
    }
}
@Composable internal fun modulePanelLayer(scope:ModuleLayerPolicy.Scope,accent:Color,shape:Shape,focused:Boolean=false,themeId:String=LocalTheme.current.id):Modifier{
    val ctx=LocalContext.current
    ModuleLayerPrefs.revision.intValue
    val placement=ModuleLayerPolicy.effective(ModuleLayerPrefs.read(ctx,themeId,scope),LocalDecorativeMotionEnabled.current,focused)
    return moduleLayerDrawing(placement,accent,shape)
}

@Composable internal fun ModuleLayerStudio(themeId:String,ownerAllowed:()->Boolean,onDismiss:()->Unit){
    val ctx=LocalContext.current
    if(AdvancedPrefs.get(ctx).profile!=HayalProfile.MAIN||!ownerAllowed()){
        LaunchedEffect(Unit){onDismiss()};return
    }
    val allowed by rememberUpdatedState(ownerAllowed)
    val theme=LocalTheme.current
    val decorations=LocalDecorativeMotionEnabled.current
    var scope by remember(themeId){mutableStateOf(ModuleLayerPolicy.Scope.PLAYER_INFO)}
    val revision=ModuleLayerPrefs.revision.intValue
    val saved=remember(themeId,scope,revision){ModuleLayerPrefs.read(ctx,themeId,scope)}
    var draft by remember(themeId,scope,revision){mutableStateOf(saved)}
    var message by remember(themeId,scope){mutableStateOf("")}
    val shape=RoundedCornerShape(12.dp)
    val placement=ModuleLayerPolicy.effective(draft,decorations,false)
    HayalDialogFocusGuard("module_layer_studio")
    AlertDialog(onDismissRequest=onDismiss,title={Text("Modül görünüm katmanları")},text={
        Column(Modifier.heightIn(max=410.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Her modülün gerçek panel veya düğme yüzeyini ayrı düzenleyin. Yerleşim, ölçüler, odak ve içerik değişmez. Efekt kapalıyken temanın özgün görünümü korunur.")
            if(!decorations)Text("Dekoratif efektler kapalı. Kaydedilen seçim, efektler açıkken uygulanır.")
            Button(onClick={
                val values=ModuleLayerPolicy.Scope.values()
                scope=values[(scope.ordinal+1)%values.size]
            },modifier=Modifier.fillMaxWidth()){Text(scope.label)}
            Box(Modifier.fillMaxWidth().height(84.dp)
                .background(theme.panelFill,shape)
                .border(1.dp,homeFocus(theme),shape)
                .then(moduleLayerDrawing(placement,theme.hues.a,shape))
                .padding(12.dp),contentAlignment=Alignment.Center){
                Text("Örnek panel • ${draft.label}",color=homeInk(theme))
            }
            ModuleLayerPolicy.Placement.values().forEach{option->
                OutlinedButton(onClick={draft=option},modifier=Modifier.fillMaxWidth()){
                    Text((if(draft==option)"✓ " else "")+option.label)
                }
            }
            Text("Arka ışık içerikten önce; ön ışık düşük yoğunlukla içerikten sonra çizilir. Odaklanan düğmeler ve hareket azaltma ayarı özgün görünümde kalır.",style=MaterialTheme.typography.bodySmall)
            if(message.isNotBlank())Text(message)
        }
    },confirmButton={TextButton(enabled=draft!=saved,onClick={
        val ok=ModuleLayerPrefs.set(ctx,themeId,scope,saved,draft,allowed)
        message=if(ok)"Seçili modül katmanı kaydedildi."else "Ayar değişti; yeniden inceleyin."
    }){Text("Uygula")}},dismissButton={TextButton(onClick=onDismiss){Text("Kapat")}})
}
